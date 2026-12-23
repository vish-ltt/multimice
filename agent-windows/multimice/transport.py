"""Byte-stream transport contracts shared by Wi-Fi TLS and RFCOMM links."""
from __future__ import annotations

import socket
from typing import Protocol, runtime_checkable


@runtime_checkable
class Transport(Protocol):
    """An accepted, ordered, full-duplex byte stream."""
    peer_id: str

    def recv(self, size: int) -> bytes: ...
    def sendall(self, data: bytes) -> None: ...
    def settimeout(self, timeout: float | None) -> None: ...
    def close(self) -> None: ...


class WifiTlsTransport:
    """Wrap an accepted TCP socket in TLS 1.3."""
    def __init__(self, raw: socket.socket, context):
        self.socket = context.wrap_socket(raw, server_side=True)
        self.peer_id = str(raw.getpeername()[0])

    def __getattr__(self, name):
        return getattr(self.socket, name)


class RfcommTransport:
    """Native Windows RFCOMM socket adapter; caller enforces OS pairing."""
    def __init__(self, accepted_socket, peer_address: str):
        self.socket = accepted_socket
        self.peer_id = peer_address.upper()

    def __getattr__(self, name):
        return getattr(self.socket, name)
