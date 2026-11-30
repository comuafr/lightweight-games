#!/usr/bin/env python3
"""Builds the feature graphics from the launcher mark, and the product icon from the key art
store/play/feature-final.png. Needs Pillow and numpy.

  store/play/feature_1024x500_<lang>.png        feature graphics of the six listing languages
  store/play/product_icon_unlock_all_512.png    icon of the in-app product

The application icon, on the devices and in the store (store/play/icon_512.png), is the light vector mark
(androidApp/src/main/res/drawable/ic_launcher_fg.xml): it is not built from this art. Screenshots are not touched. Usage: tools/icons/gen_store_art.py
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SOURCE = os.path.join(ROOT, "store/play/feature-final.png")
PLAY = os.path.join(ROOT, "store/play")
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"

# The key art is a rounded tile on a white page: what lies inside this rounded square (source pixels, 1024 wide)
# is the picture; the rest (page, corners, rim) is repainted from the picture's own edge.
INNER_MARGIN, INNER_RADIUS = 62, 170

NAVY = (23, 9, 76)
YELLOW = (255, 212, 38)

# Colors of the launcher mark, which the feature graphics are drawn from.
BG = (0x2E, 0xC4, 0xB6)
DOT = (0xFF, 0x5A, 0x36)
DARK = (0x14, 0x3A, 0x44)
SS = 4  # supersampling
WHITE = (255, 255, 255)


def extended(side):
    """The picture centred in a [side] x [side] square, its background carried out to the edges."""
    src = np.asarray(Image.open(SOURCE).convert("RGB"), dtype=np.float32)
    n = src.shape[0]
    pad = (side - n) // 2
    ys, xs = np.mgrid[0:side, 0:side].astype(np.float32)
    ys, xs = ys - pad, xs - pad
    # Nearest point of the inner rounded square, for every pixel of the output.
    lo, hi = INNER_MARGIN + INNER_RADIUS, n - 1 - INNER_MARGIN - INNER_RADIUS
    cx, cy = np.clip(xs, lo, hi), np.clip(ys, lo, hi)
    dx, dy = xs - cx, ys - cy
    dist = np.hypot(dx, dy)
    k = np.minimum(1.0, INNER_RADIUS / np.maximum(dist, 1e-6))
    px = np.clip(np.rint(cx + dx * k), 0, n - 1).astype(int)
    py = np.clip(np.rint(cy + dy * k), 0, n - 1).astype(int)
    out = Image.fromarray(src[py, px].astype(np.uint8))
    # Smooth the carried colours (they would otherwise streak), then lay the untouched picture back on top.
    soft = out.filter(ImageFilter.GaussianBlur(60))
    # Away from the picture the carried colours fade into plain navy.
    fade = np.clip((dist - INNER_RADIUS + 10.0) / 90.0, 0.0, 1.0)
    soft = Image.composite(Image.new("RGB", soft.size, NAVY), soft, Image.fromarray((fade * 255).astype(np.uint8)))
    keep = np.clip((INNER_RADIUS - dist) / 40.0, 0.0, 1.0)  # feathered over the last 40 px
    mask = Image.fromarray((keep * 255).astype(np.uint8))
    return Image.composite(out, soft, mask)


def square(size):
    return extended(1024).resize((size, size), Image.LANCZOS)


def mark(size, offset=(0, 0), view=108.0):
    """The launcher mark on a transparent square of [size] px (viewport [view])."""
    s = size * SS / view
    img = Image.new("RGBA", (size * SS, size * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    w = 11 * s
    pts = [(26, 42), (52, 42)]
    pts += [(52 + 10 * math.cos(math.radians(a)), 52 + 10 * math.sin(math.radians(a))) for a in range(-90, 91, 3)]
    pts += [(52, 62), (36, 62)]
    # Stamp round discs along the path (a polyline joint leaves spikes on the curve).
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        n = max(1, int(math.hypot(x1 - x0, y1 - y0) * 4))
        for k in range(n + 1):
            x = (x0 + (x1 - x0) * k / n) * s
            y = (y0 + (y1 - y0) * k / n) * s
            d.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2], fill=WHITE)
    cx, cy, r = 77 * s, 48 * s, 9 * s
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=DOT)
    return img


def wrap(draw, text, font, room):
    """Greedy word wrap of [text] to [room] px."""
    lines, cur = [], ""
    for word in text.split():
        trial = (cur + " " + word).strip()
        if draw.textlength(trial, font=font) <= room or not cur:
            cur = trial
        else:
            lines.append(cur)
            cur = word
    lines.append(cur)
    return lines


def feature(path, title, tagline):
    w, h = 1024, 500
    img = Image.new("RGBA", (w * SS, h * SS), BG + (255,))
    # The mark only fills about 61% of the launcher viewport: draw it larger so the zigzag and the
    # dot (viewport x 20..86, y 36..68) span ~480 px, centred in the left half.
    view_w = 66.0
    k = 430.0 / view_w
    side = round(108 * k)
    m = mark(side)
    dx = round(250 - 53.0 * k)
    dy = round(250 - 52.0 * k)
    img.paste(m, (dx * SS, dy * SS), m)
    img = img.resize((w, h), Image.LANCZOS).convert("RGB")
    d = ImageDraw.Draw(img)
    left, right = 530, w - 36
    room = right - left
    big = ImageFont.truetype(FONT, 100)
    while d.textlength(title, font=big) > room:
        big = ImageFont.truetype(FONT, big.size - 2)
    small = ImageFont.truetype(FONT, 38)
    lines = wrap(d, tagline, small, room)
    block = big.size + 24 + len(lines) * 50
    y = (h - block) // 2 - 10
    d.text((left, y), title, font=big, fill=WHITE)
    y += big.size + 24
    for line in lines:
        d.text((left + 4, y), line, font=small, fill=DARK)
        y += 50
    img.save(path)


def rounded_mask(size, radius):
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size * 4 - 1, size * 4 - 1], radius=radius * 4, fill=255)
    return mask.resize((size, size), Image.LANCZOS)


def product_icon(path):
    """The picture with an open padlock, so that the purchase does not look like the app itself."""
    s = 4
    img = square(512 * s).convert("RGBA")
    d = ImageDraw.Draw(img)

    def box(*v):
        return [c * s for c in v]

    d.ellipse(box(318, 318, 498, 498), fill=(255, 212, 38, 255), outline=(255, 255, 255, 255), width=8 * s)
    ink = (30, 16, 88, 255)
    # Shackle, open on the right, then the body and its keyhole.
    d.arc(box(362, 344, 428, 410), 180, 360, fill=ink, width=14 * s)
    d.line(box(369, 376, 369, 408), fill=ink, width=14 * s)
    d.rounded_rectangle(box(358, 400, 458, 468), radius=12 * s, fill=ink)
    d.ellipse(box(399, 418, 417, 436), fill=(255, 212, 38, 255))
    d.rectangle(box(404, 430, 412, 452), fill=(255, 212, 38, 255))
    img = img.resize((512, 512), Image.LANCZOS)
    img.putalpha(rounded_mask(512, 96))
    img.save(path)


def main():
    # The app exists in English and French only, so the other store languages keep the title "Light Games".
    for code, title, tagline in (
        ("en", "Light Games", "16 tiny offline games. No ads."),
        ("fr", "Jeux Légers", "16 mini-jeux hors ligne. Sans pub."),
        ("es", "Light Games", "16 minijuegos sin conexión. Sin anuncios."),
        ("de", "Light Games", "16 Mini-Spiele ohne Internet. Keine Werbung."),
        ("it", "Light Games", "16 mini-giochi offline. Niente pubblicità."),
        ("pt-BR", "Light Games", "16 minijogos offline. Sem anúncios."),
    ):
        feature(os.path.join(PLAY, f"feature_1024x500_{code}.png"), title, tagline)
    product_icon(os.path.join(PLAY, "product_icon_unlock_all_512.png"))
    print("ok")


if __name__ == "__main__":
    main()
