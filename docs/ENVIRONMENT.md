# Environment and pinned dependencies

GitHub repository verified through the connected GitHub app: `https://github.com/vish-ltt/multimice.git`, default branch `main`. Inspected main head: `2605c90eaac107e864ab1fb0978d3d79e4e0b662`. The recursive tracked tree had no `secrets/`, `.jks`, or `.keystore` path. Local `git` and `gh` are unavailable, and `GITHUB_TOKEN` is not set. GitHub app write operations were rejected with 403 `Resource not accessible by integration`, so prepared workflow files are not committed or run.

| Component | Pin | Lock location | Verification |
|---|---|---|---|
| Python | 3.11+ | Windows hosted runner | pending workflow run |
| mediapipe | 0.10.21 | `agent-windows/requirements.txt` | not installed locally |
| PyInstaller | 6.11.1 | `agent-windows/requirements.txt` | not installed locally |
| pytest | 8.3.4 | `agent-windows/requirements.txt` | not installed locally |
| Pillow | 11.0.0 | `agent-windows/requirements.txt` | not installed locally |
| Android Gradle Plugin | 8.7.3 | `android-app/build.gradle.kts` | runner verification pending |
| Kotlin | 2.0.21 | `android-app/build.gradle.kts` | runner verification pending |
| Android workflow runner | `ubuntu-latest`, Temurin 17, Gradle 8.9, Android platform/build-tools 34 | `.github/workflows/android.yml` | not pushed or run |
| Windows workflow runner | `windows-latest`, Python 3.11 | `.github/workflows/windows.yml` | not pushed or run |
| Android libraries | exact direct versions in app build file | Gradle dependency resolution | Gradle unavailable; no generated lockfile |

Local build tools missing from PATH: Python interpreter, Java/keytool, Gradle and Git. The Python launcher resolves to a nonfunctional WindowsApps alias. Workflow versions remain unverified until Actions runs.

For the phone-link follow-up, the GitHub connector confirmed remote main at `c6578771155881ab55696fbc4c900b3fcbacbfed`; baseline run 51045544455 (Windows) and 51045544435 (Android) succeeded before the new code. GitHub write endpoints returned 403 and local network DNS for github.com failed, so no commit or post-change Actions run exists.
