import base64
import datetime
import json
import socket
import ssl
import struct
import threading
import time

import pytest
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.x509.oid import NameOID

from multimice.link import ControlTCPServer, FrameReader, _Handler, ensure_server_certificate, make_server_context
from multimice.pairing import PairingStore
from multimice.protocol import encode


class MockInjector:
    def __init__(self):
        self.events = []
        self.lock = threading.Lock()

    def _record(self, *event):
        with self.lock:
            self.events.append(event)

    def move(self, dx, dy): self._record("move", dx, dy)
    def button(self, button, pressed): self._record("button", button, pressed)
    def scroll(self, amount): self._record("scroll", amount)
    def type_text(self, text): self._record("text", text)


def make_client_identity():
    key = ec.generate_private_key(ec.SECP256R1())
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "multimice test phone")])
    now = datetime.datetime.now(datetime.timezone.utc)
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
            .serial_number(x509.random_serial_number()).not_valid_before((now - datetime.timedelta(minutes=1)).replace(tzinfo=None))
            .not_valid_after((now + datetime.timedelta(days=30)).replace(tzinfo=None)).sign(key, hashes.SHA256()))
    der = cert.public_bytes(serialization.Encoding.DER)
    return key, der


def open_client(port, code, key, cert_der):
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_3
    ctx.maximum_version = ssl.TLSVersion.TLSv1_3
    ctx.check_hostname = False
    ctx.verify_mode = ssl.CERT_NONE
    raw = socket.create_connection(("127.0.0.1", port), timeout=2)
    sock = ctx.wrap_socket(raw, server_hostname="localhost")
    sock.settimeout(2)
    reader = FrameReader(sock)
    fp = __import__("hashlib").sha256(cert_der).hexdigest()
    hello = {"state": "hello", "device_name": "test phone", "pairing_code": code,
             "fingerprint": fp, "client_certificate": base64.b64encode(cert_der).decode("ascii")}
    sock.sendall(encode(1, json.dumps(hello).encode()))
    challenge_frame = reader.receive()
    if challenge_frame is None:
        raise ConnectionError("laptop rejected the pairing code")
    kind, challenge_payload = challenge_frame
    assert kind == 1
    challenge = json.loads(challenge_payload)
    nonce = base64.b64decode(challenge["nonce"])
    proof = {"state": "proof", "fingerprint": fp,
             "signature": base64.b64encode(key.sign(nonce, ec.ECDSA(hashes.SHA256()))).decode("ascii")}
    sock.sendall(encode(1, json.dumps(proof).encode()))
    kind, ack = reader.receive()
    assert kind == 8 and struct.unpack(">Q", ack)[0] == 0
    return sock, reader, fp


def read_ack(reader):
    for _ in range(5):
        frame = reader.receive()
        if frame is not None and frame[0] == 8:
            return frame
    raise AssertionError("ACK was not received")


@pytest.fixture
def running_server(tmp_path):
    store = PairingStore(tmp_path)
    code = store.issue_code()
    cert, private_key = ensure_server_certificate(tmp_path)
    controller = MockInjector()
    server = ControlTCPServer(("127.0.0.1", 0), _Handler, tls_context=make_server_context(cert, private_key), state_dir=tmp_path, controller=controller)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    try:
        yield server.server_address[1], code, store, controller, server
    finally:
        server.shutdown(); server.server_close(); thread.join(timeout=2)


def test_tls_pair_accepts_code_and_pins_certificate(running_server):
    port, code, store, _, _ = running_server
    key, cert = make_client_identity()
    sock, _, fp = open_client(port, code, key, cert)
    assert store.is_paired(fp)
    assert store.current_code() is None
    sock.close()


def test_paired_phone_reconnects_without_pairing_code(running_server):
    port, code, store, _, _ = running_server
    key, cert = make_client_identity()
    sock, _, fp = open_client(port, code, key, cert)
    sock.close()
    deadline = time.monotonic() + 2
    while time.monotonic() < deadline:
        with running_server[4]._active_lock:
            if fp not in running_server[4]._active_fingerprints:
                break
        time.sleep(0.02)
    peer, reader = open_client_without_pairing_code(port, key, cert)
    assert reader is not None
    peer.close()


def open_client_without_pairing_code(port, key, cert_der):
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_3
    ctx.maximum_version = ssl.TLSVersion.TLSv1_3
    ctx.check_hostname = False
    ctx.verify_mode = ssl.CERT_NONE
    sock = ctx.wrap_socket(socket.create_connection(("127.0.0.1", port), timeout=2), server_hostname="localhost")
    sock.settimeout(2)
    reader = FrameReader(sock)
    fp = __import__("hashlib").sha256(cert_der).hexdigest()
    hello = {"state": "hello", "device_name": "test phone", "pairing_code": "", "fingerprint": fp,
             "client_certificate": base64.b64encode(cert_der).decode("ascii")}
    sock.sendall(encode(1, json.dumps(hello).encode()))
    challenge = json.loads(reader.receive()[1])
    nonce = base64.b64decode(challenge["nonce"])
    proof = {"state": "proof", "fingerprint": fp,
             "signature": base64.b64encode(key.sign(nonce, ec.ECDSA(hashes.SHA256()))).decode("ascii")}
    sock.sendall(encode(1, json.dumps(proof).encode()))
    assert reader.receive()[0] == 8
    return sock, reader


def test_wrong_pairing_code_is_rejected(running_server):
    port, code, _, _, _ = running_server
    key, cert = make_client_identity()
    wrong = "000000" if code != "000000" else "000001"
    with pytest.raises((OSError, ssl.SSLError, AssertionError)):
        open_client(port, wrong, key, cert)


def test_qr_secret_pairs_and_is_consumed(running_server):
    port, _, store, _, _ = running_server
    secret = store.issue_secret()
    key, cert = make_client_identity()
    sock, _, fingerprint = open_client(port, secret, key, cert)
    assert store.is_paired(fingerprint)
    assert not store.verify_pairing_token(secret)
    sock.close()


def test_repeated_pairing_failures_are_rate_limited(running_server):
    _, _, _, _, server = running_server
    for _ in range(5):
        server.record_pairing_failure("127.0.0.9")
    assert server.is_rate_limited("127.0.0.9")
    server.clear_pairing_failures("127.0.0.9")
    assert not server.is_rate_limited("127.0.0.9")


def test_move_button_text_dedup_and_disconnect_release(running_server):
    port, code, _, controller, _ = running_server
    key, cert = make_client_identity()
    sock, reader, _ = open_client(port, code, key, cert)
    sock.sendall(encode(3, struct.pack(">hh", 8, -3)))
    sock.sendall(encode(4, bytes((0, 1))))
    text = struct.pack(">Q", 41) + "hello".encode()
    sock.sendall(encode(6, text) + encode(6, text))
    assert read_ack(reader)[0] == 8
    assert read_ack(reader)[0] == 8
    deadline = time.monotonic() + 2
    while time.monotonic() < deadline and ("button", 0, False) not in controller.events:
        time.sleep(0.02)
    assert ("move", 8, -3) in controller.events
    assert controller.events.count(("text", "hello")) == 1
    # Keep TCP open but stop phone heartbeats; the server must expire the peer.
    deadline = time.monotonic() + 2.5
    while time.monotonic() < deadline and ("button", 0, False) not in controller.events:
        time.sleep(0.02)
    assert ("button", 0, False) in controller.events
    sock.close()
