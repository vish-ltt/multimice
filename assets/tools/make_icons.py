"""Make the Windows icon used by the CI PyInstaller spec from the source logo."""
from pathlib import Path
from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[2]
source = ROOT / "assets" / "source" / "multimice-logo.jpg"
target = ROOT / "assets" / "multimice.ico"
image = Image.open(source).convert("RGB")
# The supplied logo has a white mark against a white JPEG background. Keep the
# whole logo on white rather than dropping white pixels and erasing the mouse.
image = ImageOps.fit(image, (256, 256), method=Image.Resampling.LANCZOS, centering=(0.5, 0.48))
image.save(target, format="ICO", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
print(target)
