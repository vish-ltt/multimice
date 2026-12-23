"""Persistent one-time pairing state and pinned phone identities."""
from __future__ import annotations

import hmac
import json
import math
import os
import secrets
import tempfile
import time
from pathlib import Path

CODE_LIFETIME_SECONDS = 10 * 60


def user_state_dir() -> Path:
    root = os.environ.get("APPDATA") or os.environ.get("XDG_STATE_HOME")
    if root:
        return Path(root) / "multimice"
    return Path.home() / ".local" / "state" / "multimice"


def _atomic_json(path: Path, value: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp_name = tempfile.mkstemp(prefix=path.name, dir=path.parent)
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as handle:
            json.dump(value, handle, separators=(",", ":"))
            handle.flush()
            os.fsync(handle.fileno())
        os.replace(tmp_name, path)
    finally:
        try:
            os.unlink(tmp_name)
        except FileNotFoundError:
            pass


class PairingStore:
    def __init__(self, directory: str | Path | None = None, clock=time.time):
        self.directory = Path(directory) if directory else user_state_dir()
        self.code_file = self.directory / "pairing.json"
        self.paired_file = self.directory / "paired.json"
        self.clock = clock

    def issue_code(self) -> str:
        code = f"{secrets.randbelow(1_000_000):06d}"
        _atomic_json(self.code_file, {"code": code, "expires_at": self.clock() + CODE_LIFETIME_SECONDS})
        return code

    def issue_secret(self) -> str:
        """Issue a one-time 128-bit URL-safe Base32 secret (without padding)."""
        secret = __import__("base64").b32encode(secrets.token_bytes(16)).decode("ascii").rstrip("=")
        _atomic_json(self.code_file, {"code": secret, "expires_at": self.clock() + CODE_LIFETIME_SECONDS, "kind": "secret"})
        return secret

    def current_code(self) -> str | None:
        try:
            record = json.loads(self.code_file.read_text(encoding="utf-8"))
            expiry = float(record["expires_at"])
            code = record.get("code")
            kind = record.get("kind", "code")
            valid_code = isinstance(code, str) and len(code) == 6 and code.isdigit()
            valid_secret = isinstance(code, str) and kind == "secret" and len(code) == 26 and all(c in "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567" for c in code)
            if not (valid_code or valid_secret) or not math.isfinite(expiry) or expiry <= self.clock():
                return None
            return code
        except (OSError, ValueError, TypeError, KeyError):
            return None

    def verify_code(self, candidate: str) -> bool:
        current = self.current_code()
        return current is not None and hmac.compare_digest(candidate, current)

    def verify_pairing_token(self, candidate: str) -> bool:
        return self.verify_code(candidate)

    def consume_code(self) -> None:
        try:
            self.code_file.unlink()
        except FileNotFoundError:
            pass

    def paired(self) -> dict[str, dict]:
        try:
            value = json.loads(self.paired_file.read_text(encoding="utf-8"))
            clients = value.get("clients", {})
            return {key: client for key, client in clients.items() if isinstance(key, str) and isinstance(client, dict)} if isinstance(clients, dict) else {}
        except (OSError, ValueError, TypeError, AttributeError):
            return {}

    def pin_client(self, fingerprint: str, certificate: str, device_name: str) -> None:
        clients = self.paired()
        clients[fingerprint] = {"certificate": certificate, "device_name": device_name, "paired_at": int(self.clock())}
        _atomic_json(self.paired_file, {"clients": clients})

    def is_paired(self, fingerprint: str) -> bool:
        return fingerprint in self.paired()
