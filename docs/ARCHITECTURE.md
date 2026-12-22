# Architecture

The Android phone provides a pairing form and trackpad. The laptop listens on TLS 1.3 TCP port 47800. The phone owns an Android Keystore X.509 identity; the laptop sends a random challenge and pins the phone certificate only after an ECDSA proof and a valid six-digit, ten-minute code. The phone pins the laptop certificate after the pairing ACK. Later sessions require both certificate fingerprints and a fresh signed client challenge. Heartbeats are sent every 500 ms and loss is declared after 2 seconds. Disconnect releases held mouse buttons.

The phone sends only relative pointer deltas, button and scroll events in this run. Camera, speech, and hand gesture capture are out of scope. Ctrl+Alt+Esc toggles laptop input injection and releases held buttons when disabled. See the root report for the push and CI blockers.
