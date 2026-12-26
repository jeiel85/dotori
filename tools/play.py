"""Runs the squirrel by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder> [play | shell]
Two parts that do not need each other (CI runs them side by side): "play" is the trail itself; "shell" is what is around it (see tools/shell.py): the title and its pages, the pause, the ads, the release build. Without a part named, both.
The trail is a picture. What happens on it is read from what the debug build writes to the log (tag "dotori": "start", "jump 1" or "jump 2", "land", "nut 3" (acorns so far),
"bump 2" (hearts left), "over 230 180 5" (score, metres, acorns), "held", "resumed", "go" (counted after a pause), "again" (a new run, which sets off by itself), "leave").
This part opens the trail at once, on a way that is known, without ads (--ei seed N --ez ads false): there the squirrel waits for a first touch.
A script cannot time jumps over things (a touch sent through adb comes some tenths of a second late, and not always as late), so it does not try to run well:
it lets the squirrel run into things and looks at what is counted, jumps where nothing depends on when, and holds the run and goes on.
"""
import queue, re, subprocess, sys, threading, time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent)); import shell

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else ""
PKG = "com.jeiel85.dotori.debug"
OUT.mkdir(parents=True, exist_ok=True)
HAPPENED = ("start", "jump", "land", "nut", "bump", "over", "held", "resumed", "go", "again")
HINT, FIRST, RULES = "화면을 누르면 달리기 시작해요", "화면을 누르면 뛰어요", "다람쥐가 숲길을 달려요"
LIVES = 3

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""

class Log:
    """What the debug build says as it happens, each word with the moment it arrived here."""
    def __init__(self):
        subprocess.run(["adb", "logcat", "-c"], check=False, timeout=60)
        self.p = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", "dotori:D"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        self.q = queue.Queue(); self.all = []
        threading.Thread(target=self.read, daemon=True).start()
    def read(self):
        for line in self.p.stdout: self.q.put((time.time(), line.decode("utf-8", "replace").split()))
    def take(self, wait=0.0):
        """Takes in what was said since the last call; waits up to `wait` seconds for the first of it."""
        got = []
        try:
            got.append(self.q.get(timeout=wait) if wait > 0 else self.q.get_nowait())
            while True: got.append(self.q.get_nowait())
        except queue.Empty: pass
        for t, w in got:
            if w and w[0] in HAPPENED: self.all.append((t, w))
    def since(self, since): self.take(); return [w for t, w in self.all if t >= since]
    def said(self, word, since=0.0): return [w for w in self.since(since) if w[0] == word]
    def wait(self, word, seconds, since):
        """The first time `word` is said after the moment `since`, waited for up to some seconds from now; None if it is not said."""
        end = time.time() + seconds
        while True:
            x = self.said(word, since)
            if x or time.time() >= end: return x[0] if x else None
            self.take(.3)

def screen(tries=4):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the trail: it is told to wait. A screen that could not be read is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if m and tries: x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1); return screen(tries - 1)
    if "<node" not in xml and tries: time.sleep(.3); return screen(tries - 1)
    return xml
def tap(p, rest=.15): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(rest)
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.4); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", says(xml)[:30], "| saved:", saved(), "| the log's last words:", [" ".join(w) for t, w in log.all[-25:]], flush=True)
        raise SystemExit(what)
def nodes(xml):
    out = []
    for n in re.findall(r"<node [^>]*>", xml):
        words = re.search(r'content-desc="([^"]+)"', n) or re.search(r'text="([^"]+)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if words and b: out.append((words[1], tuple(int(v) for v in b.groups())))
    return out
def says(xml=None): return [w for w, b in nodes(xml or screen())]
def middle(b): return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
def find(words, xml=None, starts=False):
    b = next((b for w, b in nodes(xml or screen()) if (w.startswith(words) if starts else w == words)), None)
    return middle(b) if b else None
def named(words, xml=None, starts=False): return find(words, xml, starts) is not None
def trail(xml=None):
    """The trail as the screen tells it: the hearts, the acorns, the metres (as they were when something was last counted), what is up, and whether it waits for the first touch. None while it cannot be read."""
    xml = xml or screen(); g = {"xml": xml, "lives": None, "nuts": None, "metres": None, "panel": None, "waits": False}
    for w in says(xml):
        if x := re.fullmatch(r"남은 하트 (\d)개", w): g["lives"] = int(x[1])
        elif x := re.fullmatch(r"도토리 (\d+)개", w): g["nuts"] = int(x[1])
        elif x := re.fullmatch(r"숲길\. 달린 거리 (\d+)미터", w): g["metres"] = int(x[1])
        elif w == "계속하기": g["panel"] = "held"
        elif w == "다시 달리기": g["panel"] = "over"
        elif w.startswith(RULES): g["panel"] = "rules"
        elif w.startswith(HINT): g["waits"] = True
    return g if g["lives"] is not None and g["nuts"] is not None and g["metres"] is not None else None
def saved():
    """What is written down (the debug build only), or None."""
    b = re.search(r'name="best">([^<]*)<', save()); return b[1] if b else None
def start(fresh=False, seed=3):
    """Opens the game on a way, `fresh` with nothing written down at all (the debug build only). Gives the trail as it came up."""
    sh("input keyevent 3"); time.sleep(.6); sh(f"am force-stop {PKG}")
    if fresh: subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.dotori.ui.MainActivity --ei seed {seed} --ez ads false"); began = time.time(); g = trail()
    while not g:
        if time.time() - began > 40: check(False, "the trail came up")
        time.sleep(1); g = trail()
    return g
def goes_on(what):
    """계속하기 is touched: three numbers are counted, and only then does it run on."""
    t = time.time(); tap(find("계속하기")); check(log.wait("resumed", 4, t) == ["resumed"], f"{what}: 계속하기"); check(log.wait("go", 6, t) == ["go"], f"{what}: counted, it runs on")
def ground(): return (WIDE // 2, int(HIGH * .88))
def run_out(t0, what):
    """Left to itself the squirrel runs into three things. Gives what the end said: score, metres, acorns."""
    over = log.wait("over", 60, t0); check(over is not None, f"{what}: left to itself, the run ends"); said = log.since(t0)
    bumps = [w[1] for w in said if w[0] == "bump"]; nuts = [int(w[1]) for w in said if w[0] == "nut"]; s, m, n = (int(v) for v in over[1:])
    check(bumps == ["2", "1", "0"], f"{what}: three bumps, a heart less each time: {bumps}")
    check(nuts == list(range(1, len(nuts) + 1)) and n == len(nuts) and s == m + 10 * n and m > 20, f"{what}: the acorns are counted one by one, and the score is the metres and ten for each: {over} {nuts}")
    check(not [w for w in said if w[0] in ("jump", "land")], f"{what}: and it never jumped")
    return s, m, n

if PART in ("", "play"):
    adb("install", "-r", DEBUG); log = Log(); WIDE, HIGH = (int(v) for v in re.search(r"(\d+)x(\d+)", sh("wm size")).groups())
    g = start(fresh=True); shot("1-start"); log.take()
    check(g["lives"] == LIVES and g["nuts"] == 0 and g["metres"] == 0 and g["panel"] is None and g["waits"] and any(FIRST in w for w in says(g["xml"])), "the squirrel waits, and the first time it is said how to jump")
    check(saved() is None, "nothing is written down yet"); PAUSE = find("잠깐 멈춤", g["xml"]); check(PAUSE is not None, "the button that stops the run is there")

    # The first touch sets it off, and is no jump. Left to itself it runs into three things.
    t0 = time.time(); tap(ground()); check(log.wait("start", 4, t0) == ["start"], "the first touch sets it off")
    S, M, N = run_out(t0, "the first run"); check(lambda: (trail() or {}).get("panel") == "over", "the end is said"); g = trail(); shot("3-over")
    check(g["lives"] == 0 and g["nuts"] == N and g["metres"] == M and named(f"{S}점", g["xml"]) and named(f"달린 거리 {M}m · 도토리 {N}개", g["xml"]) and named(f"최고 {S}점", g["xml"]) and not named("새 기록", g["xml"]), "the panel says how it went; a first run beats nothing")
    check(lambda: saved() == f"1;{S};{M};{N};1", f"written down: {saved()}")
    t = time.time(); tap((WIDE // 2, int(HIGH * .93))); time.sleep(.6); check(not log.since(t), "a touch beside the end panel does nothing")
    t = time.time(); tap(find("다시 달리기", g["xml"])); check(log.wait("again", 4, t) == ["again"], "again")
    check(lambda: (lambda s: s is not None and s["panel"] is None and not s["waits"])(trail()), "a new run is under way at once"); check(not any(FIRST in w for w in says()), "and how to jump is not said a second time")
    over = log.wait("over", 60, t); check(over is not None, "it runs to its end too")

    # Jumps. A touch while running is a jump, and it comes down again.
    g = start(); t0 = time.time(); tap(ground()); check(log.wait("start", 4, t0) == ["start"], "set off to jump")
    t = time.time(); tap(ground(), 0); j = log.wait("jump", 4, t); check(j == ["jump", "1"], f"a touch is a jump: {j}"); check(log.wait("land", 4, t) is not None, "and it comes down")
    # Two touches a third of a second apart are a jump and one more in the air. (Tried a few times, each in a run begun anew so that it is not over meanwhile:
    # the touches do not always come as far apart as they were sent, and a second one that comes after the landing is another first jump.)
    twice = False; heard = []
    for go in range(4):
        g = start(); t0 = time.time(); tap(ground()); check(log.wait("start", 4, t0) == ["start"], "set off for two jumps")
        for n in range(2):
            x, y = ground(); sh(f"input tap {x} {y} & sleep 0.35; input tap {x} {y}; wait"); time.sleep(1.5)
            heard = [w[1] for w in log.said("jump", t0)]; twice = any(a == "1" and b == "2" for a, b in zip(heard, heard[1:]))
            if twice: break
        if twice: break
    check(twice, f"two touches are a jump and one more in the air: the jumps of the last try were {heard}")

    # Held and gone on with.
    g = start(); t0 = time.time(); tap(ground()); check(log.wait("start", 4, t0) == ["start"], "a run to hold")
    tap(PAUSE, 0); check(log.wait("held", 4, t0) == ["held"], "held by its button"); check(lambda: (trail() or {}).get("panel") == "held", "and says so"); shot("4-held")
    tap(find("놀이 방법")); check(lambda: (trail() or {}).get("panel") == "rules", "the rules over a held run"); sh("input keyevent 4"); check(lambda: (trail() or {}).get("panel") == "held", "and back to the held run"); log.take(.5)
    t = time.time(); tap(ground()); time.sleep(4); check(not log.since(t), "held, nothing happens, and a touch beside the panel is no jump")
    t = time.time(); goes_on("held by its button"); check(log.wait("bump", 12, t) is not None, "and it runs on (into something)")
    # Back holds it (if it is not over already).
    t = time.time(); sh("input keyevent 4"); h = log.wait("held", 4, t)
    if h is None and log.said("over", t0): print("(the run was over before back could hold it)", flush=True)
    else: check(h == ["held"], "back holds the run"); check(lambda: (trail() or {}).get("panel") == "held", "and says so")
    # Leaving the app holds it, and it is still held on coming back; gone on with, it runs to its end.
    g = start(); t0 = time.time(); tap(ground()); check(log.wait("start", 4, t0) == ["start"], "a run to leave"); sh("input keyevent 3"); check(log.wait("held", 6, t0) == ["held"], "leaving the app holds the run")
    sh(f"am start -W -n {PKG}/com.jeiel85.dotori.ui.MainActivity --ez ads false"); check(lambda: (trail() or {}).get("panel") == "held", "and it is still held on coming back", 20)
    goes_on("left and come back to")
    over = log.wait("over", 60, t0); check(over is not None, "it runs to its end"); check(lambda: (trail() or {}).get("panel") == "over", "the end is said"); g = trail()
    # Every run that ended since nothing was written down said so in the log: what is written down is the best of them, and only a run that beat them all is called a new best.
    ends = [[int(v) for v in w[1:]] for w in log.said("over")]; want = f"1;{max(e[0] for e in ends)};{max(e[1] for e in ends)};{max(e[2] for e in ends)};{len(ends)}"
    check(all(e[0] == e[1] + 10 * e[2] for e in ends) and len(ends) >= 2, f"the scores add up: {ends}"); check(lambda: saved() == want, f"the best of the runs that ended is written down: {saved()} for {want}")
    check(named("새 기록", g["xml"]) == (ends[-1][0] > max(e[0] for e in ends[:-1])) and named(f"최고 {max(e[0] for e in ends)}점", g["xml"]), "a new best is said only of a run that beat the others")

    # Other shapes of screen: opened anew in each, it waits, sets off at a touch and runs into something.
    def whole(what, wide, high):
        global WIDE, HIGH
        WIDE, HIGH = wide, high; g = start(); shot(what.replace(" ", "-")); check(g["panel"] is None and g["waits"] and g["lives"] == LIVES, f"{what}: the squirrel waits")
        t = time.time(); tap(ground()); check(log.wait("start", 4, t) == ["start"], f"{what}: set off"); b = log.wait("bump", 12, t); check(b == ["bump", "2"], f"{what}: and runs into the first thing: {b}")
    W0, H0 = WIDE, HIGH
    sh("wm size 720x1280; wm density 320"); time.sleep(2); whole("a small phone", 720, 1280)
    sh("wm size reset; wm density reset; settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(3); whole("on its side", H0, W0)
    sh("settings put system user_rotation 0"); time.sleep(3); sh("settings put system font_scale 1.3"); time.sleep(2); whole("large letters", W0, H0)
    sh("settings put system font_scale 1.0"); time.sleep(1); WIDE, HIGH = W0, H0
    # (Only this app's crashes: another app of the emulator may well have crashed meanwhile.)
    crashes = adb("logcat", "-b", "crash", "-d"); bad = [l for l in crashes.splitlines() if "com.jeiel85.dotori" in l]
    check(not bad, f"nothing crashed: {bad[:3]}")

if PART in ("", "shell"):
    def hearts():
        """The hearts left, as the screen says to a screen reader; None while there is no trail to be read."""
        return next((int(m[1]) for w, b in shell.nodes(shell.screen()) if (m := re.fullmatch(r"남은 하트 (\d)개", w))), None)
    # (It runs by itself as soon as it is started, and into things: there is nothing to be done for either.)
    def begin(): time.sleep(.6)
    def finish(): shell.check(lambda: shell.named("다시 달리기"), "left to itself, the run ends", 60)
    def released(): shell.check(lambda: (hearts() or 0) < LIVES, "in the release build it runs into something", 20)
    shell.run(shell.Game(tag="dotori", name="도토리 달리기", out=OUT, debug=DEBUG, release=RELEASE, how=["화면을 누르면 뛰어요", "부딪히면 하트가 줄어요", "도토리 하나에 10점"], rules=RULES, begin=begin, finish=finish,
                         close="닫기", again="다시 달리기", playing=lambda xml: shell.named("남은 하트", xml, starts=True), released=released))
print("all good", flush=True)
