"""Generate every multimice app icon from assets/source/multimice-logo.png."""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "assets" / "source" / "multimice-logo.png"
RES = ROOT / "android-app" / "app" / "src" / "main" / "res"
WIN_ICO = ROOT / "agent-windows" / "multimice.ico"
GENERATED = ROOT / "assets" / "generated"

LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
FOREGROUND = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
WINDOWS_SIZES = [(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)]


def load_logo():
    img = Image.open(SOURCE).convert("RGBA")
    w, h = img.size
    # Turn the cream background transparent, starting from each corner.
    for seed in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
        ImageDraw.floodfill(img, seed, (0, 0, 0, 0), thresh=40)
    img = img.crop(img.split()[3].getbbox())
    side = max(img.size)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(img, ((side - img.width) // 2, (side - img.height) // 2), img)
    return square


def fitted(logo, size, fill):
    inner = round(size * fill)
    scaled = logo.resize((inner, inner), Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    offset = (size - inner) // 2
    canvas.paste(scaled, (offset, offset), scaled)
    return canvas


def main():
    logo = load_logo()

    # Legacy launcher icons: remove old ic_launcher* files first so none clash.
    for density, size in LEGACY.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        for old in folder.glob("ic_launcher*"):
            old.unlink()
        icon = fitted(logo, size, 0.92)
        icon.save(folder / "ic_launcher.png")
        icon.save(folder / "ic_launcher_round.png")

    # Adaptive icon foreground: the logo sits inside the 66 dp safe zone.
    for density, size in FOREGROUND.items():
        folder = RES / f"mipmap-{density}"
        fitted(logo, size, 0.62).save(folder / "ic_launcher_foreground.png")

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    for old in anydpi.glob("ic_launcher*.xml"):
        old.unlink()
    adaptive = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@drawable/ic_launcher_background"/>\n'
        '    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>\n'
        '</adaptive-icon>\n'
    )
    (anydpi / "ic_launcher.xml").write_text(adaptive, encoding="utf-8")
    (anydpi / "ic_launcher_round.xml").write_text(adaptive, encoding="utf-8")

    drawable = RES / "drawable"
    drawable.mkdir(parents=True, exist_ok=True)
    (drawable / "ic_launcher_background.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
        '    <solid android:color="#FFFFFF"/>\n'
        '</shape>\n',
        encoding="utf-8",
    )

    # Windows icon for the laptop app (exe, shortcut, taskbar).
    WIN_ICO.parent.mkdir(parents=True, exist_ok=True)
    fitted(logo, 256, 0.95).save(WIN_ICO, format="ICO", sizes=WINDOWS_SIZES)

    # Play Store icon (512 px).
    GENERATED.mkdir(parents=True, exist_ok=True)
    fitted(logo, 512, 0.9).save(GENERATED / "playstore-icon.png")

    print("Android icons written to:", RES)
    print("Windows icon written to:", WIN_ICO)
    print("Play Store icon written to:", GENERATED / "playstore-icon.png")


if __name__ == "__main__":
    main()