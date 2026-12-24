import struct
import unittest
from pathlib import Path
from multimice.protocol import ProtocolError, decode, encode
from multimice.edge import EdgeHandoff
from multimice.smoothing import OneEuro
from multimice.inject import Injector

class CoreTests(unittest.TestCase):
    def test_roundtrip(self):
        self.assertEqual(decode(encode(3, struct.pack(">hh", -1, 20))), (3, struct.pack(">hh", -1, 20)))
    def test_bad_frames(self):
        for frame in (b"\x01", b"\x02\x03\0\0\0\0", b"\x01\x03\0\x01\0\0x"):
            with self.assertRaises(ProtocolError): decode(frame)
    def test_oversize(self):
        with self.assertRaises(ProtocolError): decode(struct.pack(">BBI", 1, 3, 65537))
    def test_shared_fixtures(self):
        fixtures = Path(__file__).resolve().parents[2] / "protocol" / "fixtures"
        for name in ("move", "text"):
            kind, _ = decode((fixtures / f"{name}.bin").read_bytes())
            self.assertIn(kind, (3, 6))
        for name in ("truncated", "unknown-version", "oversized"):
            with self.assertRaises(ProtocolError): decode((fixtures / f"{name}.bin").read_bytes())
    def test_edge(self):
        edge = EdgeHandoff(100)
        self.assertEqual(edge.update(99), "laptop")
        self.assertEqual(edge.update(99, phone_connected=True), "phone")
        self.assertEqual(edge.update(50, phone_connected=True), "laptop")
        self.assertEqual(edge.update(99, phone_connected=True), "phone")
        self.assertEqual(edge.update(99, phone_connected=False), "laptop")
    def test_filter_reference(self):
        f = OneEuro(min_cutoff=1, beta=0, derivative_cutoff=1)
        self.assertEqual(f.filter(0, 0), 0)
        self.assertAlmostEqual(f.filter(1, 1), 1 / (1 + 1 / (2 * 3.141592653589793)), places=7)
    def test_kill_switch_releases_held_buttons(self):
        injector = Injector(sender=lambda items: None)
        injector.button(0, True)
        self.assertEqual(injector._held, {0})
        self.assertFalse(injector.toggle())
        self.assertEqual(injector._held, set())
        self.assertTrue(injector.toggle())

if __name__ == "__main__": unittest.main()
