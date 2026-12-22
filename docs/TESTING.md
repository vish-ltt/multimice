# Testing

Run Windows tests with `python -m pytest -q` from `agent-windows` after installing `requirements.txt`. Tests exercise code persistence/expiry, malformed frames, TLS loopback pairing, wrong-code rejection, client certificate proof, text replay suppression, and held-button release after heartbeat expiry. The injector is mocked in tests. Run Android unit tests with `./gradlew testDebugUnitTest` from `android-app`; those tests consume the same binary protocol fixtures and cover trackpad mapping.

The new tests and Android build have not run because the local runtimes are unavailable and the repository write path is blocked, preventing GitHub Actions from receiving this code. See `docs/evidence/ENVIRONMENT_CHECK.txt`.
