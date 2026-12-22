# Testing

Run Python tests with `python -m unittest discover -s tests` from `agent-windows` after installing the pinned requirements. Build Android with `gradle testDebugUnitTest assembleDebug` from `android-app`. The protocol fixture directory is shared by both implementations. Device checks require an actual Windows webcam, Android phone and LAN with client isolation disabled.

No test or build has run in this environment because Python, Java, Gradle and Git executables are unavailable. See `docs/evidence/ENVIRONMENT_CHECK.txt`.
