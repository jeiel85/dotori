package com.jeiel85.dotori.view

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Align
import com.jeiel85.dotori.core.Gear
import com.jeiel85.dotori.core.Goal
import com.jeiel85.dotori.core.Goals
import com.jeiel85.dotori.core.LANDS
import com.jeiel85.dotori.core.Rider
import com.jeiel85.dotori.core.Run
import com.jeiel85.dotori.core.Save
import com.jeiel85.dotori.core.THINGS
import com.jeiel85.dotori.core.Watch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Place { LOGO, TITLE, PLAY }
/** What lies over the place. */
enum class Over { NONE, PAUSE, LOST, RESULT, GOALS, SHED, BOOK, SETTINGS, HOW, CREDITS, WIPE }

/** Seconds for each of the three numbers before it rolls on. */
private const val COUNT = .45f

/** The whole game: which screen is up, what its buttons do, and what is remembered. The same on a phone and in the window that its pictures are taken from. */
class Game(private val host: Host) : ApplicationAdapter() {
    lateinit var kit: Kit; private set
    lateinit var ui: Ui; private set
    private lateinit var ears: Ears
    private lateinit var save: Save
    private lateinit var goals: Goals
    private lateinit var tasks: Tasks
    var field: Field? = null; private set
    var place = Place.LOGO; private set
    var over = Over.NONE; private set
    private var since = 0f
    private var opened = 0f
    /** Set where time is given by hand (pictures): the length of a frame, and a size of its own. */
    var tick = 0f
    var wide = 0
    var tall = 0
    /** A seed for the next run (0: any). */
    var seed = 0
    private var revived = false
    /** Things broken for the first time in this run. */
    private val news = ArrayList<Int>()
    private var page = 0
    private var beat = false
    private var doubled = false
    private var shownCoins = 0f
    private var said = ""
    private var asked = 0
    private var still = 0f
    /** For so long a screen that came up by itself takes no touches: a finger still busy with the game would press what it never saw. */
    private var calm = 0f
    /** Seconds until it rolls on, after the game stood still: time to put the thumb where it was. */
    private var ready = 0f
    private var placed = ""
    /** Which moment of the run was last written down. */
    private var put = -1
    private var told = ""
    /** Pictures still to be got ready while the studio's mark is up, so that nothing stutters later. */
    internal val waiting = ArrayDeque(listOf("title", "logo", "bar", "slab", "brush", "acorn", "leaf", "wind", "balloon") + List(6) { "squirrel$it" } + List(Rider.entries.size) { "rider$it" } + List(LANDS * THINGS) { "t${it / THINGS}${it % THINGS}" } + List(LANDS) { "land$it" } + List(Gear.entries.size) { "gear$it" })

    override fun create() {
        kit = Kit(); ears = Ears(host); ui = Ui(kit, ears); save = Save(host.read("save")); goals = Goals(host.read("goals")); tasks = Tasks(ui, goals)
        ears.sounds = host.read("sound") != "off"; ears.music = host.read("music") != "off"; ears.shakes = host.read("feel") != "off"
        recall(); fit(); Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = object : InputAdapter() {
            private val v = Vector3(); private var onField = false
            private fun at(x: Int, y: Int): Vector3 { v.set(x.toFloat(), y.toFloat(), 0f); return ui.cam.unproject(v) }
            override fun touchDown(x: Int, y: Int, pointer: Int, button: Int): Boolean {
                host.tell("touch $x,$y"); if (still > 0f || calm > 0f) return true
                if (pointer != 0) return true
                if (place == Place.LOGO) { if (waiting.isEmpty()) go(Place.TITLE); return true }
                onField = !at(x, y).let { ui.down(it.x, it.y) } && place == Place.PLAY && over == Over.NONE
                if (onField) field?.press(); return true
            }
            override fun touchUp(x: Int, y: Int, pointer: Int, button: Int): Boolean { if (pointer == 0) { if (onField) field?.release() else at(x, y).let { ui.up(it.x, it.y) }; onField = false }; return true }
            override fun keyDown(key: Int): Boolean { if (key == Input.Keys.BACK || key == Input.Keys.ESCAPE) { if (still <= 0f) back(); return true }; return false }
        }
    }
    private fun fit() { val w = if (wide > 0) wide else Gdx.graphics.width; val h = if (tall > 0) tall else Gdx.graphics.height; if (w == 0 || h == 0) return; ui.resize(w, h, if (wide > 0) h / 20 else Gdx.graphics.safeInsetTop, if (wide > 0) h / 40 else Gdx.graphics.safeInsetBottom); field?.resize(w, h, (ui.h - ui.high) * 10f / ui.w) }
    override fun resize(width: Int, height: Int) = fit()
    override fun pause() { if (place == Place.PLAY && over == Over.NONE) show(Over.PAUSE); keep(); jot() }
    private fun keep() { host.write("save", save.line); host.write("goals", goals.line) }
    private val friends get() = save.riders.count { it > 0 }
    /** Writes down the run as it stands (now and then, at its end, and when the game is left): when the system closes the game, it goes on from there. (Nothing once its result has been shown.) */
    private fun jot() { val r = field?.run; host.write("run", if (r == null || over == Over.RESULT) "" else listOf(r.line, if (revived) 1 else 0, news.joinToString(",")).joinToString("|")); host.write("goals", goals.line) }
    private fun recall() {
        val p = host.read("run").split("|"); if (p.size != 3) return; val run = Run.read(p[0]) ?: return
        val some = if (p[2].isEmpty()) emptyList() else p[2].split(",").map { it.toIntOrNull()?.takeIf { v -> v in 0 until LANDS * THINGS } ?: return }; field = open(run); revived = p[1] == "1"; news += some
    }
    private fun open(run: Run) = Field(kit, ears, run, object : Diary {
        override fun broke(thing: Int) = save.broke(thing).also { if (it) news += thing }
        override fun met(rider: Int) = save.met(rider)
    }).also { it.taught = save.runs > 0; it.seen = Watch(goals, run, { save.found }) { friends }::see }
    private fun go(to: Place) { place = to; since = 0f; show(Over.NONE) }
    fun show(o: Over) { calm = if (place == Place.PLAY && over == Over.NONE && o != Over.NONE && o != Over.PAUSE) .45f else 0f; if (o == Over.NONE && place == Place.PLAY && field != null && (over == Over.PAUSE || over == Over.LOST)) ready = COUNT * 3; over = o; opened = 0f }
    /** The back key: closes what is open, stops the game, and from the title leaves. */
    fun back() { when {
        place == Place.LOGO -> go(Place.TITLE)
        over == Over.HOW && place == Place.PLAY -> show(Over.PAUSE)
        over == Over.WIPE -> show(Over.SETTINGS)
        over == Over.PAUSE -> show(Over.NONE)
        over == Over.LOST -> Unit
        over == Over.RESULT -> home()
        over != Over.NONE -> show(Over.NONE)
        place == Place.PLAY -> show(Over.PAUSE)
        else -> host.leave()
    } }

    /** Off it goes, perhaps with somebody aboard already. */
    fun start(first: Int = -1) {
        val s = if (seed != 0) seed else Random.nextInt(1, 1 shl 30); news.clear(); goals.begin(); tasks.hush()
        field = open(Run(s, save.gear.copyOf(), first)); put = -1; fit(); revived = false; doubled = false; beat = false; go(Place.PLAY); ready = 0f; ears.sound("grown", .5f, 1.2f)
    }
    private fun home() { between { if (over == Over.RESULT) field = null; go(Place.TITLE) } }

    override fun render() {
        val dt = if (tick > 0f) tick else Gdx.graphics.deltaTime.coerceAtMost(1f / 20)
        since += dt; opened += dt; if (still > 0f) still -= dt; if (calm > 0f) calm -= if (tick > 0f) tick else Gdx.graphics.deltaTime; if (place != Place.PLAY) kit.ahead(if (place == Place.LOGO) 20 else 6)
        val f = field
        ears.play(when { place == Place.LOGO -> ""; place == Place.PLAY && over != Over.RESULT -> "roll"; else -> "autumn" }, dt, over != Over.NONE && place == Place.PLAY)
        if (place == Place.PLAY && f != null) {
            if (over == Over.NONE && ready > 0f) { val n = ceil(ready / COUNT); ready -= dt; if (ready > 0f && ceil(ready / COUNT) < n) ears.sound("button", .7f, 1.2f) } else if (over == Over.NONE || over == Over.LOST) f.step(dt)
            while (goals.fresh.isNotEmpty()) { val g = goals.fresh.removeFirst(); save.earn(g.pay); tasks.tell(g); ears.sound("aboard"); ears.knock(40, .6f); keep(); host.tell("goal $g") }
            f.draw(); val now = (f.run.time / 10).toInt() * 2 + if (f.run.lost) 1 else 0; if (now != put) { put = now; keep(); jot() }
            if (over == Over.NONE && f.run.lost && f.since > 1.1f) { if (revived) finish() else show(Over.LOST) }
        } else { Gdx.gl.glClearColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, 1f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT) }
        ui.begin(dt); kit.batch.begin()
        when (place) { Place.LOGO -> logo(); Place.TITLE -> title(); Place.PLAY -> controls() }
        when (over) {
            Over.NONE -> Unit; Over.PAUSE -> paused(dt); Over.LOST -> lost(); Over.RESULT -> result(dt); Over.SHED -> shed(); Over.GOALS -> trying(); Over.BOOK -> book()
            Over.SETTINGS -> settings(); Over.HOW -> how(); Over.CREDITS -> credits(); Over.WIPE -> wipe()
        }
        if (place == Place.PLAY && (over == Over.NONE)) tasks.note(dt)
        kit.batch.end()
        val now = "screen $place $over"; if (now != said) { said = now; host.tell(now) }
        if (host.heard) f?.run?.let { r -> val how = "run ${r.land} ${if (r.lost) "LOST" else "ROLL"} ${r.riders.size} ${r.crushed / 10}"; if (how != told) { told = how; host.tell("$how size ${r.size} speed ${r.vx.toInt()} lead ${r.lead.toInt()} leaves ${r.leaves}") } }
        if (host.heard) { val spots = ui.places; if (spots != placed) { placed = spots; host.tell("places $spots") } }
    }
    private fun finish() { val r = field!!.run; save.earn(r.leaves); beat = save.note(r.top, r.land); shownCoins = 0f; host.trade.finished(); keep(); show(Over.RESULT); jot(); ears.sound("over") }
    /** What an ad gives; whoever bought the ads off gets it at once. */
    /** An ad was asked for: until the answer comes nothing can be pressed (for some seconds at most), and it counts once, on the screen that asked. */
    private fun answer(then: (Boolean) -> Unit): (Boolean) -> Unit { val mine = ++asked; val from = place to over; still = 6f; return { if (mine == asked) { asked++; still = 0f; if (from == place to over) then(it) } } }
    private fun between(then: () -> Unit) { val done = answer { then() }; host.trade.between { done(true) } }
    private fun reward(give: () -> Unit) { if (host.trade.free) give() else host.trade.watch(answer { if (it) give() }) }
    private fun gift(free: String, ad: String) = if (host.trade.free) free else if (host.trade.ready) ad else "지금은 광고가 없어요"
    private val gifts get() = host.trade.free || host.trade.ready

    private fun controls() {
        if (over == Over.NONE && ready > 0f) { val n = ceil(ready / COUNT); val k = 1 - (ready / COUNT - (n - 1)); val x = ui.w / 2; val y = ui.h * .62f; kit.draw(kit.disc, x, y, 2.9f, 2.9f, 0f, Ink.DARK, .55f); ui.title("${n.toInt()}", x, y, 1.9f * (1.25f - .25f * min(1f, k * 3f)), Ink.PAPER) }
        ui.round("멈춤", ui.w - .95f, ui.high - .8f, .52f, { show(Over.PAUSE) }) { x, y, r -> for (s in intArrayOf(-1, 1)) kit.box(x + s * r * .3f - r * .13f, y - r * .42f, r * .26f, r * .84f, Ink.PAPER) }
    }

    private fun logo() {
        val a = min(1f, since * 2.4f) * min(1f, max(0f, (1.9f - since) * 3f)); val y = ui.h * .54f
        kit.draw(kit.picture("bar"), ui.w / 2, y, 6.2f, 1.75f, 0f, Ink.RUST, a); ui.title("EL STUDIO", ui.w / 2, y, .8f, Ink.PAPER, alpha = a)
        repeat(3) { waiting.removeFirstOrNull()?.let(kit::picture) }
        if (since > 1.95f && waiting.isEmpty()) go(Place.TITLE)
    }
    private fun cover(name: String, alpha: Float) { val p = kit.picture(name); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight); kit.draw(p, ui.w / 2, ui.h / 2, p.regionWidth * k, p.regionHeight * k, 0f, Color.WHITE, alpha) }

    private fun title() {
        val p = kit.picture("title"); val broad = ui.w > ui.h * .72f; val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.02f; val pw = p.regionWidth * k; val ph = p.regionHeight * k
        kit.draw(p, ui.w / 2 + sin(since * .5f) * (pw - ui.w) * .3f, ui.h - ph / 2 + if (broad) (ph - ui.h) * .4f else 0f, pw, ph)
        kit.batch.setColor(Ink.NIGHT.r, Ink.NIGHT.g, Ink.NIGHT.b, .8f); kit.batch.draw(kit.fade, 0f, 6.8f, ui.w, -6.8f)
        val c = if (broad) ui.w * .72f else ui.w / 2; val drop = Interpolation.bounceOut.apply(min(1f, since / .7f)); val y = ui.high - 1.9f
        ui.fit("logo", ui.w / 2, y + (1 - drop) * 6f, 8.8f, 3.2f)
        if (save.runs > 0) { kit.draw(kit.picture("bar"), ui.w / 2, y - 2.2f, 5.6f, .9f, 0f, Ink.CREAM); ui.words("가장 큰 도토리 ${Words.size(save.best)}", ui.w / 2, y - 2.2f, .42f, Ink.DARK, within = 5f) }
        val b = ui.low + .3f; val going = field != null
        if (going) { ui.button("이어 하기", "이어 하기", c, b + 3.75f, 6.4f, 1.55f, small = "지금 ${Words.size(field!!.run.size)}") { go(Place.PLAY); ready = COUNT * 3 }; ui.button("새로 하기", "새로 하기", c, b + 5.35f, 4.4f, 1.05f, Ink.PINE) { start() } }
        else ui.button("게임 시작", "게임 시작", c, b + 3.75f, 6.4f, 1.65f) { start() }
        ui.button("겨울 채비", "채비", c - 2.62f, b + 2.1f, 2.5f, 1.2f, Ink.PINE, icon = "leaf") { show(Over.SHED) }
        ui.button("과제", "과제", c, b + 2.1f, 2.5f, 1.2f, Ink.PINE, icon = "acorn") { tasks.turn(); show(Over.GOALS) }
        ui.button("부순 것", "도감", c + 2.62f, b + 2.1f, 2.5f, 1.2f, Ink.PINE, icon = "t00") { page = 0; show(Over.BOOK) }
        if (Gear.entries.any { save[it] < it.most && save.leaves >= it.cost(save[it]) }) kit.draw(kit.disc, c - 1.5f, b + 2.6f, .34f, .34f, 0f, Ink.MUSTARD)
        for ((n, o) in listOf("놀이 방법" to Over.HOW, "설정" to Over.SETTINGS, "만든 이들" to Over.CREDITS).withIndex()) ui.link(o.first, o.first, c + (n - 1) * 2.7f, b + .75f, .4f, Ink.PAPER) { show(o.second) }
    }

    private fun paused(dt: Float) {
        ui.cover(); val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 8.2f, 12.2f); ui.title("잠깐 멈춤", c, m + 5f, .85f, Ink.DARK)
        ui.button("계속하기", "계속하기", c, m + 3.45f, 5.8f, 1.5f) { show(Over.NONE) }
        tasks.rows(c, m + 1.95f, 6.9f, .84f, dt)
        toggles(c, m - 1.2f)
        ui.button("놀이 방법", "놀이 방법", c, m - 2.95f, 5.8f, 1.15f, Ink.PINE) { show(Over.HOW) }
        ui.button("처음 화면으로", "처음 화면으로", c, m - 4.4f, 5.8f, 1.15f, Ink.DARK) { go(Place.TITLE) }
    }
    private fun toggles(c: Float, y: Float) {
        fun one(n: Int, label: String, on: Boolean, flip: () -> Unit) = ui.button(label, label, c + (n - 1) * 1.98f, y, 1.85f, 1.15f, if (on) Ink.TEAL else Ink.MOSS, Ink.PAPER, small = if (on) "켜짐" else "꺼짐", act = flip)
        one(0, "소리", ears.sounds) { ears.sounds = !ears.sounds; host.write("sound", if (ears.sounds) "on" else "off") }
        one(1, "음악", ears.music) { ears.music = !ears.music; host.write("music", if (ears.music) "on" else "off") }
        one(2, "진동", ears.shakes) { ears.shakes = !ears.shakes; host.write("feel", if (ears.shakes) "on" else "off") }
    }

    private fun lost() {
        ui.cover(min(.6f, opened * 3f)); val f = field!!; val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 7.8f, 8.8f); ui.title("겨울이 따라잡았어요", c, m + 3.2f, .64f, Ink.DARK, within = 7f)
        ui.fit("squirrel5", c, m + 1.4f, 3f, 2.4f); ui.title(Words.size(f.run.top), c, m - .45f, .8f, Ink.RUST)
        ui.button("이어 하기", "이어 하기", c, m - 1.85f, 6.2f, 1.7f, small = gift("겨울을 밀어내고 불도토리로", "광고 보고 겨울을 밀어내요"), on = gifts) { reward { revived = true; f.run.revive(); show(Over.NONE); jot(); ears.sound("grown") } }
        ui.link("끝내기", "끝내기", c, m - 3.4f, .46f, Ink.DARK) { finish() }
    }

    private fun result(dt: Float) {
        ui.cover(.5f); val r = field!!.run; val c = ui.w / 2; val m = ui.h / 2 + .2f; ui.panel(c, m, 8.4f, 14.7f); if (opened > 1.9f) tasks.turn()
        ui.title("${Words.lands[r.land % LANDS]}까지", c, m + 6.3f, .5f, Ink.TEAL); val t = Interpolation.pow3Out.apply(min(1f, opened / .9f))
        ui.title(Words.size((r.top * Math.pow(t.toDouble(), 4.0)).toLong()), c, m + 5.2f, 1.3f, Ink.DARK, within = 7.4f)
        if (beat) { kit.draw(kit.picture("bar"), c, m + 4.15f, 3f, .8f, 0f, Ink.RUST); ui.title("새 기록", c, m + 4.15f, .44f) } else ui.words("가장 컸을 때 ${Words.size(save.best)}", c, m + 4.15f, .38f, Ink.PINE)
        ui.words("부순 것 ${commas(r.crushed)}  ·  끊지 않고 ${commas(r.bestRow)}", c, m + 3.4f, .34f, Ink.PINE, within = 7f)
        if (news.isNotEmpty()) { val w = 2.1f + min(6, news.size) * .85f; ui.words("처음 부순 것", c - w / 2, m + 2.5f, .32f, Ink.RUST, Align.left); for ((n, k) in news.take(6).withIndex()) ui.fit("t${k / THINGS}${k % THINGS}", c - w / 2 + 2.6f + n * .85f, m + 2.55f, .8f, .8f) }
        tasks.rows(c, m + if (news.isEmpty()) 2.1f else 1.6f, 6.9f, if (news.isEmpty()) .95f else .82f, dt)
        val all = r.leaves * (if (doubled) 2 else 1); shownCoins += (all - shownCoins) * min(1f, dt * 6f); ui.fit("leaf", c - 1f, m - 1.1f, .75f, .75f); ui.title("+${(shownCoins + .5f).toInt()}", c - .35f, m - 1.1f, .64f, Ink.RUST, Align.left)
        if (!doubled && r.leaves > 0) ui.button("두 배로 받기", "두 배로 받기", c, m - 2.25f, 5.6f, 1.15f, Ink.TEAL, small = gift("광고 없이", "광고 보기"), on = gifts) { reward { doubled = true; save.earn(r.leaves); keep(); ears.sound("aboard") } }
        ui.button("다시 달리기", "다시 달리기", c, m - 3.7f, 6.6f, 1.4f) { between { start() } }
        ui.button("친구 태우고 출발", "친구 태우고 출발", c, m - 5.05f, 6.6f, 1.1f, Ink.TEAL, small = gift("한 마리를 태우고 시작해요", "광고 보고 한 마리를 태워요"), on = gifts) { reward { start(Random.nextInt(Rider.entries.size)) } }
        ui.link("겨울 채비", "겨울 채비", c - 1.7f, m - 6.2f, .42f, Ink.DARK) { between { field = null; go(Place.TITLE); show(Over.SHED) } }
        ui.link("처음으로", "처음으로", c + 1.7f, m - 6.2f, .42f, Ink.DARK) { home() }
    }

    /** A page over the title: its name, and a way out. */
    private fun page(name: String): Float { ui.cover(1f); cover("land${if (over == Over.BOOK) min(page, LANDS - 1) else 6}", .45f); val y = ui.high - .95f; ui.title(name, ui.w / 2, y, .8f); ui.round("돌아가기", .95f, y, .55f, { back() }) { x, y0, r -> kit.line(x + r * .22f, y0 + r * .42f, x - r * .24f, y0, r * .2f, Ink.PAPER); kit.line(x - r * .24f, y0, x + r * .22f, y0 - r * .42f, r * .2f, Ink.PAPER) }; return y }
    private fun purse(y: Float) { ui.fit("leaf", ui.w - 2.3f, y, .7f, .7f); ui.title(commas(save.leaves), ui.w - 1.75f, y, .5f, Ink.MUSTARD, Align.left, within = 1.6f) }

    /** What there is to try, and how much of it is done. */
    private fun trying() {
        val top = page("과제"); purse(top); val c = ui.w / 2; val w = min(9.4f, ui.w - .5f); val tall = min(3.2f, (top - ui.low - 4.6f) / Goals.OPEN)
        if (goals.all) { ui.panel(c, top - 3.4f, w, 3.4f); ui.title("과제를 모두 끝냈어요", c, top - 3.4f, .62f, Ink.DARK, within = w - 1f) }
        for (i in 0 until Goals.OPEN) {
            val g = goals[i] ?: continue; val y = top - 1.2f - tall * (i + .5f); val x = c - w / 2 + .75f; val far = max(0, goals.far(i)); val long = w - 4.2f; ui.panel(c, y, w, tall - .22f)
            ui.title(Words.goal(g), x, y + tall * .2f, .45f, Ink.DARK, Align.left, within = long); kit.box(x, y - tall * .06f, long, .16f, Ink.MOSS, .45f); if (far > 0) kit.box(x, y - tall * .06f, long * far / g.need, .16f, Ink.TEAL)
            if (g.need > 1) ui.words("${commas(far)} / ${commas(g.need)}", x, y - tall * .22f, .33f, Ink.PINE, Align.left)
            ui.fit("leaf", c + w / 2 - 2.35f, y + tall * .2f, .62f, .62f); ui.title("+${g.pay}", c + w / 2 - 1.95f, y + tall * .2f, .44f, Ink.RUST, Align.left)
            ui.button("넘기기 ${i + 1}", "넘기기", c + w / 2 - 1.75f, y - tall * .17f, 2.4f, .95f, Ink.TEAL, small = gift("보상 없이", "광고 보기"), on = gifts) { reward { goals.skip(i); keep(); ears.sound("aboard") } }
        }
        val y = top - 1.2f - tall * Goals.OPEN - .9f; val each = Goal.entries.size; val cols = 10; ui.words("끝낸 과제 ${goals.finished} / $each", c, y, .42f, Ink.PAPER)
        for (i in 0 until each) kit.draw(kit.disc, c + (i % cols - (cols - 1) / 2f) * .74f, y - .95f - (i / cols) * .74f, .5f, .5f, 0f, if (i < goals.finished) Ink.MUSTARD else Ink.MOSS, if (i < goals.finished) 1f else .4f)
    }
    private fun shed() {
        val top = page("겨울 채비"); purse(top); val c = ui.w / 2; val w = min(9.4f, ui.w - .5f); val tall = min(2.75f, (top - ui.low - 1.2f) / Gear.entries.size)
        for ((n, g) in Gear.entries.withIndex()) {
            val y = top - 1.1f - tall * (n + .5f); val l = save[g]; ui.panel(c, y, w, tall - .22f); ui.fit(Words.picture(g), c - w / 2 + 1.2f, y, 1.55f, tall - .8f)
            val x = c - w / 2 + 2.2f; ui.title(Words.name(g), x, y + tall * .24f, .5f, Ink.DARK, Align.left); ui.words(Words.effect(g, max(1, l)), x, y - .02f, .37f, if (l == 0) Ink.MOSS else Ink.PINE, Align.left, within = w - 4.8f)
            for (i in 0 until g.most) kit.draw(kit.disc, x + .1f + i * .3f, y - tall * .25f, .2f, .2f, 0f, if (i < l) Ink.RUST else Ink.MOSS, if (i < l) 1f else .6f)
            if (l < g.most) ui.button("사기 ${Words.name(g)}", "${g.cost(l)}", c + w / 2 - 1.35f, y, 2.05f, 1.15f, if (save.leaves >= g.cost(l)) Ink.RUST else Ink.MOSS, icon = "leaf") { if (save.buy(g)) { ears.sound("aboard"); keep() } else ears.sound("bump", .4f) } else ui.title("다 갖춤", c + w / 2 - 1.35f, y, .4f, Ink.PINE)
        }
    }
    private val shade = Color(.12f, .17f, .20f, 1f)
    /** What has been broken, a land on each page, and at the end who has come aboard. */
    private fun book() {
        val top = page(if (page < LANDS) Words.lands[page] else "함께 탄 친구"); val c = ui.w / 2; val w = min(4.4f, (ui.w - .6f) / 2); ui.words(if (page < LANDS) "${save.found} / ${LANDS * THINGS}" else "${save.riders.count { it > 0 }} / ${Rider.entries.size}", ui.w - 1.1f, top, .42f, Ink.MUSTARD)
        if (page < LANDS) { val h = min(4f, (top - ui.low - 3.2f) / 3); for (k in 0 until THINGS) {
            val i = page * THINGS + k; val n = save.things[i]; val x = c + (k % 2 - .5f) * w; val y = top - 1.2f - h * (k / 2 + .5f); ui.panel(x, y, w - .2f, h - .2f, if (n > 0) Ink.CREAM else Ink.PINE); ui.fit("t$page$k", x, y + h * .1f, w * .6f, h * .55f, if (n > 0) Color.WHITE else shade, if (n > 0) 1f else .8f)
            ui.title(if (n > 0) Words.things[i] else "?", x, y - h * .27f, .42f, if (n > 0) Ink.DARK else Ink.MOSS, within = w - .6f); if (n > 0) ui.words("%,d개".format(n), x, y - h * .39f, .3f, Ink.TEAL) } }
        else { val h = min(1.75f, (top - ui.low - 3f) / Rider.entries.size); for (r in Rider.entries) { val n = save.riders[r.ordinal]; val y = top - 1.1f - h * (r.ordinal + .5f); ui.panel(c, y, min(9.2f, ui.w - .5f), h - .14f, if (n > 0) Ink.CREAM else Ink.PINE); val x = c - min(9.2f, ui.w - .5f) / 2; ui.fit("rider${r.ordinal}", x + 1f, y, 1.3f, h - .3f, if (n > 0) Color.WHITE else shade); ui.title(if (n > 0) Words.name(r) else "?", x + 2f, y + (if (n > 0) h * .16f else 0f), .44f, if (n > 0) Ink.DARK else Ink.MOSS, Align.left); if (n > 0) ui.words(Words.effect(r), x + 2f, y - h * .2f, .34f, Ink.PINE, Align.left) } }
        val y = ui.low + 1f; ui.button("앞 쪽", "앞", c - 2.6f, y, 2f, 1.05f, Ink.TEAL, on = page > 0) { page-- }; ui.button("뒤 쪽", "뒤", c + 2.6f, y, 2f, 1.05f, Ink.TEAL, on = page < LANDS) { page++ }; ui.pips(c, y, page + 1, LANDS + 1, 0, .2f)
    }
    private fun settings() {
        val top = page("설정"); val c = ui.w / 2; ui.panel(c, top - 2.3f, 8.6f, 2.2f); toggles(c, top - 2.3f)
        ui.panel(c, top - 6.1f, 8.6f, 4.6f); ui.title("광고 없애기", c, top - 4.6f, .6f, Ink.DARK); ui.words("한 번 사면 광고가 나오지 않고, 이어 하기와", c, top - 5.25f, .37f, Ink.PINE, within = 7.6f); ui.words("친구 태우기를 광고 없이 바로 쓸 수 있어요", c, top - 5.75f, .37f, Ink.PINE, within = 7.6f)
        if (host.trade.free) ui.title("광고가 없는 상태예요", c, top - 6.8f, .5f, Ink.RUST) else ui.button("광고 없애기", host.trade.offer, c, top - 6.8f, 6.4f, 1.2f, if (host.trade.open) Ink.RUST else Ink.MOSS, on = host.trade.open) { host.trade.buy() }
        ui.link("구매 복원", "구매 복원", c, top - 7.85f, .38f, Ink.PINE) { host.trade.restore() }
        ui.button("개인정보처리방침", "개인정보처리방침", c, top - 9.6f, 6.4f, 1.15f, Ink.PINE) { host.open("https://jeiel85.github.io/dotori/privacy.html") }
        ui.button("기록 지우기", "기록 지우기", c, top - 11f, 6.4f, 1.15f, Ink.DARK) { show(Over.WIPE) }
        ui.words("도토리 달리기 ${host.version}", c, top - 12.2f, .34f, Ink.MOSS)
    }
    private fun wipe() {
        ui.cover(1f); cover("land6", .45f); val c = ui.w / 2; val m = ui.h / 2; ui.panel(c, m, 8f, 6.4f); ui.title("기록을 지울까요?", c, m + 2f, .66f, Ink.DARK); ui.words("기록, 은행잎, 과제, 채비, 부순 것이 모두 처음으로 돌아가요", c, m + 1.15f, .36f, Ink.PINE, within = 7f)
        ui.button("지우기", "지우기", c, m - .1f, 5.6f, 1.25f) { save.wipe(); goals.wipe(); tasks.hush(); field = null; keep(); jot(); show(Over.SETTINGS) }; ui.button("그만두기", "그만두기", c, m - 1.7f, 5.6f, 1.25f, Ink.PINE) { show(Over.SETTINGS) }
    }
    private fun how() {
        val top = page("놀이 방법"); val c = ui.w / 2; val rows = listOf(
            Triple("squirrel2", "누르기", listOf("내리막에서 누르고 있으면 무거워져요", "비탈에 딱 맞게 내리면 빨라져요")),
            Triple("squirrel3", "떼기", listOf("땅에서 떼면 튀어 올라요", "오래 누를수록 높이 튀어요")),
            Triple("t03", "부수기", listOf("도토리보다 작은 것은 부서지고", "부술수록 도토리가 커져요")),
            Triple("t05", "피하기", listOf("깃발이 꽂힌 것은 아직 너무 커요", "불이 붙으면 무엇이든 부숴요")),
            Triple("wind", "겨울", listOf("뒤에서 겨울바람이 쫓아와요", "느려지면 따라잡혀 끝나요")))
        val h = min(3.3f, (top - ui.low - 1.3f) / rows.size); val w = min(9.4f, ui.w - .5f)
        for ((n, r) in rows.withIndex()) { val y = top - 1.1f - h * (n + .5f); ui.panel(c, y, w, h - .24f); val x = c - w / 2; ui.fit(r.first, x + 1.45f, y, 1.9f, h - .9f); ui.title(r.second, x + 2.75f, y + h * .2f, .52f, Ink.DARK, Align.left); r.third.forEachIndexed { k, s -> ui.words(s, x + 2.75f, y - h * .05f - k * .54f, .36f, Ink.PINE, Align.left, within = 6.2f) } }
    }
    private fun credits() {
        val top = page("만든 이들"); val c = ui.w / 2; ui.panel(c, top - 6.1f, min(9.2f, ui.w - .5f), 9.8f); var y = top - 2f
        for ((a, b) in listOf("만든 곳" to listOf("EL Studio"), "그림" to listOf("이미지 생성 도구로 그리고 손질함"), "소리와 음악" to listOf("게임을 위해 직접 합성함"), "글꼴" to listOf("Black Han Sans, Pretendard (SIL OFL 1.1)"), "만드는 데 쓴 것" to listOf("libGDX (Apache 2.0)", "Google Mobile Ads, Google Play Billing"))) { ui.title(a, c, y, .46f, Ink.DARK); y -= .62f; for (s in b) { ui.words(s, c, y, .34f, Ink.PINE, within = 8.2f); y -= .52f }; y -= .5f }
    }
    override fun dispose() { ears.dispose(); kit.dispose() }
}
