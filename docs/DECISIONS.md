# Decisions

- Use TLS 1.3 over TCP port 47800 and a six-digit first-pair code followed by certificate pins, per the supplied v1 defaults.
- Use Android minSdk 29, targetSdk 34, Kotlin and Compose with application ID `com.multimice.app`.
- Implement the One Euro filter from the published Casiez et al. (2012) algorithm because no Python runtime/package index was available to verify an installable dependency.
- PyInstaller is pinned to 6.11.1; its license is GPL-2.0-or-later with a bootloader exception that permits distribution of apps built with it. This package was not installed or verified here.
- MediaPipe is pinned to 0.10.21 (Apache-2.0); no package install or repository tag verification was possible in this environment.
- The OneEuroFilter, Android user-interface-samples, deskflow, handy, freefall and gemini-cli repository URLs were not verified because Git and network/package tooling are unavailable. No code was copied from them.
- The attached source is a JPEG. Preserve it byte-for-byte as `assets/source/multimice-logo.jpg`; an unchanged PNG source cannot be produced from the provided JPEG without re-encoding.
- The small icon extraction is blocked because the provided logo has a white mouse body on a white background. Reliable transparency requires a separated source mark or a reviewed mask; threshold removal would erase the body.
- Configure CI for ubuntu-latest with Temurin JDK 17, Android API/build-tools 34, Gradle 8.9, and windows-latest with Python 3.11. Generate the Gradle wrapper on the hosted runner because the scaffold lacks wrapper files.
- Android release signing reads the four GitHub Actions secrets and writes the decoded JKS only in the runner temp directory.
- Pin pytest 8.3.4 and Pillow 11.0.0 for Windows tests and CI-generated ICO packaging.
- Build Windows packaging from `agent-windows/multimice.spec` and `installer/multimice.iss`; installer firewall scope is private profile, TCP 47800, with uninstall removal.
- Phone identity uses an Android Keystore self-signed X.509 certificate and signed server nonce inside the TLS 1.3 channel; this permits the laptop to pin a client identity on first pairing without accepting unauthenticated follow-up sessions.
- Limit failed pairing and proof attempts to five per source address before a 60-second pause to reduce online guessing of the six-digit code.
- RFCOMM uses the standard SPP UUID `00001101-0000-1000-8000-00805F9B34FB`; the Android phone remains the client and must select an OS-bonded laptop. The existing HELLO, challenge, signed proof and phone-certificate pin remain application authentication on either transport.
- Keep frame encoding independent from link transport. Wi-Fi TLS remains selectable with `start --transport wifi-tls`; RFCOMM is intended to be the default. The initial transport contracts expose ordered byte streams so frame boundaries remain owned by `protocol.py` / `Protocol.kt`.
- Windows native RFCOMM requires AF_BTH socket binding plus a Windows SPP SDP service registration. A raw AF_BTH listener without WSASetService is insufficient because Android service discovery depends on the SDP record. Validate registration on Windows CI before calling RFCOMM available.
- RFCOMM traffic is limited to the trackpad/control protocol. Camera and audio capture are not part of this link and are not transmitted.
