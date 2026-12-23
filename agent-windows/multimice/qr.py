"""Strict parser and constructor for the non-JSON multimice pairing URI."""
from urllib.parse import parse_qs, urlsplit


def parse_pairing_uri(value: str) -> dict[str, str | int]:
    parsed = urlsplit(value)
    if parsed.scheme != "multimice" or parsed.netloc != "pair" or parsed.path:
        raise ValueError("unsupported pairing QR")
    query = parse_qs(parsed.query, strict_parsing=True)
    if set(query) != {"h", "p", "s", "n"} or any(len(v) != 1 for v in query.values()):
        raise ValueError("invalid pairing QR fields")
    host, port_text, secret, name = (query[k][0] for k in ("h", "p", "s", "n"))
    if not host or not name or not secret or not port_text.isdigit() or not 1 <= int(port_text) <= 65535:
        raise ValueError("invalid pairing QR values")
    return {"host": host, "port": int(port_text), "secret": secret, "name": name}
