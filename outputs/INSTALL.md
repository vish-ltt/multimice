# Installation

No APK or Windows package is available yet. Build blockers are listed in the root `REPORT.md`.

When a release APK is produced, allow installs from unknown sources for the app used to open it, install it, then grant camera, microphone and nearby-devices permissions when prompted. Open multimice, enter the six-digit code shown by the laptop and approve the certificate fingerprint pairing. Keep both devices on the same non-isolated local network.

## Known risks

- Android 13 and later require the user to tap Allow for camera, microphone, and nearby-devices permissions.
- Some routers and phone hotspots isolate clients, which blocks phone-to-laptop traffic.
- Android background limits can stop services on some phone brands.
- MediaPipe accuracy depends on lighting and the webcam.
- Dictation accuracy depends on the phone's speech recognizer.
