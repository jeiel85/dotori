"""Turns the drawn pictures in art/new/ into the game's pictures in assets/gfx/.

python tools/art.py [--sheet preview.jpg] [--stand-in]
Things are drawn on flat magenta: that is taken away, with its tint in the soft edges. A sheet holds six things in 3 columns and 2 rows; each is cut to itself.
--stand-in: plain shapes take the place of drawings that do not exist yet, to try the game out (never for a release: bundleRelease stops at the mark it leaves, assets/gfx/stand-in.txt).
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, label
ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art/new"; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); made = []; missing = []

def clear(name):
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32); ground = np.median(rgb[:6].reshape(-1, 3), axis=0)
    # How magenta a place is: red and blue both well over green.
    pink = np.clip((np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]) / max(1.0, min(ground[0], ground[2]) - ground[1]), 0, 1); a = 1 - np.clip((pink - .3) / .5, 0, 1)
    out = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .08), 0, 255)
    edge = binary_dilation(a < .98, iterations=2); spill = np.maximum(0, np.minimum(out[..., 0], out[..., 2]) - out[..., 1]) * edge; out[..., 0] -= spill * .8; out[..., 2] -= spill
    a[a < .05] = 0; return np.dstack([out, a * 255]).astype(np.uint8)
def save(im, name): im.save(OUT / f"{name}.png", optimize=True); made.append((name, im.size, (OUT / f"{name}.png").stat().st_size // 1024))
def cells(sheet):
    px = clear(sheet); h, w = px.shape[:2]; solid = px[..., 3] > 40; marks, n = label(solid); sizes = np.bincount(marks.ravel()); ys, xs = np.indices(solid.shape); cut = []
    middle = {k: (xs[marks == k].mean(), ys[marks == k].mean()) for k in range(1, n + 1) if sizes[k] > 60}
    for k in range(6):
        mine = [m for m, (x, y) in middle.items() if int(x * 3 / w) == k % 3 and int(y * 2 / h) == k // 3]; keep = np.isin(marks, mine); q = px.copy(); q[~keep] = 0; yy, xx = np.where(keep)
        cut.append(Image.fromarray(q, "RGBA").crop((int(xx.min()) - 1, int(yy.min()) - 1, int(xx.max()) + 2, int(yy.max()) + 2)))
    return cut
def six(sheet, names, longest, same=False):
    """The six things of a sheet: all made smaller by one measure (`same`: poses of one figure), or each to its longest side."""
    cut = cells(sheet); one = longest / max(c.height if same else max(c.size) for c in cut)
    for c, name in zip(cut, names): f = one if same else longest / max(c.size); save(c.resize((max(1, round(c.width * f)), max(1, round(c.height * f))), Image.LANCZOS), name)

INK = [(196, 71, 43), (226, 166, 43), (47, 127, 134), (36, 80, 74), (106, 63, 42), (245, 233, 207)]
def plain(name, w, h, k, word=""):
    """A stand-in: a rounded shape with a word on it."""
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0)); d = ImageDraw.Draw(im); d.rounded_rectangle((4, h * .12, w - 5, h - 1), min(w, h) * .22, fill=INK[k % 6]); d.polygon([(w * .2, h * .16), (w * .5, 2), (w * .8, h * .16)], fill=INK[(k + 2) % 6])
    f = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), max(14, w // 4)); d.text((w / 2, h * .6), word, (255, 250, 236) if k % 6 != 5 else (30, 42, 51), f, anchor="mm"); save(im, name)
def have(n): e = (ART / f"{n}.png").exists(); (None if e else missing.append(n)); return e

for n in range(7):
    if have(f"land{n}"): save(Image.open(ART / f"land{n}.png").convert("RGB").resize((1536, 1024), Image.LANCZOS), f"land{n}")
if have("key-a"): save(Image.open(ART / "key-a.png").convert("RGB"), "title")
if have("acorn"): c = Image.fromarray(clear("acorn"), "RGBA"); c = c.crop(c.getbbox()); save(c.resize((384, round(384 * c.height / c.width)), Image.LANCZOS), "acorn")
SHEETS = [("squirrel", [f"squirrel{k}" for k in range(6)], 512, True), ("riders1", [f"rider{k}" for k in range(6)], 320, False), ("riders2", ["rider6", "rider7", "rider8", "balloon", "leaf", "wind"], 420, False), ("gear", [f"gear{k}" for k in range(5)] + ["snowflake"], 260, False)] + [(f"things{n}", [f"t{n}{k}" for k in range(6)], 300, False) for n in range(7)]
for sheet, names, size, same in SHEETS:
    if have(sheet): six(sheet, names, size, same)
mark = OUT / "stand-in.txt"; mark.unlink(missing_ok=True)
if missing: print("not drawn yet:", ", ".join(missing))
if missing and "--stand-in" in sys.argv:
    if "key-a" in missing: Image.new("RGB", (1024, 1536), (233, 201, 138)).save(OUT / "title.png")
    for n in range(7):
        if f"land{n}" in missing:
            im = Image.new("RGB", (1536, 1024), [(233, 201, 138), (190, 217, 204), (239, 190, 140), (240, 184, 136), (120, 130, 150), (160, 200, 214), (30, 34, 58)][n]); d = ImageDraw.Draw(im)
            for k in range(9): d.ellipse((k * 190 - 120, 560 + k % 3 * 60, k * 190 + 260, 1500), fill=tuple(int(c * (.78 + .05 * (k % 3))) for c in im.getpixel((5, 5))))
            im.save(OUT / f"land{n}.png")
    if "acorn" in missing:
        im = Image.new("RGBA", (384, 384), (0, 0, 0, 0)); d = ImageDraw.Draw(im); d.ellipse((4, 4, 379, 379), fill=(183, 110, 45)); d.pieslice((4, 4, 379, 379), 180, 360, fill=(106, 63, 42)); d.rectangle((180, 0, 204, 30), fill=(74, 43, 31)); d.ellipse((90, 220, 140, 300), fill=(226, 166, 43)); im.save(OUT / "acorn.png")
    for sheet, names, size, same in SHEETS:
        if sheet in missing:
            for k, n in enumerate(names): plain(n, int(size * (.62 if sheet == "squirrel" else .9)), size, k + len(sheet), n.replace("squirrel", "").replace("rider", ""))
    mark.write_text("Some pictures are stand-ins: " + ", ".join(missing) + "\n")
print("\n".join(f"{n} {s} {k} KB" for n, s, k in made if "--stand-in" not in sys.argv or len(made) < 40))
if "--sheet" in sys.argv:
    W = 1600; board = Image.new("RGB", (W, 2400), (120, 120, 110)); x = y = row = 0
    for n, _, _ in made:
        im = Image.open(OUT / f"{n}.png").convert("RGBA"); im.thumbnail((190, 190))
        if x + im.width > W: x = 0; y += row; row = 0
        board.paste(im, (x, y), im); x += im.width + 8; row = max(row, im.height + 8)
    board.crop((0, 0, W, y + row)).save(sys.argv[sys.argv.index("--sheet") + 1], quality=88)
