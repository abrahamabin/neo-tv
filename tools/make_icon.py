"""Builds the NeoTV launcher icons and TV banner from icon-source.jpg.

Run from the repo root: python3 tools/make_icon.py
"""
from PIL import Image, ImageDraw

import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RES = os.path.join(ROOT, "app", "src", "main", "res")
SOURCE = os.path.join(ROOT, "icon-source.jpg")

# The rounded square tile in the source image (the bright neon logo block).
TILE_BOX = (254, 254, 770, 769)
INSET = 6

FONT = {
    "N": ["10001", "11001", "10101", "10011", "10001", "10001", "10001"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "V": ["10001", "10001", "10001", "01010", "01010", "00100", "00100"],
    " ": ["00000"] * 7,
}


def load_tile():
    im = Image.open(SOURCE).convert("RGB")
    x0, y0, x1, y1 = TILE_BOX
    return im.crop((x0 + INSET, y0 + INSET, x1 - INSET, y1 - INSET))


def rounded_mask(size, radius_frac):
    """Anti-aliased rounded-square alpha mask."""
    ss = 4
    big = Image.new("L", (size * ss, size * ss), 0)
    d = ImageDraw.Draw(big)
    r = int(size * ss * radius_frac)
    d.rounded_rectangle((0, 0, size * ss - 1, size * ss - 1), radius=r, fill=255)
    return big.resize((size, size), Image.LANCZOS)


def icon_tile(tile, size, radius_frac=0.24):
    img = tile.resize((size, size), Image.LANCZOS).convert("RGBA")
    img.putalpha(rounded_mask(size, radius_frac))
    return img


def save_png(img, *parts):
    path = os.path.join(RES, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path, "PNG", optimize=True)


def render_banner(tile):
    w, h, ss = 640, 360, 2
    W, H = w * ss, h * ss
    banner = Image.new("RGB", (W, H))
    px = banner.load()
    for y in range(H):
        yy = (y + 0.5) / ss
        t = (yy / h) * 0.75
        for x in range(W):
            xx = (x + 0.5) / ss
            k = t + (xx / w) * 0.25
            r = int(22 + (10 - 22) * k)
            g = int(19 + (9 - 19) * k)
            b = int(48 + (22 - 48) * k)
            # soft violet glow behind the icon tile
            dx, dy = xx - 134.0, yy - 174.0
            dist = (dx * dx + dy * dy) ** 0.5
            if dist < 190:
                a = (1 - dist / 190) * 0.30
                r = int(r + (110 - r) * a)
                g = int(g + (84 - g) * a)
                b = int(b + (225 - b) * a)
            px[x, y] = (r, g, b)

    size = 180 * ss
    tile_img = icon_tile(tile, size, 0.235)
    banner.paste(tile_img, (44 * ss, 84 * ss), tile_img)

    draw = ImageDraw.Draw(banner)

    def pixel_text(text, x0, y0, p, fills):
        for ci, ch in enumerate(text):
            rows = FONT[ch]
            fill = fills[ci]
            for row in range(len(rows)):
                for col in range(len(rows[row])):
                    if rows[row][col] == "1":
                        x = x0 + (ci * 6 + col) * p
                        y = y0 + row * p
                        draw.rectangle((x, y, x + p - 1, y + p - 1), fill=fill)

    # "NEO" in cool white, "TV" in the neon pink of the logo.
    pixel_text(
        "NEOTV",
        256 * ss,
        132 * ss,
        8 * ss,
        [(236, 248, 255)] * 3 + [(255, 46, 147)] * 2,
    )

    return banner.resize((w, h), Image.LANCZOS)


def main():
    tile = load_tile()

    # Legacy launcher icons (rounded square with transparent corners).
    for name, size in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        save_png(icon_tile(tile, size), f"mipmap-{name}", "ic_launcher.png")

    # Adaptive icon foreground: the icon art centred in the safe zone.
    for name, size in {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}.items():
        canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        art = icon_tile(tile, round(size * 0.72), 0.235)
        off = (size - art.width) // 2
        canvas.paste(art, (off, off), art)
        save_png(canvas, f"mipmap-{name}", "ic_launcher_foreground.png")

    save_png(render_banner(tile), "drawable-xhdpi", "banner.png")
    print("done")


if __name__ == "__main__":
    main()
