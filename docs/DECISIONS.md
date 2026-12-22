# Decisions

- Use TLS 1.3 over TCP port 47800 and a six-digit first-pair code followed by certificate pins, per the supplied v1 defaults.
- Use Android minSdk 29, targetSdk 34, Kotlin and Compose with application ID `com.multimice.app`.
- Implement the One Euro filter from the published Casiez et al. (2012) algorithm because no Python runtime/package index was available to verify an installable dependency.
- PyInstaller is pinned to 6.11.1; its license is GPL-2.0-or-later with a bootloader exception that permits distribution of apps built with it. This package was not installed or verified here.
- MediaPipe is pinned to 0.10.21 (Apache-2.0); no package install or repository tag verification was possible in this environment.
- The OneEuroFilter, Android user-interface-samples, deskflow, handy, freefall and gemini-cli repository URLs were not verified because Git and network/package tooling are unavailable. No code was copied from them.
- The attached source is a JPEG. Preserve it byte-for-byte as `assets/source/multimice-logo.jpg`; an unchanged PNG source cannot be produced from the provided JPEG without re-encoding.
- The small icon extraction is blocked because the provided logo has a white mouse body on a white background. Reliable transparency requires a separated source mark or a reviewed mask; threshold removal would erase the body.
