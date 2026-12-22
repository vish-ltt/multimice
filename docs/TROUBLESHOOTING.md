# Troubleshooting

- If the phone cannot connect, confirm both devices are on the same LAN and the router does not isolate clients.
- Run `multimice.exe start` in a terminal and use the printed LAN IPv4 address and TCP port 47800 in the phone's Pair screen. Keep the laptop process running.
- A wrong or expired six-digit code is rejected; use a fresh code printed by `multimice.exe --pairing-code` or by `multimice.exe start`.
- A changed laptop TLS certificate is rejected by the phone. To intentionally replace the laptop identity, clear the phone's saved multimice pairing data and pair with a newly displayed code.
- Allow the narrow TCP port 47800 firewall rule on the laptop. Avoid exposing the listener to public networks.
- Android background limits can stop the foreground service on some phone brands; allow unrestricted battery use if the OS requires it.
- Webcam gesture quality depends on lighting, camera placement and the webcam.
- Dictation quality depends on the phone's speech recognizer.
- Android 13 and later require explicit camera, microphone and nearby-device permission approval.
