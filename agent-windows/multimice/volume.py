"""Master volume and mute for Windows, through the Core Audio API (pycaw)."""
from __future__ import annotations

import threading

try:
    from ctypes import cast, POINTER
    from comtypes import CLSCTX_ALL
    from pycaw.pycaw import AudioUtilities, IAudioEndpointVolume
except ImportError:  # keeps the rest of the laptop app working without pycaw
    AudioUtilities = None


class Volume:
    """Reads and sets the default speaker's master volume. Values are 0-100."""

    def __init__(self):
        self._lock = threading.Lock()
        self._endpoint = None

    def _get_endpoint(self):
        if AudioUtilities is None:
            return None
        if self._endpoint is None:
            speakers = AudioUtilities.GetSpeakers()
            interface = speakers.Activate(IAudioEndpointVolume._iid_, CLSCTX_ALL, None)
            self._endpoint = cast(interface, POINTER(IAudioEndpointVolume))
        return self._endpoint

    def get(self) -> tuple[int, bool]:
        with self._lock:
            endpoint = self._get_endpoint()
            if endpoint is None:
                return 0, False
            level = round(endpoint.GetMasterVolumeLevelScalar() * 100)
            return int(level), bool(endpoint.GetMute())

    def set_level(self, percent: int) -> None:
        percent = max(0, min(100, int(percent)))
        with self._lock:
            endpoint = self._get_endpoint()
            if endpoint is not None:
                endpoint.SetMasterVolumeLevelScalar(percent / 100.0, None)

    def set_mute(self, muted: bool) -> None:
        with self._lock:
            endpoint = self._get_endpoint()
            if endpoint is not None:
                endpoint.SetMute(1 if muted else 0, None)