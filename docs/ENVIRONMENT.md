# Environment and pinned dependencies

GitHub Actions build attempt: BLOCKED at repository discovery. This workspace is not a Git repository and has no remote; the connected GitHub account returned no accessible repositories. Repository URL and default branch therefore remain unknown. No GitHub workflow or runner build was started.

| Component | Pin | Lock location | Verification |
|---|---|---|---|
| Python | 3.11+ | system | unavailable |
| mediapipe | 0.10.21 | `agent-windows/requirements.txt` | not installed |
| PyInstaller | 6.11.1 | `agent-windows/requirements.txt` | not installed |
| Android Gradle Plugin | 8.7.3 | `android-app/build.gradle.kts` | not built |
| Kotlin | 2.0.21 | `android-app/build.gradle.kts` | not built |
| Android libraries | exact direct versions in app build file | Gradle dependency resolution | Gradle unavailable; no generated lockfile |

Build tools missing from PATH: Python interpreter, Java/keytool, Gradle and Git. The Python launcher resolves to a nonfunctional WindowsApps alias. No repository commit can be created in this environment.
