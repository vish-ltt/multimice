"""TLS 1.3 listener primitives and six-digit pairing verifier."""
import hmac
import secrets
import ssl

PORT = 47800

def pairing_code():
    return f"{secrets.randbelow(1_000_000):06d}"

def make_server_context(certfile, keyfile):
    ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_3
    ctx.maximum_version = ssl.TLSVersion.TLSv1_3
    ctx.load_cert_chain(certfile, keyfile)
    return ctx

def verify_pairing(candidate, expected):
    return hmac.compare_digest(str(candidate), str(expected))

def peer_fingerprint(tls_socket):
    import hashlib
    return hashlib.sha256(tls_socket.getpeercert(binary_form=True)).hexdigest()
