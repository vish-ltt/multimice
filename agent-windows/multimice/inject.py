"""Windows SendInput controller with a reversible local kill switch."""
import ctypes
import threading
from ctypes import wintypes

ULONG_PTR = ctypes.c_size_t


class MOUSEINPUT(ctypes.Structure):
    _fields_ = [("dx", wintypes.LONG), ("dy", wintypes.LONG), ("mouseData", wintypes.DWORD),
                ("dwFlags", wintypes.DWORD), ("time", wintypes.DWORD), ("dwExtraInfo", ULONG_PTR)]


class KEYBDINPUT(ctypes.Structure):
    _fields_ = [("wVk", wintypes.WORD), ("wScan", wintypes.WORD), ("dwFlags", wintypes.DWORD),
                ("time", wintypes.DWORD), ("dwExtraInfo", ULONG_PTR)]


class INPUT_UNION(ctypes.Union):
    _fields_ = [("mi", MOUSEINPUT), ("ki", KEYBDINPUT)]


class INPUT(ctypes.Structure):
    _anonymous_ = ("u",)
    _fields_ = [("type", wintypes.DWORD), ("u", INPUT_UNION)]


def _send_many(items):
    if not hasattr(ctypes, "windll"):
        return
    array = (INPUT * len(items))(*items)
    sent = ctypes.windll.user32.SendInput(len(items), array, ctypes.sizeof(INPUT))
    if sent != len(items):
        raise ctypes.WinError()


class Injector:
    def __init__(self, sender=None):
        self.enabled = True
        self._held: set[int] = set()
        self._lock = threading.RLock()
        self._send = sender or _send_many

    def move(self, dx, dy):
        with self._lock:
            if self.enabled:
                self._send([INPUT(type=0, mi=MOUSEINPUT(int(dx), int(dy), 0, 0x0001, 0, 0))])

    def button(self, button, pressed):
        flags = {(0, True): 0x0002, (0, False): 0x0004, (1, True): 0x0008, (1, False): 0x0010}
        key = (int(button), bool(pressed))
        if key not in flags:
            raise ValueError("unsupported mouse button")
        with self._lock:
            if pressed:
                if not self.enabled or button in self._held:
                    return
                self._held.add(button)
            elif button not in self._held:
                return
            else:
                self._held.remove(button)
            self._send([INPUT(type=0, mi=MOUSEINPUT(0, 0, 0, flags[key], 0, 0))])

    def scroll(self, amount):
        with self._lock:
            if self.enabled:
                wheel = (int(amount) * 120) & 0xFFFFFFFF
                self._send([INPUT(type=0, mi=MOUSEINPUT(0, 0, wheel, 0x0800, 0, 0))])

    def type_text(self, text):
        with self._lock:
            if not self.enabled:
                return
            events = []
            raw = str(text).encode("utf-16-le", errors="replace")
            for offset in range(0, len(raw), 2):
                unit = raw[offset] | (raw[offset + 1] << 8)
                events.append(INPUT(type=1, ki=KEYBDINPUT(0, unit, 0x0004, 0, 0)))
                events.append(INPUT(type=1, ki=KEYBDINPUT(0, unit, 0x0004 | 0x0002, 0, 0)))
            for offset in range(0, len(events), 256):
                self._send(events[offset:offset + 256])

    def release_all(self):
        with self._lock:
            for button in tuple(self._held):
                flags = 0x0004 if button == 0 else 0x0010
                self._send([INPUT(type=0, mi=MOUSEINPUT(0, 0, 0, flags, 0, 0))])
            self._held.clear()

    def toggle(self):
        with self._lock:
            self.enabled = not self.enabled
            if not self.enabled:
                self.release_all()
            return self.enabled


def start_kill_switch(injector):
    """Register Ctrl+Alt+Esc on Windows; no-op on Linux test runners."""
    if not hasattr(ctypes, "windll"):
        return None

    ready = threading.Event()
    errors = []
    def hotkey_loop():
        user32 = ctypes.windll.user32
        MOD_ALT, MOD_CONTROL, VK_ESCAPE, WM_HOTKEY = 0x0001, 0x0002, 0x1B, 0x0312

        class MSG(ctypes.Structure):
            _fields_ = [("hwnd", wintypes.HWND), ("message", wintypes.UINT), ("wParam", wintypes.WPARAM),
                        ("lParam", wintypes.LPARAM), ("time", wintypes.DWORD), ("pt_x", wintypes.LONG), ("pt_y", wintypes.LONG)]

        if not user32.RegisterHotKey(None, 1, MOD_CONTROL | MOD_ALT, VK_ESCAPE):
            errors.append(ctypes.WinError())
            ready.set()
            return
        ready.set()
        msg = MSG()
        try:
            while user32.GetMessageW(ctypes.byref(msg), None, 0, 0) > 0:
                if msg.message == WM_HOTKEY and msg.wParam == 1:
                    enabled = injector.toggle()
                    print("Input injection resumed" if enabled else "Input injection stopped", flush=True)
        finally:
            user32.UnregisterHotKey(None, 1)

    thread = threading.Thread(target=hotkey_loop, name="multimice-kill-switch", daemon=True)
    thread.start()
    if not ready.wait(5):
        raise RuntimeError("Ctrl+Alt+Esc kill switch did not initialize")
    if errors:
        raise errors[0]
    return thread
