# -*- mode: python ; coding: utf-8 -*-
from pathlib import Path
from PyInstaller.utils.hooks import collect_all

# SPECPATH is the folder that contains this spec file (agent-windows/).
AGENT_DIR = Path(SPECPATH).resolve()

md_datas, md_binaries, md_hidden = collect_all("mediapipe")
crypto_datas, crypto_binaries, crypto_hidden = collect_all("cryptography")
qr_datas, qr_binaries, qr_hidden = collect_all("qrcode")
zc_datas, zc_binaries, zc_hidden = collect_all("zeroconf")
datas = md_datas + crypto_datas + qr_datas + zc_datas
binaries = md_binaries + crypto_binaries + qr_binaries + zc_binaries
hiddenimports = md_hidden + crypto_hidden + qr_hidden + zc_hidden

a = Analysis(
    [str(AGENT_DIR / "main.py")],
    pathex=[str(AGENT_DIR)],
    binaries=binaries,
    datas=datas,
    hiddenimports=hiddenimports,
    hookspath=[],
    hooksconfig={},
    runtime_hooks=[],
    excludes=["torch"],
    noarchive=False,
)
pyz = PYZ(a.pure)

exe = EXE(
    pyz,
    a.scripts,
    a.binaries,
    a.datas,
    [],
    name="multimice",
    debug=False,
    bootloader_ignore_signals=False,
    strip=False,
    upx=False,
    console=True,
    disable_windowed_traceback=False,
    argv_emulation=False,
    target_arch=None,
    codesign_identity=None,
    entitlements_file=None,
    )
