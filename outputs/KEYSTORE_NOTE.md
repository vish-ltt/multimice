# Release keystore

Create the release key locally with `keytool -genkeypair -v -keystore multimice-release.jks -alias multimice -keyalg RSA -keysize 2048 -validity 10000`. Convert it to one-line base64 and add four repository Actions secrets under Settings → Secrets and variables → Actions:

- `ANDROID_KEYSTORE_BASE64`: base64 contents of the JKS file
- `ANDROID_KEYSTORE_PASSWORD`: store password
- `ANDROID_KEY_ALIAS`: `multimice` (or the alias you selected)
- `ANDROID_KEY_PASSWORD`: key password

Never commit or upload the keystore. Keep a secure backup. Losing it blocks future updates signed with the same Android identity. If these secrets are absent, CI creates the debug APK and marks the release BLOCKED.
