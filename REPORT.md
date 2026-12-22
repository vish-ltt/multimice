# multimice phone-link implementation report

## Repository and baseline CI

| Item | Status | Evidence |
|---|---|---|
| Repository and branch | PASSED | `https://github.com/vish-ltt/multimice.git`, branch `main`. Current remote head observed before this work: `c6578771155881ab55696fbc4c900b3fcbacbfed`. |
| Existing tracked signing secrets | PASSED | No tracked `secrets/`, `.jks`, or `.keystore` path in inspected remote tree. |
| Baseline Actions | PASSED | Windows run [51045544455](https://github.com/vish-ltt/multimice/actions/runs/51045544455) and Android run [51045544435](https://github.com/vish-ltt/multimice/actions/runs/51045544435) both succeeded at the pre-change head. |

## Milestones for this run

| Milestone | Status | Evidence / blocker |
|---|---|---|
| 1. Laptop CLI and persisted pairing code | BLOCKED | Local implementation adds `--pairing-code`, `start [--port] [--no-camera]`, LAN address/port/code output and a ten-minute `%APPDATA%\\multimice\\pairing.json` code. Tests were authored but not run. |
| 2. TLS 1.3 server and certificate pairing | BLOCKED | Local implementation generates `cert.pem`/`key.pem`, performs phone certificate proof, pins phone certs in `paired.json`, rejects invalid code/pins, heartbeats and releases held buttons. Loopback tests were authored but not run. |
| 3. Cursor injection and kill switch | BLOCKED | Local SendInput controller handles MOVE/BUTTON/SCROLL/TEXT, deduplicates 100 IDs, releases held buttons and registers Ctrl+Alt+Esc. Mocked tests were authored but not run. |
| 4. Android pairing and trackpad | BLOCKED | Local app adds IP/port/code fields, TLS certificate pinning after ACK, Android Keystore client certificate proof, drag/tap/two-finger scroll, and status. Android tests/build were not run after these changes. |
| 5. CI tests and builds | BLOCKED | Changes could not be pushed, so no post-change workflow run or commit hash exists. |
| Real cursor movement and phone touch | PENDING DEVICE TEST | Must be exercised on a Windows laptop and Android phone after a successful build. |

## Why the changes are not pushed

GitHub app write calls returned HTTP 403 `Resource not accessible by integration`; local `git` is not on PATH, and Git network access failed because `github.com` could not resolve. The signed-in browser path also could not obtain network approval. No workaround was used. All implementation changes are present in the workspace only.

## Build versions and workflow URLs

The pre-change baseline uses Windows and Ubuntu hosted runners. The workflow pins Python 3.11, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, and runner JDK 17/Gradle 8.9. New Python pins: MediaPipe 0.10.21, PyInstaller 6.11.1, pytest 8.3.4, Pillow 11.0.0, cryptography 44.0.0. Runner-resolved versions and all changed-code test results are unverified.

No workflow run URLs exist for this implementation. The two URLs above are baseline runs only and do not validate these changes.

## Exact test steps after publishing

1. Push the workspace changes to `main`; wait for both Actions workflows and inspect their test/build results.
2. Install the newly built Windows installer and debug APK.
3. On Windows run `multimice.exe start`. It prints LAN IP, port and pairing code.
4. On Android open Pair, enter the printed IP, port `47800`, and code, then tap **Pair and connect**.
5. Open Trackpad: drag to move, tap for left click, and use two-finger drag to scroll. These device observations remain PENDING DEVICE TEST.
