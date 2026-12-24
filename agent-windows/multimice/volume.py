"""Master volume and mute for Windows, through the Core Audio API (pycaw)."""
from __future__ import annotations

import threading

_import_error = None
try:
    import comtypes
    from ctypes import cast, POINTER
    from comtypes import CLSCTX_ALL
    from pycaw.pycaw import AudioUtilities, IAudioEndpointVolume
except Exception as exc:  # pycaw or comtypes missing, or not on Windows
    AudioUtilities = None
    _import_error = f"{type(exc).__name__}: {exc}"

# Each thread needs its own COM endpoint, because the server handles phones on separate threads.
_local = threading.local()


class Volume:
    """Reads and sets the default speaker's master volume. Levels are 0-100."""

    def __init__(self):
        self._last_error = None

    @property
    def available(self) -> bool:
        return AudioUtilities is not None

    @property
    def error(self):
        return _import_error or self._last_error

    def _endpoint(self):
        endpoint = getattr(_local, "endpoint", None)
        if endpoint is None:
            comtypes.CoInitialize()
            device = AudioUtilities.GetSpeakers()
            if hasattr(device, "EndpointVolume"):
                endpoint = device.EndpointVolume
            else:
                interface = device.Activate(IAudioEndpointVolume._iid_, CLSCTX_ALL, None)
                endpoint = cast(interface, POINTER(IAudioEndpointVolume))
            _local.endpoint = endpoint
        return endpoint

    def get(self):
        if not self.available:
            return 0, False
        try:
            endpoint = self._endpoint()
            return round(endpoint.GetMasterVolumeLevelScalar() * 100), bool(endpoint.GetMute())
        except Exception as exc:
            self._fail(exc)
            return 0, False

    def set_level(self, percent):
        if not self.available:
            return
        percent = max(0, min(100, int(percent)))
        try:
            self._endpoint().SetMasterVolumeLevelScalar(percent / 100.0, None)
        except Exception as exc:
            self._fail(exc)

    def set_mute(self, muted):
        if not self.available:
            return
        try:
            self._endpoint().SetMute(1 if muted else 0, None)
        except Exception as exc:
            self._fail(exc)

    def _fail(self, exc):
        self._last_error = f"{type(exc).__name__}: {exc}"
        _local.endpoint = None