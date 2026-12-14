#!/usr/bin/env python3
"""Renders the 1024x500 Play Store feature graphic. Needs Pillow and macOS fonts."""
from PIL import Image, ImageDraw, ImageFont
import os

S = 2
W, H = 1024 * S, 500 * S
BG, INK, SOFT = (0xDF, 0xF4, 0xF1), (0x16, 0x32, 0x3A), (0x4C, 0x6A, 0x72)
FONT = '/System/Library/Fonts/Supplemental/Arial Rounded Bold.ttf'

img = Image.new('RGB', (W, H), BG)
d = ImageDraw.Draw(img, 'RGBA')

# soft blobs, same family as the app's background
d.ellipse([-120 * S, 330 * S, 260 * S, 640 * S], fill=(0xFF, 0xE3, 0xA3, 150))
d.ellipse([760 * S, -150 * S, 1160 * S, 160 * S], fill=(0xFF, 0xC4, 0xD9, 130))

# tile grid on the right
t, gap, r = 130 * S, 22 * S, 34 * S
x0, y0 = 700 * S, (H - (2 * t + gap)) // 2
for (i, j), c in {(0, 0): (0xFF, 0x5A, 0x4E, 255), (1, 0): (0xFF, 0xD2, 0x3F, 255),
                  (0, 1): (*INK, 255), (1, 1): (*INK, 26)}.items():
    x, y = x0 + i * (t + gap), y0 + j * (t + gap)
    d.rounded_rectangle([x, y + 8 * S, x + t, y + t + 8 * S], r, fill=(*INK, 22))  # lip
    d.rounded_rectangle([x, y, x + t, y + t], r, fill=c)

title = ImageFont.truetype(FONT, 92 * S)
sub = ImageFont.truetype(FONT, 28 * S)
d.text((72 * S, 160 * S), 'Minigames', font=title, fill=INK)
d.text((76 * S, 285 * S), 'Slide Puzzle  \u2022  Minesweeper  \u2022  Asteroids', font=sub, fill=SOFT)
d.rounded_rectangle([76 * S, 352 * S, 196 * S, 362 * S], 5 * S, fill=(0xFF, 0x5A, 0x4E))

out = 'app/src/main/play/listings/en-US/graphics/feature-graphic/feature-graphic.png'
os.makedirs(os.path.dirname(out), exist_ok=True)
img.resize((1024, 500), Image.LANCZOS).save(out)
