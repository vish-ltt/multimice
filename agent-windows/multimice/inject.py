"""Windows SendInput controller with a reversible local kill switch."""
import ctypes
import threading
from ctypes import wintypes

ULONG_PTR = ctypes.c_size_t

MOUSEEVENTF_MOVE = 0x0001
MOUSEEVENTF_LEFTDOWN = 0x0002
MOUSEEVENTF_LEFTUP = 0x0004
MOUSEEVENTF_RIGHTDOWN = 0x0008
MOUSEEVENTF_RIGHTUP = 0x0010
MOUSEEVENTF_MIDDLEDOWN = 0x0020
MOUSEEVENTF_MIDDLEUP = 0x0040
MOUSEEVENTF_WHEEL = 0x0800
MOUSEEVENTF_HWHEEL = 0x1000
KEYEVENTF_KEYUP = 0x0002
KEYEVENTF_UNICODE = 0x0004

# Special keys sent by the phone's KEY frame, mapped to Windows virtual-key codes.
SPECIAL_KEYS = {
    1: 0x08,   # Backspace
    2: 0x09,   # Tab
    3: 0x0D,   # Enter
    4: 0x1B,   # Escape
    5: 0x25,   # Left
    6: 0x26,   # Up
    7: 0x27,   # Right
    8: 0x28,   # Down
    9: 0x2E,   # Delete
    10: 0x2C,  # PrtSc
}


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


def _mouse(flags, data=0):
    return INPUT(type=0, mi=MOUSEINPUT(0, 0, data & 0xFFFFFFFF, flags, 0, 0))


class Injector:
    # Button id -> (down flag, up flag). 0 = left, 1 = right, 2 = middle.
    BUTTONS = {
        0: (MOUSEEVENTF_LEFTDOWN, MOUSEEVENTF_LEFTUP),
        1: (MOUSEEVENTF_RIGHTDOWN, MOUSEEVENTF_RIGHTUP),
        2: (MOUSEEVENTF_MIDDLEDOWN, MOUSEEVENTF_MIDDLEUP),
    }

    def __init__(self, sender=None):
        self.enabled = True
        self._held: set[int] = set()
        self._lock = threading.RLock()
        self._send = sender or _send_many

    def move(self, dx, dy):
        with self._lock:
            if self.enabled:
                self._send([INPUT(type=0, mi=MOUSEINPUT(int(dx), int(dy), 0, MOUSEEVENTF_MOVE, 0, 0))])

    def button(self, button, pressed):
        button = int(button)
        if button not in self.BUTTONS:
            raise ValueError("unsupported mouse button")
        down, up = self.BUTTONS[button]
        with self._lock:
            if pressed:
                if not self.enabled or button in self._held:
                    return
                self._held.add(button)
                self._send([_mouse(down)])
            else:
                if button not in self._held:
                    return
                self._held.remove(button)
                self._send([_mouse(up)])

    def scroll(self, amount):
        with self._lock:
            if self.enabled:
                self._send([_mouse(MOUSEEVENTF_WHEEL, int(amount) * 120)])

    def hscroll(self, amount):
        with self._lock:
            if self.enabled:
                self._send([_mouse(MOUSEEVENTF_HWHEEL, int(amount) * 120)])

    def key(self, code):
        code = int(code)
        if code in (11, 12):
            with self._lock:
                if self.enabled:
                    vk = 0x43 if code == 11 else 0x56
                    self._send([
                        INPUT(type=1, ki=KEYBDINPUT(0x11, 0, 0, 0, 0)),
                        INPUT(type=1, ki=KEYBDINPUT(vk, 0, 0, 0, 0)),
                        INPUT(type=1, ki=KEYBDINPUT(vk, 0, KEYEVENTF_KEYUP, 0, 0)),
                        INPUT(type=1, ki=KEYBDINPUT(0x11, 0, KEYEVENTF_KEYUP, 0, 0)),
                    ])
            return
        if code not in SPECIAL_KEYS:
            raise ValueError("unsupported key")
        vk = SPECIAL_KEYS[code]
        with self._lock:
            if not self.enabled:
                return
            self._send([
                INPUT(type=1, ki=KEYBDINPUT(vk, 0, 0, 0, 0)),
                INPUT(type=1, ki=KEYBDINPUT(vk, 0, KEYEVENTF_KEYUP, 0, 0)),
            ])

    def type_text(self, text):
        with self._lock:
            if not self.enabled:
                return
            events = []
            raw = str(text).encode("utf-16-le", errors="replace")
            for offset in range(0, len(raw), 2):
                unit = raw[offset] | (raw[offset + 1] << 8)
                events.append(INPUT(type=1, ki=KEYBDINPUT(0, unit, KEYEVENTF_UNICODE, 0, 0)))
                events.append(INPUT(type=1, ki=KEYBDINPUT(0, unit, KEYEVENTF_UNICODE | KEYEVENTF_KEYUP, 0, 0)))
            for offset in range(0, len(events), 256):
                self._send(events[offset:offset + 256])

    def release_all(self):
        with self._lock:
            for button in tuple(self._held):
                self._send([_mouse(self.BUTTONS[button][1])])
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
