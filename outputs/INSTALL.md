# Installation

The current GitHub Actions artifacts were built before the phone-link implementation in this workspace. Do not use those earlier artifacts to test this implementation. New artifacts require the changes to be pushed and both workflows to pass.

## Laptop

1. Install and run the Windows package built from the latest passing workflow.
2. In a terminal, run `multimice.exe start` (or `multimice.exe start --port 47800`). The app prints the laptop LAN IP, port and a six-digit code valid for ten minutes.
3. Keep the terminal running. Allow the private-network firewall rule for TCP port 47800 if Windows asks.

## Android

1. Allow installs from unknown sources for the app used to open the APK and install `multimice-debug.apk`.
2. Grant nearby devices/network, camera and microphone permissions when Android prompts. The current trackpad path does not start the webcam or microphone.
3. In Pair, enter the laptop IP, port 47800 and code shown by `multimice.exe start`, then tap Pair and connect.
4. After the pairing handshake succeeds, use Trackpad: drag to move, tap for left click, and drag with two fingers to scroll.

The phone stores the laptop's TLS certificate fingerprint after successful pairing and rejects a changed pin. The laptop pins the phone certificate and requires a signed challenge on later connections. Keep both devices on a local network that does not isolate clients.

When the Windows installer is produced, run it and allow its private-network TCP 47800 firewall rule. If Windows SmartScreen warns that the installer is unsigned, verify that it came from this repository's Actions artifact before choosing to run it.

## Known risks

- Android 13 and later require the user to tap Allow for camera, microphone, and nearby-devices permissions.
- Some routers and phone hotspots isolate clients, which blocks phone-to-laptop traffic.
- Android background limits can stop services on some phone brands.
- MediaPipe accuracy depends on lighting and the webcam.
- Dictation accuracy depends on the phone's speech recognizer.
