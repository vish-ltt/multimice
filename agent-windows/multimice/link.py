"""TLS 1.3 laptop server, certificate-pinned phone pairing, and control frames."""
from __future__ import annotations

import base64
import datetime
import hashlib
import json
import logging
import os
import secrets
import socket
import socketserver
import ssl
import struct
import threading
import time
from collections import deque
from pathlib import Path

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.exceptions import InvalidSignature
from cryptography.x509.oid import NameOID

from . import inject
from .pairing import PairingStore
from .protocol import HEADER, KINDS, MAX_PAYLOAD, ProtocolError, decode, encode
from .volume import Volume

PORT = 47800
HEARTBEAT_SECONDS = 0.5
OFFLINE_SECONDS = 2.0
VOLUME_POLL_SECONDS = 1.0
PAIRING_FAILURE_LIMIT = 5
PAIRING_BLOCK_SECONDS = 60.0
log = logging.getLogger("multimice.link")


def pairing_code():
    return f"{secrets.randbelow(1_000_000):06d}"


def ensure_server_certificate(directory: str | Path) -> tuple[Path, Path]:
    directory = Path(directory)
    directory.mkdir(parents=True, exist_ok=True)
    cert_path, key_path = directory / "cert.pem", directory / "key.pem"
    if cert_path.exists() and key_path.exists():
        return cert_path, key_path
    key = ec.generate_private_key(ec.SECP256R1())
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "multimice laptop")])
    now = datetime.datetime.now(datetime.timezone.utc)
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
            .serial_number(x509.random_serial_number()).not_valid_before((now - datetime.timedelta(minutes=1)).replace(tzinfo=None))
            .not_valid_after((now + datetime.timedelta(days=3650)).replace(tzinfo=None))
            .add_extension(x509.BasicConstraints(ca=False, path_length=None), critical=True).sign(key, hashes.SHA256()))
    key_path.write_bytes(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))
    cert_path.write_bytes(cert.public_bytes(serialization.Encoding.PEM))
    try:
        os.chmod(key_path, 0o600)
    except OSError:
        pass
    return cert_path, key_path


def make_server_context(certfile, keyfile):
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_3
    ctx.maximum_version = ssl.TLSVersion.TLSv1_3
    ctx.load_cert_chain(str(certfile), str(keyfile))
    return ctx


def verify_pairing(candidate, expected):
    import hmac
    return hmac.compare_digest(str(candidate), str(expected))


class FrameReader:
    """Buffered reader that survives socket timeouts between partial TCP reads."""
    def __init__(self, sock):
        self.sock = sock
        self.buffer = bytearray()

    def receive(self):
        while True:
            if len(self.buffer) >= HEADER.size:
                version, kind, size = HEADER.unpack_from(self.buffer)
                if version != 1 or kind not in KINDS or size > MAX_PAYLOAD:
                    raise ProtocolError("invalid frame header")
                total = HEADER.size + size
                if len(self.buffer) >= total:
                    raw = bytes(self.buffer[:total])
                    del self.buffer[:total]
                    return decode(raw)
            part = self.sock.recv(8192)
            if not part:
                if self.buffer:
                    raise ProtocolError("truncated frame")
                return None
            self.buffer.extend(part)


def _json_payload(payload):
    try:
        value = json.loads(payload.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise ProtocolError("invalid HELLO JSON") from exc
    if not isinstance(value, dict):
        raise ProtocolError("invalid HELLO object")
    return value


def _decode_client_certificate(hello):
    try:
        der = base64.b64decode(hello["client_certificate"], validate=True)
        cert = x509.load_der_x509_certificate(der)
        fingerprint = hashlib.sha256(der).hexdigest()
    except (KeyError, ValueError, TypeError) as exc:
        raise ProtocolError("missing or invalid client certificate") from exc
    if not verify_pairing(hello.get("fingerprint", ""), fingerprint):
        raise ProtocolError("client certificate fingerprint mismatch")
    if not isinstance(cert.public_key(), ec.EllipticCurvePublicKey):
        raise ProtocolError("client certificate must use an EC key")
    now = datetime.datetime.now(datetime.timezone.utc)
    if cert.not_valid_before_utc > now or cert.not_valid_after_utc < now:
        raise ProtocolError("client certificate is outside its validity period")
    return der, cert, fingerprint


def _verify_client_proof(public_key, nonce, proof):
    try:
        if proof.get("state") != "proof":
            return False
        signature = base64.b64decode(proof["signature"], validate=True)
        public_key.verify(signature, nonce, ec.ECDSA(hashes.SHA256()))
        return True
    except (KeyError, ValueError, TypeError, InvalidSignature):
        return False


def authenticate_phone(sock, store: PairingStore, reader: FrameReader):
    first = reader.receive()
    if first is None or first[0] != 1:
        raise ProtocolError("expected HELLO")
    hello = _json_payload(first[1])
    if hello.get("state") not in ("hello", None):
        raise ProtocolError("invalid initial HELLO")
    cert_der, cert, fingerprint = _decode_client_certificate(hello)
    clients = store.paired()
    existing = clients.get(fingerprint)
    first_pair = existing is None
    if first_pair:
        if not store.verify_pairing_token(str(hello.get("pairing_code", ""))):
            raise PermissionError("invalid or expired pairing code")
    else:
        pinned = existing.get("certificate", "")
        if not verify_pairing(pinned, base64.b64encode(cert_der).decode("ascii")):
            raise PermissionError("paired certificate changed")

    nonce = secrets.token_bytes(32)
    sock.sendall(encode(1, json.dumps({"state": "challenge", "nonce": base64.b64encode(nonce).decode("ascii")}).encode("utf-8")))
    proof_frame = reader.receive()
    if proof_frame is None or proof_frame[0] != 1:
        raise ProtocolError("expected client proof")
    proof = _json_payload(proof_frame[1])
    if proof.get("fingerprint") != fingerprint or not _verify_client_proof(cert.public_key(), nonce, proof):
        raise PermissionError("client identity proof failed")
    if first_pair:
        store.pin_client(fingerprint, base64.b64encode(cert_der).decode("ascii"), str(hello.get("device_name", "Android phone"))[:80])
        store.consume_code()
    sock.sendall(encode(8, struct.pack(">Q", 0)))
    return fingerprint


class ControlTCPServer(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True

    def __init__(self, address, handler, *, tls_context, state_dir, controller=None, on_status=None):
        self.tls_context = tls_context
        self.store = PairingStore(state_dir)
        self.controller = controller or inject.Injector()
        self.volume = Volume()
        self.on_status = on_status or (lambda connected: None)
        self._active_lock = threading.Lock()
        self._active_fingerprints: set[str] = set()
        self._text_lock = threading.Lock()
        self._text_ids = deque(maxlen=100)
        self._failure_lock = threading.Lock()
        self._failures: dict[str, tuple[int, float]] = {}
        super().__init__(address, handler)

    def is_rate_limited(self, address):
        with self._failure_lock:
            current = self._failures.get(address)
            return bool(current and current[1] > time.monotonic())

    def record_pairing_failure(self, address):
        with self._failure_lock:
            count, blocked_until = self._failures.get(address, (0, 0.0))
            count += 1
            self._failures[address] = (count, time.monotonic() + PAIRING_BLOCK_SECONDS if count >= PAIRING_FAILURE_LIMIT else blocked_until)

    def clear_pairing_failures(self, address):
        with self._failure_lock:
            self._failures.pop(address, None)


class _Handler(socketserver.BaseRequestHandler):
    def handle(self):
        held: set[int] = set()
        fingerprint = None
        registered = False
        address = self.client_address[0]
        try:
            if self.server.is_rate_limited(address):
                raise PermissionError("pairing temporarily rate limited")
            self.request.settimeout(10)
            tls = self.server.tls_context.wrap_socket(self.request, server_side=True)
            tls.settimeout(10)
            reader = FrameReader(tls)
            fingerprint = authenticate_phone(tls, self.server.store, reader)
            tls.settimeout(0.25)
            with self.server._active_lock:
                if fingerprint in self.server._active_fingerprints:
                    raise PermissionError("phone already connected")
                self.server._active_fingerprints.add(fingerprint)
                registered = True
            self.server.clear_pairing_failures(address)
            last_frame = time.monotonic()
            next_heartbeat = last_frame + HEARTBEAT_SECONDS
            next_volume_check = 0.0
            last_volume = None
            log.info(json.dumps({"event": "phone_connected"}))
            self.server.on_status(True)
            while True:
                now = time.monotonic()
                if now - last_frame >= OFFLINE_SECONDS:
                    raise TimeoutError("phone heartbeat expired")
                if now >= next_heartbeat:
                    tls.sendall(encode(2))
                    next_heartbeat = now + HEARTBEAT_SECONDS
                if now >= next_volume_check:
                    next_volume_check = now + VOLUME_POLL_SECONDS
                    if self.server.volume.available:
                        current = self.server.volume.get()
                        if current != last_volume:
                            last_volume = current
                            tls.sendall(encode(10, bytes([current[0] & 0xFF, 1 if current[1] else 0])))
                try:
                    message = reader.receive()
                except socket.timeout:
                    continue
                if message is None:
                    break
                kind, payload = message
                last_frame = time.monotonic()
                if kind == 2:
                    continue
                if kind == 3:
                    dx, dy = struct.unpack(">hh", payload)
                    self.server.controller.move(dx, dy)
                elif kind == 4:
                    button_id, pressed = payload
                    if pressed and button_id not in held:
                        self.server.controller.button(button_id, True)
                        held.add(button_id)
                    elif not pressed and button_id in held:
                        self.server.controller.button(button_id, False)
                        held.remove(button_id)
                elif kind == 5:
                    self.server.controller.scroll(struct.unpack(">b", payload)[0])
                elif kind == 7:
                    self.server.controller.key(payload[0])
                elif kind == 9:
                    self.server.controller.hscroll(struct.unpack(">b", payload)[0])
                elif kind == 10:
                    level, muted = payload[0], payload[1]
                    self.server.volume.set_level(level)
                    self.server.volume.set_mute(bool(muted))
                    last_volume = None
                elif kind == 6:
                    utterance_id = struct.unpack(">Q", payload[:8])[0]
                    with self.server._text_lock:
                        duplicate = utterance_id in self.server._text_ids
                        if not duplicate:
                            self.server._text_ids.append(utterance_id)
                    if not duplicate:
                        self.server.controller.type_text(payload[8:].decode("utf-8"))
                    tls.sendall(encode(8, struct.pack(">Q", utterance_id)))
                else:
                    raise ProtocolError("unexpected control frame")
        except (ProtocolError, PermissionError) as exc:
            if not registered:
                self.server.record_pairing_failure(address)
            log.info(json.dumps({"event": "phone_disconnected", "reason": type(exc).__name__}))
        except (OSError, ssl.SSLError, TimeoutError) as exc:
            log.info(json.dumps({"event": "phone_disconnected", "reason": type(exc).__name__}))
        finally:
            for button_id in tuple(held):
                try:
                    self.server.controller.button(button_id, False)
                except OSError:
                    pass
            if fingerprint and registered:
                with self.server._active_lock:
                    self.server._active_fingerprints.discard(fingerprint)
                self.server.on_status(False)
            try:
                self.request.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass
            self.request.close()


def lan_addresses():
    values = set()
    try:
        for result in socket.getaddrinfo(socket.gethostname(), None):
            address = result[4][0].split("%", 1)[0]
            if address not in ("127.0.0.1", "::1"):
                values.add(address)
    except OSError:
        pass
    try:
        probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            probe.connect(("192.0.2.1", 9))
            values.add(probe.getsockname()[0])
        finally:
            probe.close()
    except OSError:
        pass
    return sorted(values) or ["127.0.0.1"]


def run_server(host="0.0.0.0", port=PORT, state_dir=None, controller=None, on_status=None):
    store = PairingStore(state_dir)
    cert, key = ensure_server_certificate(store.directory)
    server = ControlTCPServer((host, port), _Handler, tls_context=make_server_context(cert, key), state_dir=store.directory, controller=controller, on_status=on_status)
    inject.start_kill_switch(server.controller)
    try:
        server.serve_forever(poll_interval=0.2)
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()