"""Turns the pictures in art/ into the game's resources.

python tools/art.py [--preview sheet.png]
Each picture was drawn on one plain colour: that colour is taken away (see-through), the picture is cut to the thing itself and made small.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art"; RES = ROOT / "app/src/main/res/drawable-nodpi"
RES.mkdir(parents=True, exist_ok=True)

def clear(name, solid=.04, at=False):
    """The thing of a picture without the plain colour around it: see-through where the colour is the ground's, with the ground's tint taken out of the soft edge."""
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32)
    edge = np.concatenate([rgb[:12].reshape(-1, 3), rgb[-12:].reshape(-1, 3), rgb[:, :12].reshape(-1, 3), rgb[:, -12:].reshape(-1, 3)]); ground = np.median(edge, axis=0)
    far = np.sqrt(((rgb - ground) ** 2).sum(axis=2)); a = np.clip((far - 18) / 30, 0, 1); a = a * a * (3 - 2 * a)
    thing = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .05), 0, 255)
    ys, xs = np.where(a > solid); x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    return Image.fromarray(np.dstack([thing, a * 255]).astype(np.uint8), "RGBA").crop((int(x0), int(y0), int(x1), int(y1))), (int(x0), int(y0)) if at else ground
def cut(name, longest=0, scale=0):
    """The thing of a picture, made so long on its longer side (or so many times as large as it was drawn)."""
    im, ground = clear(name); scale = scale or longest / max(im.size); im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
    out = RES / f"{name.replace('-', '_')}.webp"; im.save(out, "WEBP", quality=90, method=6)
    print(f"{name}: ground #{int(ground[0]):02X}{int(ground[1]):02X}{int(ground[2]):02X}, {im.size}, {out.stat().st_size // 1024} KB"); return im

# (The two pictures of the run are of one squirrel: the gathered one is made so large that its head is as high as the other's. See RUN2.)
RUN2 = 1.0
made = [cut("run", 420), cut("run2", scale=420 / max(clear("run")[0].size) * RUN2), cut("jump", 400), cut("log", 380), cut("stump", 380), cut("acorn", 150)]

# The signpost of the title: cut across the bare post between its boards, so that it can be put together with as many boards as the menu needs. Every piece is as wide as the whole.
sign, (left, up) = clear("sign", at=True)
# (The nails of the boards of the menu lie where their words go: each is covered with the wood beside it, which runs along the board, its edge made soft.)
for y in (641, 747, 858, 957, 1069, 1171):
    r = 24; x = 513 - left; soft = Image.new("L", (2 * r, 2 * r)); ImageDraw.Draw(soft).ellipse((3, 3, 2 * r - 4, 2 * r - 4), fill=255); soft = soft.filter(ImageFilter.GaussianBlur(2.5))
    sign.paste(sign.crop((x - 86 - r, y - up - r, x - 86 + r, y - up + r)), (x - r, y - up - r), soft)
k = 640 / sign.width; TOP = 63; CUTS = [63, 589, 810, 1021, 1240, 1503]
for name, y0, y1 in zip(["sign_name", "sign_a", "sign_b", "sign_c", "sign_foot"], CUTS, CUTS[1:]):
    im = sign.crop((0, y0 - TOP, sign.width, y1 - TOP)); im = im.resize((640, round(im.height * k)), Image.LANCZOS); out = RES / f"{name}.webp"; im.save(out, "WEBP", quality=88, method=6)
    print(f"{name}: {im.size}, {out.stat().st_size // 1024} KB")
if "--preview" in sys.argv:
    # Laid on a light and on a dark ground, to see the cut edges.
    sheet = Image.new("RGB", (1800, 880), "#DDF1E4"); sheet.paste(Image.new("RGB", (1800, 440), "#24402E"), (0, 440))
    for top in (15, 455):
        x = 15
        for im in made: sheet.paste(im, (x, top), im); x += im.width + 12
    sheet.save(sys.argv[sys.argv.index("--preview") + 1])
