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

PORT = 47800
HEARTBEAT_SECONDS = 0.5
OFFLINE_SECONDS = 2.0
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


def peer_fingerprint(tls_socket):
    return hashlib.sha256(tls_socket.getpeercert(binary_form=True)).hexdigest()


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
            log.info(json.dumps({"event": "phone_connected"}))
            self.server.on_status(True)
            while True:
                now = time.monotonic()
                if now - last_frame >= OFFLINE_SECONDS:
                    raise TimeoutError("phone heartbeat expired")
                if now >= next_heartbeat:
                    tls.sendall(encode(2))
                    next_heartbeat = now + HEARTBEAT_SECONDS
