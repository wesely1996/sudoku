"""Makes the Google Play images from the logos.

    python3 tools/store_graphics.py

- App listing (fastlane/metadata/android/en-US/images/): icon (512x512) and feature graphic (1024x500).
- Nightlight Studio developer page (branding/play-developer/): icon (512x512) and header (4096x2304).

Needs Pillow and the DejaVu fonts.
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "fastlane/metadata/android/en-US/images"
DEV = ROOT / "branding/play-developer"
NIGHT, GOLD = (14, 17, 22), (240, 200, 120)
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
    d.text((tx, 120), "Slavdoku", font=ImageFont.truetype(FONT, 88), fill=CREAM)
    d.rectangle((tx + 4, 252, tx + 120, 260), fill=RED)
    small = ImageFont.truetype(FONT_REGULAR, 34)
    d.text((tx, 290), "Classic · Killer · Jigsaw", font=small, fill=CREAM)
    d.text((tx, 336), "Diagonal X · Daily", font=small, fill=CREAM)
    d.text((tx, 396), "Offline. No ads.", font=ImageFont.truetype(FONT, 30), fill=RED)

    # Publisher mark, bottom right.
    emblem = Image.open(ROOT / "branding/nightlight_emblem.png").convert("RGBA").resize((40, 40), Image.LANCZOS)
    small = ImageFont.truetype(FONT_REGULAR, 20)
    label = "by Nightlight Studio"
    w = d.textlength(label, font=small)
    x = 1024 - 32 - w
    img.paste(emblem, (int(x) - 50, 440), emblem)
    d.text((x, 449), label, font=small, fill=CREAM)
    img.save(OUT / "featureGraphic.png")


def developer_page():
    """Nightlight Studio's Play developer page: the emblem as icon, the full logo on a night sky as header."""
    DEV.mkdir(parents=True, exist_ok=True)
    emblem = Image.open(ROOT / "branding/nightlight_emblem.png").convert("RGBA")
    icon = Image.new("RGBA", (512, 512), NIGHT + (255,))
    e = emblem.resize((512, 512), Image.LANCZOS)
    icon.alpha_composite(e)
    icon.convert("RGB").save(DEV / "icon.png")

    header = Image.new("RGB", (4096, 2304), NIGHT)
    logo = Image.open(ROOT / "branding/nightlight_studio.png").convert("RGBA")
    size = 1700
    logo = logo.resize((size, size), Image.LANCZOS)
    header.paste(logo, ((4096 - size) // 2, (2304 - size) // 2), logo)
    header.save(DEV / "header.png", optimize=True)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    icon()
    feature_graphic()
    developer_page()
