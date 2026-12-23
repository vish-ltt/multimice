# multimice QR pairing and reconnect report

## Milestones

| Milestone | Status | Evidence |
|---|---|---|
| 1. Laptop QR window and one-time secret | BLOCKED | Local code creates a 128-bit Base32 secret with a 10-minute expiry, renders `multimice://pair?...` as a QR, starts the existing TLS server, shows connection state, hides on close, and advertises the certificate DER fingerprint over mDNS. Python tests were added but not run. |
| 2. Android QR scan and pairing | BLOCKED | Local code adds CameraX/ML Kit scanning, a strict URI parser, QR-driven use of the existing signed-proof and TLS pinning handshake, and an advanced IP form. Android unit tests/build were not run. |
| 3. Discovery and automatic reconnect | BLOCKED | Local Android NSD discovery checks the advertised fingerprint against the TLS server certificate before sending the HELLO; stored address and five-second retry are present. Router discovery and reconnect behavior were not run or tested. |
| 4. Security and automated tests | BLOCKED | Added Python tests for URI parsing, secret expiry/consumption and a QR-secret pairing path; Android URI/status tests were added. No test suite ran in this environment. |
| 5. GitHub Actions | BLOCKED | No runs for these changes. Both local milestone commits are ahead of remote `main`; direct push could not start Git Credential Manager, and GitHub connector writes returned HTTP 403 `Resource not accessible by integration`. |
| Real camera scan, mDNS on the user's router, automatic reconnect | PENDING DEVICE TEST | Requires the built app and laptop on the user's Wi-Fi. |

## Commits and workflow URLs

- Local milestone commit `cb2e296`: Add expiring QR pairing and laptop discovery window.
- Local milestone commit `f10af56`: Add QR scanner and automatic Wi-Fi reconnect.
- Remote `main` is still `9deb971f2ac17718f16b5cb1e36d4005c40ec7c6`; neither local commit was pushed.
- Workflow run URLs: none for these changes. The prior Android and Windows workflow successes do not validate this code.
- A local Python test run was unavailable because `python.exe` under WindowsApps could not start. No Android SDK/Gradle run was performed locally.

## User steps after publishing and building

1. Start `multimice.exe` with no arguments. Leave the laptop window open or minimize it; closing hides it. Select **Quit** to stop the server.
2. On the phone, tap **Scan QR to pair** and scan the laptop window's QR code.
3. After the first successful pairing, open the app while the laptop is on; it retries and discovers the laptop automatically. Use **Advanced: enter IP** only if the network blocks discovery.

The local code is not yet available from `main` or a newly built artifact. Camera scanning, mDNS discovery and reconnect must stay marked PENDING DEVICE TEST until exercised on real devices.
