#!/usr/bin/env python3
"""25×25 Glyph silhouettes.

The still masks live in app/.../art/Silhouettes.kt and the eyes are drawn in
CharacterArt.kt. This script regenerates docs/glyph-preview-sheet.png, the
Glyph Toy thumbnails, and the launcher art. Re-copy the mask strings into
Silhouettes.kt if you change a shape.

Shapes are scaled in toward the centre (see SHAPE_SHRINK) so they sit inside
the circular visible area of the Phone (3) matrix.
"""
import math
from PIL import Image, ImageDraw

SIZE = 25
SCALE = 18

# layer: 0 empty, 1 body, 2 eye, 3 badge, 4 star
COLORS = {
    "hex": {1: (232, 93, 20), 2: (28, 16, 12), 3: (255, 176, 64), 4: (255, 244, 214)},
    "cloud": {1: (220, 48, 48), 2: (28, 12, 12), 3: (220, 48, 48), 4: (255, 244, 214)},
    "burst": {1: (242, 163, 36), 2: (36, 20, 8), 3: (242, 163, 36), 4: (255, 244, 214)},
    "drop": {1: (36, 122, 232), 2: (8, 18, 36), 3: (36, 122, 232), 4: (255, 244, 214)},
    "triangle": {1: (150, 98, 62), 2: (28, 16, 10), 3: (150, 98, 62), 4: (255, 244, 214)},
}


def sd_hex_pointy(px, py, r):
    px, py = abs(px), abs(py)
    kx, ky, kz = -0.86602540378, 0.5, 0.57735026919
    dot = kx * px + ky * py
    if dot > 0:
        dot = 0
    px -= 2.0 * dot * kx
    py -= 2.0 * dot * ky
    px -= max(-kz * r, min(px, kz * r))
    py -= r
    return math.hypot(px, py) * (1 if py > 0 else -1)


def sd_hex_flat(x, y, r):
    return sd_hex_pointy(y, x, r)


def sd_circle(x, y, r):
    return math.hypot(x, y) - r


def sd_polygon(x, y, verts):
    """Signed distance to a polygon. Negative inside."""
    n = len(verts)
    d = float("inf")
    inside = False
    for i in range(n):
        x1, y1 = verts[i]
        x2, y2 = verts[(i + 1) % n]
        # winding
        if ((y1 > y) != (y2 > y)) and (x < (x2 - x1) * (y - y1) / (y2 - y1 + 1e-12) + x1):
            inside = not inside
        # segment distance
        vx, vy = x2 - x1, y2 - y1
        l2 = vx * vx + vy * vy
        t = 0 if l2 == 0 else max(0, min(1, ((x - x1) * vx + (y - y1) * vy) / l2))
        dx, dy = x - (x1 + t * vx), y - (y1 + t * vy)
        d = min(d, math.hypot(dx, dy))
    return -d if inside else d


def burst(x, y):
    a = math.atan2(y, x)
    # Eight spikes. Higher power = thinner points, still a solid core.
    s = abs(math.cos(4 * a))
    radius = 5.55 + 6.05 * (s ** 1.05)
    return math.hypot(x, y) - radius


def droplet_inside(px, py):
    """Point-up drop: sharp tip, round belly. px/py are pixel-center coords."""
    cy, r = 15.15, 7.55
    tip = 2.15
    if py >= cy - 1.2:
        return (px - 12.15) ** 2 + (py - cy) ** 2 <= r * r
    if py < tip or py > cy + r:
        return False
    y1 = cy - 1.2
    w1 = math.sqrt(max(0.0, r * r - (y1 - cy) ** 2))
    t = (py - tip) / (y1 - tip)
    t = max(0.0, min(1.0, t))
    half = w1 * (t ** 1.45)
    return abs(px - 12.15) <= half


def triangle(x, y):
    # Inset vertices so the outward round still fits the grid.
    verts = [(0.0, -7.4), (7.15, 6.7), (-7.15, 6.7)]
    return sd_polygon(x, y, verts) - 2.55


# Shrink toward the 25×25 centre so the whole character, eyes included,
# sits about one to two LEDs inside the circular visible area
# (radius 12 around pixel 12,12). Burst and Triangle needed more inset
# because their tips reached the corners, which are outside the circle.
SHAPE_SHRINK = {
    "hex": 1.08,
    "cloud": 1.08,
    "burst": 1.18,
    "drop": 1.08,
    "triangle": 1.18,
}


def body_mask(name, x, y):
    """x,y pixel coords 0..24. Return True if body."""
    px = x + 0.5
    py = y + 0.5
    shrink = SHAPE_SHRINK[name]
    px = 12.5 + (px - 12.5) * shrink
    py = 12.5 + (py - 12.5) * shrink
    if name == "hex":
        # Flat hex, then dilate so the corners round off like the avatar.
        cx, cy, r = 12.05, 11.85, 7.15
        # -0.8 erodes the dilated hex just enough to knock off the one-pixel tip.
        return sd_hex_flat(px - cx, py - cy, r) - 2.15 < -0.8
    if name == "cloud":
        cx, cy = 12.15, 12.45
        blobs = [
            (-5.15, -1.7, 4.75),
            (0.1, -3.65, 4.95),
            (5.2, -1.55, 4.6),
            (-5.2, 1.85, 4.15),
            (-0.7, 2.85, 4.25),
            (4.05, 2.45, 4.05),
            (0.1, 0.15, 5.05),
        ]
        for bx, by, br in blobs:
            if math.hypot(px - (cx + bx), py - (cy + by)) <= br:
                return True
        return False
    if name == "burst":
        return burst(px - 12.0, py - 12.2) < 0
    if name == "drop":
        return droplet_inside(px, py)
    if name == "triangle":
        return triangle(px - 12.15, py - 12.35) < 0
    return False


# Integer shift, in LEDs, applied to both eyes.
GAZE = {
    "center": (0, 0),
    "left": (-1, 0),
    "right": (1, 0),
    "up": (0, -1),
    "down": (0, 1),
}

# Origin (left column, top row) of the left eye. The right eye is 5 columns over
# (3-wide oval + 2-wide gap).
ANCHOR = {
    "hex": (8, 7),
    "cloud": (8, 8),
    "burst": (9, 9),
    "drop": (8, 12),
    "triangle": (9, 11),
}

# 3 wide by 4 tall, pinched at the top and bottom so it reads as a vertical oval.
OVAL = {
    (1, 0),
    (0, 1), (1, 1), (2, 1),
    (0, 2), (1, 2), (2, 2),
    (1, 3),
}
# Closed lid: one horizontal dash through the middle of the oval.
SLIT = {(0, 2), (1, 2), (2, 2)}


def eye_pixels(name, gaze, blink):
    ax, ay = ANCHOR[name]
    gx, gy = GAZE[gaze]
    left = (ax + gx, ay + gy)
    right = (ax + 5 + gx, ay + gy)
    shape = SLIT if blink else OVAL
    pts = []
    for ox, oy in (left, right):
        for dx, dy in shape:
            x, y = ox + dx, oy + dy
            if 0 <= x < SIZE and 0 <= y < SIZE:
                pts.append((x, y))
    return pts


def render(name, gaze="center", blink=False):
    grid = [[0] * SIZE for _ in range(SIZE)]
    for y in range(SIZE):
        for x in range(SIZE):
            if body_mask(name, x, y):
                grid[y][x] = 1
    # Drop isolated specks (a cloud blob can leave a one-pixel drip).
    for _ in range(2):
        kill = []
        for y in range(SIZE):
            for x in range(SIZE):
                if grid[y][x] != 1:
                    continue
                neighbors = 0
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < SIZE and 0 <= yy < SIZE and grid[yy][xx] != 0:
                        neighbors += 1
                if neighbors <= 1:
                    kill.append((x, y))
        for x, y in kill:
            grid[y][x] = 0

    # Mirror the body so integer sampling doesn't leave a lopsided silhouette.
    for y in range(SIZE):
        for x in range(12):
            if grid[y][x] or grid[y][24 - x]:
                grid[y][x] = grid[y][24 - x] = 1
    for x, y in eye_pixels(name, gaze, blink):
        if grid[y][x] != 0:
            grid[y][x] = 2
    return grid


def draw_grid(grid, name, scale=SCALE):
    img = Image.new("RGB", (SIZE * scale, SIZE * scale), (8, 8, 10))
    draw = ImageDraw.Draw(img)
    pal = COLORS[name]
    for y in range(SIZE):
        for x in range(SIZE):
            v = grid[y][x]
            if v == 0:
                continue
            color = pal[v]
            pad = 2
            draw.rounded_rectangle(
                [x * scale + pad, y * scale + pad, (x + 1) * scale - pad, (y + 1) * scale - pad],
                radius=4,
                fill=color,
            )
    return img


def _font(size, bold=False):
    from PIL import ImageFont
    path = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
    try:
        return ImageFont.truetype(path, size)
    except OSError:
        return ImageFont.load_default()


def color_led(grid, name, scale):
    img = Image.new("RGBA", (SIZE * scale, SIZE * scale), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    palette = COLORS[name]
    for y in range(SIZE):
        for x in range(SIZE):
            value = grid[y][x]
            if value == 0:
                fill = (18, 18, 20, 255)
            else:
                rgb = palette[value]
                fill = (*rgb, 255)
            pad = max(1, scale // 9)
            box = [x * scale + pad, y * scale + pad, (x + 1) * scale - pad, (y + 1) * scale - pad]
            draw.rounded_rectangle(box, radius=max(1, scale // 6), fill=fill)
    return img


def mono_led(grid, scale):
    img = Image.new("RGB", (SIZE * scale, SIZE * scale), (8, 8, 10))
    draw = ImageDraw.Draw(img)
    for y in range(SIZE):
        for x in range(SIZE):
            # Body lights. Eyes stay dark, which is what the matrix can do.
            if grid[y][x] != 1:
                continue
            pad = max(1, scale // 9)
            box = [x * scale + pad, y * scale + pad, (x + 1) * scale - pad, (y + 1) * scale - pad]
            draw.rounded_rectangle(box, radius=max(1, scale // 6), fill=(255, 236, 210))
    return img


def main():
    import os
    root = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
    names = ["hex", "cloud", "burst", "drop", "triangle"]
    titles = {
        "hex": "Hex",
        "cloud": "Cloud",
        "burst": "Burst",
        "drop": "Drop",
        "triangle": "Triangle",
    }
    poses = [
        ("Rest", "center", False),
        ("Blink", "center", True),
        ("Look left", "left", False),
        ("Look right", "right", False),
        ("Look up", "up", False),
    ]
    scale = 10
    cell = SIZE * scale
    label_w = 150
    header_h = 118
    row_label_h = 0
    margin = 36
    width = margin * 2 + label_w + cell * len(names)
    height = margin * 2 + header_h + (cell + 28) * (len(poses) + 1) + 70
    sheet = Image.new("RGB", (width, height), (7, 7, 8))
    draw = ImageDraw.Draw(sheet)
    draw.text((margin, margin), "Unofficial GrokBot Glyphs", font=_font(36, bold=True), fill=(244, 241, 234))
    draw.text(
        (margin, margin + 46),
        "25×25 frames for Nothing Phone (3). Colour is the avatar. The last row is the white matrix.",
        font=_font(16),
        fill=(183, 177, 166),
    )
    for index, name in enumerate(names):
        x = margin + label_w + index * cell
        draw.text((x + 8, margin + header_h - 28), titles[name], font=_font(16, bold=True), fill=(244, 241, 234))
    for row, (label, gaze, blink) in enumerate(poses):
        y = margin + header_h + row * (cell + 28)
        draw.text((margin, y + cell // 2 - 8), label, font=_font(16), fill=(183, 177, 166))
        for col, name in enumerate(names):
            grid = render(name, gaze, blink)
            sheet.paste(color_led(grid, name, scale).convert("RGB"), (margin + label_w + col * cell, y))
    mono_row = margin + header_h + len(poses) * (cell + 28)
    draw.text((margin, mono_row + cell // 2 - 8), "Matrix", font=_font(16), fill=(183, 177, 166))
    for col, name in enumerate(names):
        grid = render(name, "center", False)
        sheet.paste(mono_led(grid, scale), (margin + label_w + col * cell, mono_row))
    foot = mono_row + cell + 16
    draw.text(
        (margin, foot),
        "On the phone the LEDs are one colour. Eyes are unlit pixels, not black paint.",
        font=_font(15),
        fill=(183, 177, 166),
    )
    docs = os.path.join(root, "docs")
    os.makedirs(docs, exist_ok=True)
    sheet_path = os.path.join(docs, "glyph-preview-sheet.png")
    sheet.save(sheet_path, optimize=True)
    print("wrote", sheet_path, sheet.size)

    drawable = os.path.join(root, "app", "src", "main", "res", "drawable-nodpi")
    os.makedirs(drawable, exist_ok=True)
    for name in names:
        tile = Image.new("RGB", (480, 480), (10, 10, 12))
        portrait = color_led(render(name), name, 14).convert("RGB")
        tile.paste(portrait, ((480 - portrait.width) // 2, (480 - portrait.height) // 2))
        path = os.path.join(drawable, f"toy_{name}.png")
        tile.save(path, optimize=True)
        print("wrote", path)

    foreground = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    glyph = color_led(render("hex"), "hex", 10).convert("RGBA")
    foreground.paste(glyph, ((432 - glyph.width) // 2, (432 - glyph.height) // 2), glyph)
    foreground.save(os.path.join(drawable, "ic_launcher_foreground.png"))

    flat = Image.new("RGB", (192, 192), (17, 17, 17))
    small = color_led(render("hex"), "hex", 5).convert("RGB")
    flat.paste(small, ((192 - small.width) // 2, (192 - small.height) // 2))
    mipmap = os.path.join(root, "app", "src", "main", "res", "mipmap-xxxhdpi")
    os.makedirs(mipmap, exist_ok=True)
    flat.save(os.path.join(mipmap, "ic_launcher.png"))
    flat.save(os.path.join(mipmap, "ic_launcher_round.png"))
    print("wrote launcher")


if __name__ == "__main__":
    main()
