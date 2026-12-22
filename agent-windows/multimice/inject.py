"""Windows SendInput wrapper. No-op on non-Windows systems."""
import ctypes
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

def _send(inp):
    if hasattr(ctypes, "windll"):
        if ctypes.windll.user32.SendInput(1, ctypes.byref(inp), ctypes.sizeof(inp)) != 1:
            raise ctypes.WinError()

def move(dx, dy):
    _send(INPUT(type=0, mi=MOUSEINPUT(dx, dy, 0, 0x0001, 0, 0)))

def button(button, pressed):
    flags = {(0, True): 0x0002, (0, False): 0x0004, (1, True): 0x0008, (1, False): 0x0010}
    _send(INPUT(type=0, mi=MOUSEINPUT(0, 0, 0, flags[(button, bool(pressed))], 0, 0)))

def type_text(text):
    if not hasattr(ctypes, "windll"):
        return
    for char in text:
        code = ord(char)
        down = INPUT(type=1, ki=KEYBDINPUT(0, code, 0x0004, 0, 0))
        up = INPUT(type=1, ki=KEYBDINPUT(0, code, 0x0004 | 0x0002, 0, 0))
        _send(down); _send(up)
