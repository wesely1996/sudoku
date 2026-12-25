"""Makes the Google Play store icon (512x512) and feature graphic (1024x500) from the logo.

    python3 tools/store_graphics.py

Writes to fastlane/metadata/android/en-US/images/. Needs Pillow and the DejaVu fonts.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "fastlane/metadata/android/en-US/images"
NAVY, RED, CREAM = (27, 42, 72), (209, 39, 50), (243, 233, 210)
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_REGULAR = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def icon():
    # Same look as the adaptive launcher icon: the foreground layer on a white background.
    fg = Image.open(ROOT / "app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png").convert("RGBA")
    img = Image.new("RGBA", fg.size, (255, 255, 255, 255))
    img.alpha_composite(fg)
    img.resize((512, 512), Image.LANCZOS).convert("RGB").save(OUT / "icon.png")


def feature_graphic():
    img = Image.new("RGB", (1024, 500), NAVY)
    d = ImageDraw.Draw(img)
    tile = 380
    x0, y0 = 60, (500 - tile) // 2
    d.rounded_rectangle((x0, y0, x0 + tile, y0 + tile), radius=48, fill=(255, 255, 255))
    emblem = Image.open(ROOT / "app/src/main/res/drawable-nodpi/logo_emblem.png").convert("RGBA")
    size = tile - 50
    emblem = emblem.resize((size, round(size * emblem.height / emblem.width)), Image.LANCZOS)
    img.paste(emblem, (x0 + (tile - emblem.width) // 2, y0 + (tile - emblem.height) // 2), emblem)

    tx = x0 + tile + 56
    d.text((tx, 120), "Sudoku", font=ImageFont.truetype(FONT, 104), fill=CREAM)
    d.rectangle((tx + 4, 252, tx + 120, 260), fill=RED)
    small = ImageFont.truetype(FONT_REGULAR, 34)
    d.text((tx, 290), "Classic · Killer · Jigsaw", font=small, fill=CREAM)
    d.text((tx, 336), "Diagonal X · Daily", font=small, fill=CREAM)
    d.text((tx, 396), "Offline. No ads.", font=ImageFont.truetype(FONT, 30), fill=RED)
    img.save(OUT / "featureGraphic.png")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    icon()
    feature_graphic()
