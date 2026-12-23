"""mDNS advertisement for the TLS laptop endpoint; discovery never authenticates."""
from __future__ import annotations

import hashlib
import socket

from cryptography import x509
from cryptography.hazmat.primitives import serialization
from zeroconf import IPVersion, ServiceInfo, Zeroconf


def primary_ipv4() -> str:
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect(("192.0.2.1", 9))
        return probe.getsockname()[0]
    finally:
        probe.close()


class Advertisement:
    def __init__(self, port: int, certificate_path: str, laptop_name: str):
        with open(certificate_path, "rb") as handle:
            cert = x509.load_pem_x509_certificate(handle.read())
        self.fingerprint = hashlib.sha256(cert.public_bytes(serialization.Encoding.DER)).hexdigest()
        address = socket.inet_aton(primary_ipv4())
        self.zeroconf = Zeroconf(ip_version=IPVersion.V4Only)
        self.info = ServiceInfo(
            "_multimice._tcp.local.", f"{laptop_name}._multimice._tcp.local.",
            addresses=[address], port=port,
            properties={"fingerprint": self.fingerprint, "name": laptop_name},
            server=f"{laptop_name}.local.",
        )
        self.zeroconf.register_service(self.info)

    def close(self):
        self.zeroconf.unregister_service(self.info)
        self.zeroconf.close()
