# multimice build report

## GitHub repository verification

| Step | Status | Evidence |
|---|---|---|
| Repository URL and branch | PASSED | GitHub repository metadata confirms `https://github.com/vish-ltt/multimice.git`, default branch `main`; branch head at inspection: `2605c90eaac107e864ab1fb0978d3d79e4e0b662` (`Initial multimice scaffold`). |
| Tracked signing material | PASSED | Recursive tree at the inspected main head contained no `secrets/` path, `.jks`, or `.keystore` file. |
| Commit CI workflow changes | BLOCKED | GitHub app write calls for Git data trees and contents returned 403 `Resource not accessible by integration`; no local Git/gh or `GITHUB_TOKEN` is available. CI files below are prepared in this workspace only. |

## CI and artifact status

| Step | Status | Workflow URL / evidence |
|---|---|---|
| Android workflow | BLOCKED | Local file: `.github/workflows/android.yml`; not pushed, no Actions run URL. |
| Windows workflow | BLOCKED | Local file: `.github/workflows/windows.yml`; not pushed, no Actions run URL. |
| Android APKs | BLOCKED | No runner artifact exists. Release signing secret availability is not visible through GitHub; the workflow will skip release and report `BLOCKED: missing signing secrets` unless all four secrets exist. |
| Windows installer / fallback | BLOCKED | No runner artifact exists. |
| SHA256 verification | BLOCKED | No artifact files are available in `outputs/`; no hashes claimed. |
| Hardware behavior | PENDING DEVICE TEST | Webcam, phone pairing, microphone and real handoff require device testing. |

## Prepared changes

- Android workflow sets up Temurin 17, Android 34/build tools 34, creates a Gradle 8.9 wrapper on the runner, runs unit tests, builds debug and conditionally signed release APKs, verifies release signing, and stages checksums.
- Windows workflow installs pinned requirements, runs pytest, generates an ICO from the committed JPEG source, builds the PyInstaller spec, compiles the Inno Setup installer with firewall add/remove, smoke tests `127.0.0.1:47800`, and prepares a portable ZIP fallback.

## Tool versions and open risks

CI is configured for `ubuntu-latest`/Temurin JDK 17/Gradle 8.9 and `windows-latest`/Python 3.11. No runner logs exist yet, so runner-resolved versions are unverified. MediaPipe 0.10.21, PyInstaller 6.11.1, pytest 8.3.4 and Pillow 11.0.0 are pinned.

- Android 13+ requires explicit camera, microphone and nearby-devices permission approval.
- Some routers and phone hotspots isolate clients and block phone-to-laptop traffic.
- Android background limits can stop services on some phone brands.
- MediaPipe accuracy depends on lighting and the webcam.
- Dictation accuracy depends on the phone's speech recognizer.
- Current product code remains a scaffold; build success alone will not establish secure pairing or correct control behavior.

## Outputs

`outputs/android/multimice-debug.apk`, signed release APK, Windows installer/ZIP, and `outputs/SHA256SUMS.txt` do not exist yet. No workflow run URLs or artifact sizes are available.
