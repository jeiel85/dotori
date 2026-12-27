"""Makes the cut paper that buttons and panels are made of (assets/gfx/bar.png, slab.png), the strokes of a dry brush that lie over the ground (brush.png), and the name of the game (logo.png)."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy.ndimage import distance_transform_edt, gaussian_filter
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); rng = np.random.default_rng(3)
def grain(h, w, s): a = gaussian_filter(rng.standard_normal((h, w)), s, mode="wrap"); return (a - a.mean()) / a.std()
def tone(px, a, name): Image.fromarray((np.dstack([px, px, px, a]) * 255).clip(0, 255).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True)

# Gouache drawn along with a wide brush: long streaks, dry places, specks. It meets itself on every side.
n = 512; streak = grain(n, n, (1.1, 46)) * .5 + grain(n, n, (2.6, 90)) * .5; dry = np.clip(grain(n, n, (1.6, 26)) - 1.3, 0, 1); px = .93 + streak * .035 + grain(n, n, .8) * .010 + dry * .07; tone(np.clip(px, 0, 1), np.ones((n, n)), "brush")

def paper(name, w, h, lean, cut):
    """A piece of paper cut with scissors: four nearly straight sides, none quite level."""
    S = 3; m = Image.new("L", (w * S, h * S), 0); c = cut * S; W, H = w * S, h * S; e = 3 * S
    ImageDraw.Draw(m).polygon([(e + c * .2, e + lean[0] * S), (W * .52, e), (W - e, e + lean[1] * S), (W - e - c * .35, H * .5), (W - e - lean[2] * S * .4, H - e - lean[2] * S), (W * .45, H - e), (e + lean[3] * S * .5, H - e - lean[3] * S), (e, H * .5)], fill=255)
    a = np.asarray(m.resize((w, h), Image.LANCZOS)).astype(float) / 255; d = distance_transform_edt(a > .5); t = .97 + grain(h, w, (.9, 18)) * .014 + grain(h, w, .7) * .008 - np.clip(1 - d / 2.5, 0, 1) * .10; tone(np.clip(t, 0, 1), a, name)
paper("bar", 640, 150, (9, 2, 8, 3), 14); paper("slab", 640, 800, (16, 4, 12, 7), 12)

# The name: letters cut out of paper, each its own colour and a little askew, on a dark shape thrown to one side.
W, H, S = 1300, 640, 2; font = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), 262 * S); im = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0)); dark = Image.new("L", im.size, 0); parts = []
def glyph(ch, x, y, turn, k, col):
    b = font.getbbox(ch); t = Image.new("L", (b[2] - b[0] + 60, b[3] - b[1] + 60), 0); ImageDraw.Draw(t).text((30 - b[0], 30 - b[1]), ch, 255, font); t = t.resize((int(t.width * k), int(t.height * k)), Image.LANCZOS).rotate(turn, Image.BICUBIC, expand=True); parts.append((t, int(x * S - t.width / 2), int(y * S - t.height / 2), col))
CREAM, MUST, RUST, TEAL = (255, 250, 236), (226, 166, 43), (214, 84, 50), (92, 172, 172)
for ch, x, y, turn, col in (("도", 215, 190, 5, CREAM), ("토", 475, 170, -3, MUST), ("리", 720, 186, 4, CREAM)): glyph(ch, x, y, turn, 1.0, col)
for ch, x, y, turn, col in (("달", 530, 452, -4, CREAM), ("리", 780, 440, 3, RUST), ("기", 1010, 456, -5, CREAM)): glyph(ch, x, y, turn, 1.0, col)
for t, x, y, _ in parts: dark.paste(255, (x, y), t)
d = np.asarray(dark) > 100; far = d.copy()
for k in range(1, 15 * S): far |= np.roll(np.roll(d, k, 0), k // 2, 1)
rim = distance_transform_edt(~far) < 9 * S; back = Image.fromarray((rim * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1)); im.paste((30, 42, 51), (0, 0), back)
for t, x, y, col in parts:
    a = np.asarray(t).astype(float) / 255; g = (.965 + grain(*a.shape, (1.2, 30)) * .03 + grain(*a.shape, 1.2) * .012)[..., None]; im.paste(Image.fromarray((np.array(col) * np.clip(g, 0, 1.0)).clip(0, 255).astype(np.uint8), "RGB"), (x, y), t)
im = im.resize((W, H), Image.LANCZOS); im = im.crop(im.getbbox()); im.save(OUT / "logo.png", optimize=True); print({p.name: (Image.open(p).size, p.stat().st_size // 1024) for p in OUT.glob("*.png") if p.stem in ("bar", "slab", "brush", "logo")})
