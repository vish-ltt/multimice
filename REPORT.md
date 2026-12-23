# multimice RFCOMM migration report

## Milestones

| Milestone | Status | Evidence |
|---|---|---|
| M1 Transport interface | BLOCKED | Added byte-stream `Transport`, `WifiTlsTransport`, and `RfcommTransport` contracts and Android `Transport`/BluetoothSocket adapter. Existing TLS handler and Android `LanClient` are not yet refactored to consume those interfaces, and there is no shared fake-transport protocol suite. Commit `7456898` exists locally. |
| M2 Windows RFCOMM server | BLOCKED | No AF_BTH listener or SPP SDP registration is implemented. Native Windows binding and service discovery remain unverified. |
| M3 Android RFCOMM client | BLOCKED | Added Bluetooth permission declarations and a BluetoothSocket stream adapter. The app still uses its Wi-Fi TLS client and IP/port UI; bonded-device selection, RFCOMM connect and handshake path are not implemented. |
| M4 Pairing screen | BLOCKED | The UI still asks for IP, port and code. |
| M5 Trackpad and dictation over RFCOMM | BLOCKED | Existing control frames still use Wi-Fi TLS. No fake RFCOMM stream test exists. |
| M6 Builds | BLOCKED | No post-change Actions runs. Local Python cannot start (`WindowsApps/python.exe` access denied). Git push failed because Git Credential Manager could not start (`NtCreateDirectoryObject ... 0xC0000022`) and no username was available. |
| Real Bluetooth pairing, data transfer and cursor movement | PENDING DEVICE TEST | Not exercised. |

## Commit and workflows

- Local commit: `7456898` — `Add transport contracts and RFCOMM selection groundwork`.
- Push to `main`: BLOCKED. The commit is one ahead of `origin/main` locally.
- Workflow URLs: none for this change; no push or workflow dispatch completed.
- Baseline runs at the prior revision: [Android](https://github.com/vish-ltt/multimice/actions/runs/51109742453) and [Windows](https://github.com/vish-ltt/multimice/actions/runs/51109742403). These do not validate this migration.

## User steps once RFCOMM support is completed

1. Pair the phone with the laptop in Windows Settings.
2. Start `multimice.exe start` on the laptop.
3. Enter the displayed six-digit code on the phone and tap **Pair**.

Those steps are not usable with this partial commit: RFCOMM currently reports unavailable and the phone still presents the Wi-Fi IP/port screen. No artifact or test result should be treated as evidence of Bluetooth functionality.
