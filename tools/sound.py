"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: wood, wind, breaking things and a small jazz band are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def glass(f, s, k=9): x = t(s); return sum(a * np.sin(2 * np.pi * f * m * x + p) * np.exp(-k * q * x) for m, a, q, p in ((1, 1, 1, 0), (2.76, .5, 1.7, 1), (5.4, .28, 2.6, 2), (8.93, .12, 3.6, 3))) * np.minimum(1, x / .0008)
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

def plop(f, s=.12, up=1.9):
    """A drop, a cork, a ripe fruit: a tone that jumps up."""
    x = t(s); return np.sin(2 * np.pi * np.cumsum(f * (1 + (up - 1) * np.minimum(1, x / (s * .55)) ** 1.6)) / R) * decay(s, 5 / s * .55, .002)
def squish(s, lo=300, hi=2600): x = t(s); return band(noise(s) * (.5 + .5 * np.sin(2 * np.pi * (38 + 60 * x / s) * x) ** 2), lo, hi) * np.sin(np.pi * np.minimum(1, x / s)) ** .7
def wood(f, s=.12): return mix((0, bar(f, s, 26), .9), (0, band(noise(.02), 600, 3200) * decay(.02, 200, .0004), .7))
def reed(f, s, soft=.5):
    """A note of an accordion: two reeds a little apart, swelling and falling."""
    x = t(s); env = np.minimum(1, x / .05) * np.minimum(1, (s - x) / .09).clip(0, 1); out = np.zeros(len(x))
    for d in (-.0024, .0031):
        for k in range(1, 9): out += np.sin(2 * np.pi * f * (1 + d) * k * x + k * d * 900) * (.62 if k % 2 else .4) / k ** (1.15 + soft)
    return out * env * (1 + .06 * np.sin(2 * np.pi * 5.1 * x))
def bell(f, s=.9): x = t(s); return sum(a * np.sin(2 * np.pi * f * m * x) * np.exp(-k * x) for m, a, k in ((1, 1, 4), (2.0, .6, 6), (2.76, .5, 8), (4.07, .3, 12), (5.4, .2, 17))) * np.minimum(1, x / .001)

def vibe(f, s=1.2, hard=.5):
    """A bar of a vibraphone: a clear tone and its fourth harmonic, wavering slowly."""
    x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-2.6 * x) + hard * .5 * np.sin(2 * np.pi * f * 4 * x) * np.exp(-9 * x) + hard * .22 * np.sin(2 * np.pi * f * 9.9 * x) * np.exp(-26 * x)) * (1 + .22 * np.sin(2 * np.pi * 5.4 * x)) * np.minimum(1, x / .002) * np.minimum(1, (s - x) / .03)
def upright(f, s=.5):
    """A double bass, plucked: soft at first, then the string's growl."""
    x = t(s); y = sum(a * np.sin(2 * np.pi * f * k * x + k) * np.exp(-(2.2 + k * 1.6) * x) for k, a in ((1, 1), (2, .55), (3, .32), (4, .16), (5, .1))); return (y * np.minimum(1, x / .006) + low(noise(s), 500) * np.exp(-60 * x) * .5) * np.minimum(1, (s - x) / .04)
def swish(s=.22, up=1.0): x = t(s); return band(noise(s), 2200, 7800) * np.sin(np.pi * np.minimum(1, x / s) ** up) ** 1.5
def tick(): return high(noise(.05), 6500) * decay(.05, 80)
def ride(s=.5): x = t(s); return high(noise(s), 5200) * np.exp(-9 * x) * .5 + sum(np.sin(2 * np.pi * f * x + f) for f in (3170, 4310, 5230, 6890)) * np.exp(-11 * x) * .06
def howl(s, lo, hi, seed):
    """Wind through a gap: noise around a pitch that wanders."""
    r = np.random.default_rng(seed); x = t(s); f = lo + (hi - lo) * (.5 + .5 * np.sin(2 * np.pi * (.55 * x + .1 * np.sin(2 * np.pi * .9 * x)))); p = 2 * np.pi * np.cumsum(f) / R; n = low(r.standard_normal(len(x)), 60); n /= np.abs(n).max(); return (np.sin(p) + .4 * np.sin(2 * p)) * (.5 + .5 * n) + band(r.standard_normal(len(x)), lo, hi * 2.5) * .5

S = {}
def crunch(k):
    """Something breaks: a crack, splinters, and a dull body."""
    f = (330, 260, 420, 210)[k]; return mix((0, bar(f, .1, 38), .8), (0, band(noise(.05), 700, 5200) * decay(.05, 75, .0004), 1.0), (.008, grains(.2, 26 + k * 6, 700, 4200, 5), .9), (0, boom(f * .7, f * .35, .1, 30), .7), (.03 + k * .008, band(noise(.06), 1200, 6400) * decay(.06, 60), .4))
for k in range(4): S[f"crunch{k}"] = lambda k=k: (crunch(k), .8)
S["note"] = lambda: (vibe(hz(81), .5, .7), .6)
S["leaf"] = lambda: (mix((0, vibe(hz(93), .35, .3), .7), (0, swish(.07), .3)), .45)
S["land"] = lambda: (mix((0, boom(150, 66, .16, 22), 1.1), (0, low(noise(.09), 900) * decay(.09, 40), .8), (0, bar(190, .08, 40), .3)), .7)
S["clean"] = lambda: (mix((0, vibe(hz(76), .7), .55), (.05, vibe(hz(81), .7), .55), (.1, vibe(hz(88), .8), .5), (0, swish(.2, .6), .7), (0, boom(170, 80, .12, 26), .7)), .8)
S["hop"] = lambda: (mix((0, np.sin(2 * np.pi * np.cumsum(180 + 420 * (t(.16) / .16) ** .8) / R) * decay(.16, 14, .003), .9), (0, bar(240, .07, 40), .4)), .55)
S["bump"] = lambda: (room(mix((0, boom(200, 50, .35, 10), 1.5), (0, noise(.014), .8), (0, bar(150, .2, 16), .8), (.02, grains(.35, 40, 400, 3000, 5), .7)), .4, .2), .95)
S["fell"] = lambda: (np.sin(2 * np.pi * np.cumsum(900 - 700 * (t(.55) / .55) ** .7) / R) * np.sin(np.pi * t(.55) / .55) ** .7 * (1 + .3 * np.sin(2 * np.pi * 9 * t(.55))), .4)
S["blaze"] = lambda: (room(mix((0, band(noise(.8), 200, 2400) * np.sin(np.pi * np.minimum(1, t(.8) / .8) ** .35) ** 2, 1.4), (0, boom(90, 170, .4, 6), .9), *[(.04 + i * .055, vibe(hz(n), 1.0), .4) for i, n in enumerate((69, 74, 78, 81, 86))]), .6, .25), .95)
S["cool"] = lambda: (band(noise(.5), 1500, 7000) * decay(.5, 9, .01), .4)
S["grown"] = lambda: (room(mix((0, np.sin(2 * np.pi * np.cumsum(110 * 2 ** (2.6 * np.minimum(1, t(.7) / .7) ** 1.4)) / R) * np.sin(np.pi * t(.7) / .7) ** .6, .7), (0, swish(.8, .5), .9), (0, boom(130, 34, 1.0, 4), 1.5), *[(.32 + i * .06, vibe(hz(n), 1.8), .42) for i, n in enumerate((57, 64, 69, 73, 76, 81, 85, 88))], (.32, ride(1.2), .5)), 1.0, .3), .98)
S["aboard"] = lambda: (mix(*[(i * .07, vibe(hz(n), .7), .55) for i, n in enumerate((69, 73, 76, 81))], (0, bar(330, .08, 34), .5), (.21, swish(.12), .4)), .75)
S["howl"] = lambda: (howl(1.7, 260, 620, 5) * np.sin(np.pi * t(1.7) / 1.7) ** 1.2, .6)
S["lost"] = lambda: (room(mix((0, howl(2.4, 180, 520, 9) * np.sin(np.pi * np.minimum(1, t(2.4) / 2.4) ** .5) ** 1.3, 1.1), (0, boom(120, 32, 1.1, 4), 1.2), *[(.5 + i * .3, vibe(hz(n), 1.4), .5) for i, n in enumerate((69, 68, 67, 61))]), .9, .3), .95)
S["over"] = lambda: (room(mix(*[(a, vibe(hz(n), 1.8), .5) for a, n in ((0, 69), (.22, 66), (.44, 62), (.66, 57), (.66, 61), (.66, 64))], (.66, upright(hz(33), 1.4), .9), (.66, ride(1.0), .4)), .8, .25), .8)
S["button"] = lambda: (mix((0, bar(560, .06, 46), .9), (0, band(noise(.018), 900, 4200) * decay(.018, 200), .5)), .5)

def trio(calm):
    """Vibraphone, double bass, and a drum kit played with brushes. Autumn (calm): a slow waltz. Rolling: fast swing, a walking bass, and the tune at the top. Both in D; the end runs into the beginning."""
    global rng; rng = np.random.default_rng(5 if calm else 8); bpm = 92 if calm else 196; beat = 60 / bpm; per = 3 if calm else 4; bars = 16 if calm else 32; total = int(R * beat * per * bars); out = np.zeros(total + R * 4)
    def at(b, x, g): i = max(0, int(b * beat * R)); out[i:i + len(x)] += x[:len(out) - i] * g
    def off(b): w = np.floor(b); f = b - w; return w + (.64 if abs(f - .5) < .01 else f)       # eighths swing
    if calm:
        chords = [(38, (66, 69, 73)), (35, (66, 69, 74)), (40, (64, 67, 71)), (33, (64, 67, 73))] * 2 + [(43, (66, 71, 74)), (45, (67, 73, 76)), (42, (64, 69, 73)), (35, (63, 66, 69)), (40, (64, 67, 71)), (33, (64, 67, 73)), (38, (66, 69, 73)), (33, (64, 67, 70))]
        for b, (root, notes) in enumerate(chords):
            at(b * 3, upright(hz(root), 1.5), .8); [at(b * 3 + k, vibe(hz(n), 1.3, .3), .10) for k in (1, 2) for n in notes]; at(b * 3, swish(beat * 1.6), .06); at(b * 3 + 1, swish(beat * .7), .05); at(b * 3 + 2, swish(beat * .7), .05); at(b * 3 + 1, tick(), .05)
        for b, n, d in ((0, 78, 2), (2, 76, 1), (3, 74, 3), (6, 71, 2), (8, 74, 1), (9, 73, 3), (12, 78, 2), (14, 81, 1), (15, 78, 2), (17, 74, 1), (18, 76, 2), (20, 79, 1), (21, 76, 3), (24, 83, 2), (26, 81, 1), (27, 79, 2), (29, 76, 1), (30, 78, 2), (32, 76, 1), (33, 75, 3), (36, 71, 1), (37, 74, 1), (38, 79, 1), (39, 76, 2), (41, 73, 1), (42, 74, 5)): at(b, vibe(hz(n), min(2.4, d * beat + .8)), .34)
    else:
        prog = ["D", "D", "G", "D", "Bm", "E", "A", "A"] * 2 + ["G", "G", "D", "D", "E", "E", "A", "A"] + ["D", "D", "G", "D", "Bm", "E", "A", "D"]
        walk = {"D": (38, 42, 45, 47), "G": (43, 47, 50, 47), "Bm": (35, 38, 42, 45), "E": (40, 44, 47, 50), "A": (45, 43, 40, 37)}; comp = {"D": (66, 69, 73), "G": (66, 71, 74), "Bm": (66, 69, 74), "E": (68, 71, 74), "A": (67, 71, 73)}
        for b, c in enumerate(prog):
            for k in range(4): at(b * 4 + k, upright(hz(walk[c][k if b % 2 == 0 else (0, 2, 1, 3)[k]]), .42), .85); at(b * 4 + k, ride(.35), .10 if k % 2 else .07)
            for k in (1.5, 3.5): at(off(b * 4 + k), ride(.25), .055)
            for k in (1, 3): at(b * 4 + k, mix((0, swish(.16), .9), (0, band(noise(.05), 500, 3600) * decay(.05, 60), .8)), .17); at(b * 4 + k, tick(), .07)
            at(b * 4, boom(110, 52, .16, 20), .28)
            for k in ((1.5, 3) if b % 2 == 0 else (0, 2.5)): [at(off(b * 4 + k), vibe(hz(n), .32, .4), .085) for n in comp[c]]
        A = [(0, 81), (1, 78), (1.5, 81), (2.5, 83), (3.5, 81), (5, 78), (5.5, 76), (6, 74), (8, 79), (9, 76), (9.5, 79), (10.5, 81), (11.5, 79), (13, 78), (14, 74), (16, 74), (16.5, 78), (17, 81), (18, 86), (19, 85), (19.5, 83), (20, 80), (21, 83), (22, 80), (22.5, 76), (24, 79), (25, 76), (25.5, 73), (26, 69), (28, 73), (28.5, 76), (29, 79), (30, 81)]
        B = [(0, 83), (1.5, 79), (2, 83), (3, 86), (4.5, 83), (5.5, 79), (6, 76), (8, 81), (9.5, 78), (10, 81), (11, 85), (12.5, 81), (13.5, 78), (14, 74), (16, 80), (16.5, 83), (17, 80), (18, 76), (19, 80), (20, 83), (21, 86), (22, 88), (24, 85), (24.5, 83), (25, 81), (26, 79), (26.5, 76), (27, 73), (28, 76), (29, 79), (30, 81), (31, 83)]
        end = [(b, n) for b, n in A if b < 24] + [(24, 81), (25, 79), (25.5, 76), (26, 73), (28, 74), (29, 78), (29.5, 81), (30, 86)]
        for start, tune in ((0, A), (32, A), (64, B), (96, end)):
            for j, (b, n) in enumerate(tune): d = (tune[j + 1][0] if j + 1 < len(tune) else 32) - b; at(off(start + b), vibe(hz(n), min(1.6, d * beat + .5), .7), .30); (at(off(start + b), vibe(hz(n - 12), .5, .3), .10) if start in (32, 96) else None)
        for b in (15, 31, 63, 95, 127):                                                                                                                      # a fill before each part begins again
            for k in (0, .33, .66): at(b - 0 + k, mix((0, boom(200 - 60 * k, 110, .1, 26), 1), (0, swish(.08), .5)), .30)
    ir = low(noise(.8) * np.exp(-6 * t(.8)), 3600); ir /= np.sqrt((ir ** 2).sum()); out = out + fftconvolve(out, ir)[:len(out)] * (.17 if calm else .08); loop = out[:total].copy(); tail = out[total:]; m = min(len(tail), len(loop)); loop[:m] += tail[:m]; return loop
S["autumn"] = lambda: (trio(True), .62, True, 3)
S["roll"] = lambda: (trio(False), .62, True, 3)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
