#!/bin/bash
# Makes the pictures of the store page in store/: tools/store.sh   (after ./gradlew :desktop:path)
# The screens are taken from the game itself, played by its own hand at 1080x1920, each under a line of words; the wide picture and the icon are the drawn ones.
cd "$(dirname "$0")/../assets" || exit 1
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"; cp="$(cat ../desktop/build/classpath.txt)"; raw=../build/store; rm -rf ../build/store; mkdir -p $raw/pages; export SIZE=1080x1920
mkdir -p $raw/play; "$java" -Xmx900m -cp "$cp" com.jeiel85.dotori.DesktopKt film $raw/play 5 2 14 0.25 || exit 1
mkdir -p $raw/late; "$java" -Xmx900m -cp "$cp" com.jeiel85.dotori.DesktopKt film $raw/late 9 2 14 0.25 3 || exit 1
mkdir -p $raw/space; "$java" -Xmx900m -cp "$cp" com.jeiel85.dotori.DesktopKt film $raw/space 7 99 101 0.5 || exit 1
"$java" -Xmx900m -cp "$cp" com.jeiel85.dotori.DesktopKt pages $raw/pages || exit 1
python - <<'PY'
from pathlib import Path
import glob
from PIL import Image, ImageDraw, ImageFilter, ImageFont
raw = Path("../build/store"); to = Path("../store"); font = "fonts/title.ttf"; wide = Image.open("../art/new/wide.png").convert("RGB")
behind = wide.crop((200, 150, 560, 520)); behind = behind.resize((1080, round(behind.height * 1080 / behind.width)), Image.LANCZOS).filter(ImageFilter.GaussianBlur(2)); behind = behind.resize((1080, 1920), Image.LANCZOS)
def page(shot, s):
    """The words on calm drawn ground, and below them the screen as a print, its lower edge running off the page."""
    im = behind.copy(); f = ImageFont.truetype(font, 92); box = f.getbbox(s); assert f.getlength(s) < 980, s; ImageDraw.Draw(im).text(((1080 - f.getlength(s)) / 2, 150 - (box[1] + box[3]) / 2), s, (60, 44, 30), f)
    w, h = 940, 1671; m = Image.new("L", (w, h), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, w - 1, h - 1), 46, fill=255)
    shade = Image.new("L", im.size, 0); shade.paste(m.point(lambda v: v * 90 // 255), (82, 302)); im.paste((20, 16, 14), (0, 0), shade.filter(ImageFilter.GaussianBlur(14))); im.paste(shot.resize((w, h), Image.LANCZOS), (70, 285), m); return im
shots = [("play", 18, "굴러라, 도토리"), ("late", 18, "부술수록 커져요"), ("space", 2, "숲에서 우주까지"), ("pages", "riders", "함께 타는 친구 아홉"), ("pages", "shed", "겨울 채비")]
(to / "screenshots/ko").mkdir(parents=True, exist_ok=True)
for n, (film, k, s) in enumerate(shots, 1):
    p = glob.glob(str(raw / f"pages/*-{k}.png"))[0] if film == "pages" else str(raw / f"{film}/{k:03d}.png"); im = Image.open(p).convert("RGB"); assert im.size == (1080, 1920); page(im, s).save(to / f"screenshots/ko/{n}.png", optimize=True)
h = round(wide.height * 1024 / wide.width); wide = wide.resize((1024, h), Image.LANCZOS).crop((0, 70, 1024, 70 + 500)); logo = Image.open("gfx/logo.png").convert("RGBA"); logo.thumbnail((360, 240)); wide.paste(logo, (40, 84), logo); wide.save(to / "feature-ko.png", optimize=True)
icon = Image.open("../art/new/icon.png").convert("RGB"); icon.resize((512, 512), Image.LANCZOS).save(to / "icon-512.png", optimize=True)
# The launcher shows the middle two thirds of its icon: the picture is made a little smaller on a ground of its own colour.
ground = icon.getpixel((20, 420)); im = Image.new("RGB", (432, 432), ground); k = round(432 * 0.8); im.paste(icon.resize((k, k), Image.LANCZOS), ((432 - k) // 2,) * 2); res = Path("../app/src/main/res"); im.save(res / "drawable-nodpi/ic_art.webp", quality=92); (res / "values/colors.xml").write_text('<resources><color name="icon_bg">#%02X%02X%02X</color></resources>\n' % ground, encoding="utf-8", newline="\n")
s = Image.new("RGB", (5 * 364 + 4, 644 + 250), (30, 30, 30))
for n in range(1, 6): s.paste(Image.open(to / f"screenshots/ko/{n}.png").resize((360, 640), Image.LANCZOS), (4 + (n - 1) * 364, 0))
s.paste(wide.resize((512, 250)), (4, 644)); s.paste(Image.open(to / "icon-512.png").resize((240, 240)), (560, 648)); s.save(raw / "sheet.jpg", quality=88)
PY
