# Build report

## GitHub Actions artifact build attempt

| Step | Status | Evidence |
|---|---|---|
| Repository prerequisite | BLOCKED: no remote | The project folder has no `.git` directory; `git` and `gh` are unavailable. The connected GitHub account lists no accessible repositories. Per the supplied instructions, stopped without creating a repository or workflow. |
| Android and Windows workflows | BLOCKED | Not created or run because the repository prerequisite failed. |
| Artifact download and hashes | BLOCKED | No workflow artifacts exist; the prior APK and Windows installer outputs remain absent. |

Repository URL and default branch are unknown because no GitHub remote is configured and no accessible repository was returned by the GitHub connection.

Status uses only observed evidence. No milestone is marked PASSED because no build or test executable was available in the environment.

| Milestone | Status | Evidence / blocker |
|---|---|---|
| M0 Icons | BLOCKED | Source logo is retained as JPEG; transparent mouse-only extraction needs a reviewed mask because body and background are both white. No icon generator or previews produced. |
| M1 Protocol | BLOCKED | Python and Kotlin codec scaffolds and shared positive/rejection fixtures exist. Python unittest invocation failed before collection because the WindowsApps Python alias cannot launch; JVM/Gradle is unavailable. |
| M2 Link and pairing | BLOCKED | TLS helper and code verifier exist; mutual pin persistence and 1,000-frame loopback test are not implemented/run. |
| M3 Gesture mouse | BLOCKED | Initial classifier and filter exist; MediaPipe capture loop, recorded landmark fixtures and debounce are missing. |
| M4 Android app | BLOCKED | Compose screen/service/codec scaffolds exist. SpeechRecognizer, TLS transport, useful trackpad events and debug APK build are incomplete. |
| M5 Handoff and kill switch | BLOCKED | Handoff state and kill-switch state modules exist; input integration, tests and latency measurement are absent. |
| M6 Packaging | BLOCKED | No signed APK, PyInstaller executable, setup or uninstall script. Java, keytool, Python and Gradle unavailable. |
| M7 Verification | BLOCKED | No tests/builds or hashes run; Git is unavailable, so required commit could not be made. |

## Tool versions

Python: unavailable (WindowsApps alias fails to launch). Java/keytool, Gradle and Git: not found. Dependency pins currently specified: MediaPipe 0.10.21, PyInstaller 6.11.1, Android Gradle Plugin 8.7.3, Kotlin 2.0.21. They were not downloaded or verified.

## Open risks

- Android 13+ requires explicit permission approval for camera, microphone and nearby devices.
- Some routers and phone hotspots isolate clients and block phone-to-laptop traffic.
- Android background limits can stop services on some phone brands.
- MediaPipe accuracy depends on lighting and the webcam.
- Dictation accuracy depends on the phone's speech recognizer.
- Pairing pin enforcement and authenticated end-to-end transport are incomplete; do not use this scaffold as a secure remote input product.
- No device testing, latency number or hand-recognition accuracy measurement is available.

## Artifact status

`outputs/android/multimice-release.apk`, `outputs/android/multimice-debug.apk`, and a Windows package are absent. No `SHA256SUMS.txt` is emitted because there are no final artifacts to hash.
