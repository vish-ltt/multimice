from pathlib import Path
from PyInstaller.utils.hooks import collect_all

ROOT = Path(SPECPATH).resolve().parent.parent
datas, binaries, hiddenimports = collect_all("mediapipe")
a = Analysis(
    [str(ROOT / "agent-windows" / "main.py")],
    pathex=[str(ROOT / "agent-windows")],
    binaries=binaries,
    datas=datas,
    hiddenimports=hiddenimports,
    hookspath=[], hooksconfig={}, runtime_hooks=[], excludes=[], noarchive=False,
)
pyz = PYZ(a.pure)
exe = EXE(
    pyz, a.scripts, a.binaries, a.datas, [], name="multimice", debug=False,
    bootloader_ignore_signals=False, strip=False, upx=True, console=True,
    disable_windowed_traceback=False, argv_emulation=False, target_arch=None,
    codesign_identity=None, entitlements_file=None,
    icon=str(ROOT / "assets" / "multimice.ico"),
)
