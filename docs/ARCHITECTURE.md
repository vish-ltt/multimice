# Architecture

The Android phone provides a trackpad, speech recognition and pairing UI. It sends only pointer deltas, button/scroll events and final recognized text. The Windows agent owns webcam capture and hand-landmark interpretation. Both endpoints use the v1 length-prefixed protocol inside TLS 1.3 TCP. Control is accepted only after certificate fingerprint pinning. Heartbeats are sent every 500 ms and loss is declared after 2 seconds. A disconnect releases held buttons.

This checkout contains initial codec and UI scaffolding. The end-to-end authenticated connection, gesture capture loop and release build remain blocked; see the root report.
