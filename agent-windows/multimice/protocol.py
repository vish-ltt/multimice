"""Strict multimice v1 frame codec."""
import json
import struct

VERSION = 1
MAX_PAYLOAD = 65536
HEADER = struct.Struct(">BBI")
KINDS = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10}
FIXED_LENGTH = {2: 0, 3: 4, 4: 2, 5: 1, 7: 1, 8: 8, 9: 1, 10: 2}
class ProtocolError(ValueError):
    pass


def encode(kind: int, payload: bytes = b"") -> bytes:
    if kind not in KINDS or len(payload) > MAX_PAYLOAD:
        raise ProtocolError("invalid type or payload size")
    return HEADER.pack(VERSION, kind, len(payload)) + payload


def decode(frame: bytes) -> tuple[int, bytes]:
    if len(frame) < HEADER.size:
        raise ProtocolError("truncated header")
    version, kind, size = HEADER.unpack_from(frame)
    if version != VERSION:
        raise ProtocolError("unsupported version")
    if kind not in KINDS:
        raise ProtocolError("unknown type")
    if size > MAX_PAYLOAD:
        raise ProtocolError("oversized payload")
    if len(frame) != HEADER.size + size:
        raise ProtocolError("truncated or trailing payload")
    payload = frame[HEADER.size:]
    if kind in FIXED_LENGTH and len(payload) != FIXED_LENGTH[kind]:
        raise ProtocolError("invalid fixed payload length")
    if kind == 4 and (payload[0] not in (0, 1, 2) or payload[1] not in (0, 1)):
        raise ProtocolError("invalid button payload")
    if kind == 1:
        try:
            obj = json.loads(payload)
            if not isinstance(obj, dict):
                raise ValueError()
        except (UnicodeDecodeError, json.JSONDecodeError, AttributeError, ValueError) as exc:
            raise ProtocolError("invalid HELLO") from exc
    if kind == 6:
        if len(payload) < 8:
            raise ProtocolError("invalid TEXT")
        try:
            payload[8:].decode("utf-8")
        except UnicodeDecodeError as exc:
            raise ProtocolError("invalid TEXT encoding") from exc
    return kind, payload


def read_frame(stream) -> tuple[int, bytes]:
    header = _read_exact(stream, HEADER.size)
    version, kind, size = HEADER.unpack(header)
    if version != VERSION or kind not in KINDS or size > MAX_PAYLOAD:
        raise ProtocolError("invalid header")
    return decode(header + _read_exact(stream, size))


def _read_exact(stream, count):
    chunks = bytearray()
    while len(chunks) < count:
        part = stream.recv(count - len(chunks))
        if not part:
            raise ProtocolError("truncated frame")
        chunks.extend(part)
    return bytes(chunks)