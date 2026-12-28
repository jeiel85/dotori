package com.jeiel85.dotori.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.jeiel85.dotori.core.Event
import com.jeiel85.dotori.core.LANDS
import com.jeiel85.dotori.core.Rider
import com.jeiel85.dotori.core.Rules
import com.jeiel85.dotori.core.Run
import com.jeiel85.dotori.core.THINGS
import com.jeiel85.dotori.core.Thing
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Told when something was broken or met, says whether it was the first time ever. */
interface Diary { fun broke(thing: Int): Boolean; fun met(rider: Int): Boolean }

/** The run as it is seen, heard and felt: hills, the acorn with the squirrel and its passengers on it, winter behind. */
class Field(private val kit: Kit, private val feel: Feel, val run: Run, private val diary: Diary) {
    /** The world, and the glass before it (10 wide), on which words and numbers are. */
    val cam = OrthographicCamera()
    private val glass = OrthographicCamera()
    private var tallness = 2.2f; private var top = 0f; private var px = 1f
    private val bits = Bits(kit); private val dice = Random(4)
    var time = 0f; private set
    private var owed = 0f; private var stop = 0f; private var slow = 0f; private var shake = 0f; private var flash = 0f; private var punch = 0f
    private var wide = 12f; private var cy = 0f; private var ahead = 0f; private var settled = false
    /** Since it has outgrown a land: 0 to 1, while everything draws back. */
    private var leap = 1f
    private var was = 0; private var turn = 0f
    /** What sticks to the acorn: picture, angle on it, size. */
    private class Stuck(val name: String, val at: Float, var size: Float)
    private val stuck = ArrayList<Stuck>()
    private var pose = 0; private var ouch = 0f; private var joy = 0f; private var stretch = 0f; private var lean = 0f
    private var note = 0f; private var shown = run.size.toDouble(); private var howl = 0f; private var flake = 0f
    private class Fell(val name: String, var x: Float, var y: Float, var vx: Float, var vy: Float) { var turn = 0f }
    private val fell = ArrayList<Fell>()
    /** What is told on a card at the bottom: something broken for the first time, or who has come aboard. */
    private class Found(val name: String, val title: String, val word: String) { var age = 0f }
    /** The number of things broken one after another, as it is shown: it jumps with each, and stays a moment after the last. */
    private var rowed = 0f; private var rows = 0; private var gone = 0f; private var warm = 0f
    private val found = ArrayDeque<Found>()
    /** Whether the player has played before: then nothing is explained. */
    var taught = true
    /** Seconds since the run was lost. */
    var since = 0f; private set
    val ending get() = run.lost

    fun resize(w: Int, h: Int, safe: Float) { tallness = h.toFloat() / w; glass.setToOrtho(false, 10f, 10f * tallness); px = w / 10f; top = 10f * tallness - safe }
    fun press() { run.press(); if (run.ground) stretch = -.18f }
    fun release() = run.release()

    fun step(dt: Float) {
        time += dt; if (stop > 0f) stop -= dt else { owed = min(owed + dt * if (slow > 0f) { slow -= dt; .4f } else 1f, .08f) }
        while (owed >= Rules.STEP) { owed -= Rules.STEP; run.step(); hear() }
        val still = if (stop > 0f) 0f else if (slow > 0f) dt * .4f else dt; bits.step(still)
        shake = max(0f, shake - dt * (1.3f + shake * 3f)); flash = max(0f, flash - dt * 2.6f); punch = max(0f, punch - dt * 4f); ouch = max(0f, ouch - dt); joy = max(0f, joy - dt); leap = min(1f, leap + dt / 1.5f); note = max(0f, note - dt); rowed = max(0f, rowed - dt * 4f); warm += ((if (run.blaze > 0f) min(1f, run.blaze / Rules.BLAZE) else run.heat) - warm) * min(1f, dt * 12f); if (run.row >= 5) { rows = run.row; gone = 1f } else gone = max(0f, gone - dt * 2f)
        stretch += (0f - stretch) * min(1f, dt * 9f); turn -= run.vx * still / run.r; lean += ((run.vx * .012f + atan(run.hills.slope(run.x)) * .35f) - lean) * min(1f, dt * 5f)
        shown += (run.size - shown) * min(1f, dt * 8f); if (run.lost) since += dt
        for (f in fell) { f.vy -= 24f * dt; f.x += f.vx * dt; f.y += f.vy * dt; f.turn += dt * 300f }; fell.removeAll { it.y < run.y - 30f }
        if (!hinting) found.firstOrNull()?.let { it.age += dt; if (it.age > 1.5f) found.removeFirst() }
        if (run.blaze > 0f && still > 0f) repeat(2) { bits.flame(run.x - run.r * .4f, run.y + run.r, run.vx, run.vy, run.r) }
        if (run.ground && !run.lost && dice.nextFloat() < dt * run.vx) bits.dust(run.x - run.r * .5f, run.y + .1f, 1, 2f, TONES[run.land % LANDS].rim, .5f)
        val near = ((16f - run.lead) / 12f).coerceIn(0f, 1f); flake += dt * (6f + near * 70f); while (flake > 1f) { flake -= 1f; val v = cam.viewportWidth; if (near > 0f || dice.nextInt(4) == 0) bits.snow(cam.position.x - v / 2 - .3f, cam.position.y + (dice.nextFloat() - .6f) * v * 1.2f, 1f + near) }
        howl -= dt; if (near > .3f && howl <= 0f && !run.lost) { howl = 1.6f; feel.sound("howl", near * .7f, .9f + near * .2f) }
        look(dt)
    }
    /** The camera: the faster and the higher, the further away; the ground lies a little below the middle. */
    private fun look(dt: Float) {
        val g = (run.hills.y(run.x) + run.hills.y(run.x + 4f) + run.hills.y(run.x + 8f)) / 3; val high = max(0f, run.y - g)
        val want = 10.8f + (run.r - Rules.SMALL) * 4.5f + ((run.vx - 9f) / 15f).coerceIn(0f, 1f) * 5f + (high - 5f).coerceIn(0f, 8f) * .5f; val k = if (settled) min(1f, dt * 1.8f) else 1f; wide += (want - wide) * k
        val y = g + (high * .45f).coerceAtMost(6f) + wide * tallness * .155f; cy += (y - cy) * (if (settled) min(1f, dt * 4.5f) else 1f); ahead += ((.22f + (run.vx - 9f) * .006f).coerceIn(.18f, .32f) - ahead) * k; settled = true
    }
    private val far get() = Rules.SHRINK + (1 - Rules.SHRINK) * Interpolation.pow3.apply(leap)

    private fun sound(name: String, volume: Float = 1f, pitch: Float = 1f) = feel.sound(name, volume, pitch)
    /** The steps of a merry scale, higher with everything that breaks. */
    private fun note(n: Int): Float { val steps = intArrayOf(0, 2, 4, 7, 9); val k = (n - 1) % 20; return Math.pow(2.0, (steps[k % 5] + 12 * (k / 5)) / 12.0).toFloat() * .5f }
    /** A place in the world as one on the glass. */
    private fun gx(x: Float) = 5f + (x - cam.position.x) / cam.viewportWidth * 10f
    private fun gy(y: Float) = 5f * tallness + (y - cam.position.y) / cam.viewportWidth * 10f
    private fun word(s: String, x: Float, y: Float, high: Float, color: Color, life: Float = .9f) = bits.word(s, gx(x).coerceIn(1.8f, 8.2f), gy(y), high, color, life)

    /** Whoever else wants to know what happens (the goals). */
    var seen: (Event) -> Unit = {}
    private fun hear() {
        if (run.events.isEmpty()) return
        val all = ArrayList(run.events); run.events.clear(); val t = TONES[run.land % LANDS]; all.forEach(seen)
        for (e in all) when (e) {
            is Event.Crush -> {
                val name = "t${e.land}${e.kind}"; val s = e.size; bits.pieces(kit.picture(name), e.x, e.y, s * 1.5f, run.vx, run.vy, if (s > .6f) 3 else 2, if (s > .6f) 3 else 2); bits.dust(e.x, e.y + .2f, 2, 4f, t.rim, s)
                sound("crunch${dice.nextInt(4)}", min(1f, .35f + s * .4f), 1.35f - min(.7f, s * .4f)); if (e.n > 1) sound("note", min(.55f, .22f + e.n * .004f), note(e.n)); feel.knock((6 + s * 16).toInt(), min(1f, .2f + s * .35f))
                if (s > .3f) { stuck += Stuck(name, dice.nextFloat() * 360f, s); if (stuck.size > 16) stuck.removeAt(0) }
                if (s >= .9f) { shake = max(shake, .16f + s * .16f); punch = max(punch, .5f); if (s >= 1.2f) stop = max(stop, .045f) }
                rowed = 1f; if (e.n >= 10 && e.n % 10 == 0) joy = .6f
                if (diary.broke(e.land * THINGS + e.kind)) found += Found(name, Words.things[e.land * THINGS + e.kind], "처음 부쉈어요")
            }
            is Event.Bump -> { sound("bump"); feel.knock(120, 1f); shake = max(shake, .8f); stop = max(stop, .07f); ouch = .7f; bits.chips(e.x, e.y, 16, 11f, Ink.BARK, 1.6f); flash = .25f; if (e.fell >= 0) { fell += Fell("rider${e.fell}", run.x, run.y + run.r * 2 + 1.6f, -4f, 11f); sound("fell", .8f) } }
            is Event.Leaf -> { sound("leaf", .5f, 1f + (e.n % 5) * .09f); bits.chips(e.x, e.y, 4, 5f, Ink.MUSTARD, .8f, run.vx * .4f) }
            is Event.Aboard -> { sound("aboard"); feel.knock(30, .6f); joy = 1f; stop = max(stop, .05f); found.addFirst(Found("rider${e.rider}", Words.name(Rider.entries[e.rider]), Words.effect(Rider.entries[e.rider]))); diary.met(e.rider); if (e.left >= 0) fell += Fell("rider${e.left}", run.x, run.y + run.r * 2 + 2f, -3f, 8f) }
            is Event.Land -> {
                stretch = -min(.32f, e.force * .018f)
                if (e.clean) { sound("clean", .8f, .85f + min(8, e.streak) * .07f); feel.knock(22, .6f); bits.chips(e.x, e.y + .2f, 8, 8f, t.rim, 1.1f, run.vx * .5f); punch = max(punch, .35f); word(if (e.streak > 1) "딱! ${e.streak}" else "딱!", run.x, run.y + run.r * 2 + 2.6f, .62f + min(.5f, e.streak * .05f), Ink.MUSTARD, .7f) }
                else { sound("land", min(1f, e.force * .05f)); bits.dust(e.x, e.y + .1f, 3, 5f, t.rim); if (e.force > 9f) shake = max(shake, .2f) }
            }
            is Event.Hop -> { sound("hop", .3f + e.power * .05f, 1.2f - e.power * .03f); stretch = min(.3f, e.power * .035f) }
            is Event.Pound -> { sound("bump", .8f, .7f); shake = max(shake, .7f); bits.dust(e.x, e.y + .2f, 14, 13f, t.rim, 1.8f); feel.knock(80, 1f) }
            is Event.Blaze -> { sound("blaze"); feel.knock(90, .9f); flash = max(flash, .5f); word("불도토리", run.x, run.y + run.r * 2 + 3.4f, 1.1f, Ink.RUST, 1.3f); joy = 1f; punch = 1f }
            is Event.Cool -> sound("cool", .5f)
            is Event.Grown -> { was = run.land - 1; leap = 0f; val f = Rules.SHRINK; wide = wide * 1f; cy = run.y + (cy - run.y) * f; bits.shrink(run.x, run.y, f); for (s in stuck) s.size *= f; stuck.removeAll { it.size < .2f }; for (q in fell) { q.x = run.x + (q.x - run.x) * f; q.y = run.y + (q.y - run.y) * f }
                slow = max(slow, .7f); flash = .8f; joy = 2f; sound("grown"); feel.knock(200, 1f) }
            is Event.Lost -> { sound("lost"); feel.knock(260, 1f); shake = 1f }
        }
    }

    // ---- What is seen
    fun draw() {
        val b = kit.batch; val f = far; val vw = wide * f * (1 - punch * .03f); val s = shake * shake * .5f * f; val t = time * 38f
        cam.viewportWidth = vw; cam.viewportHeight = vw * tallness; val push = 1 - Interpolation.pow2.apply(leap); cam.position.set(run.x + vw * ahead + sin(t * 1.1f) * s, MathUtils.lerp(cy, run.y + vw * tallness * .10f, push * .6f) + sin(t * 1.7f + 1) * s, 0f); cam.update()
        val tone = TONES[run.land % LANDS]; Gdx.gl.glClearColor(tone.sky.r, tone.sky.g, tone.sky.b, 1f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        b.projectionMatrix = glass.combined; b.begin(); sky(); b.end()
        b.projectionMatrix = cam.combined; b.begin(); back(); prizes(); ground(); things(); bits.draw(); acorn(); fallen(); winter(); b.end()
        b.projectionMatrix = glass.combined; b.begin(); if (flash > 0f) kit.box(0f, 0f, 10f, 10f * tallness, Ink.PAPER, flash * .7f); frost(); bits.words(px); hud(); b.end()
    }
    private fun mix(a: Color, b: Color, k: Float, out: Color) = out.set(a).lerp(b, k)
    private val c1 = Color(); private val c2 = Color()
    private fun blend() = Interpolation.smooth.apply(min(1f, leap * 1.3f))
    private fun scene(land: Int, alpha: Float) {
        val h = 10f * tallness; val name = "land$land"; val t = TONES[land]
        if (!kit.ready(name)) { kit.box(0f, 0f, 10f, h, t.sky, alpha); kit.batch.setColor(t.foot.r, t.foot.g, t.foot.b, alpha); kit.batch.draw(kit.fade, 0f, h * .28f, 10f, h * .5f); return }
        // The painted land goes by slowly, every other one turned round, so that it never ends.
        val p = kit.picture(name); val w = h * p.regionWidth / p.regionHeight; var x = -((run.far * .10f + land * 3f) % (2 * w)); var k = 0; while (x < 10f) { if (x + w > 0f) kit.draw(p, x + w / 2, h / 2, w * (if (k % 2 == 0) 1 else -1), h, 0f, Color.WHITE, alpha); x += w - .01f; k++ }
    }
    private fun sky() { val k = blend(); if (k < 1f) scene(was % LANDS, 1f); scene(run.land % LANDS, k) }

    private val verts = FloatArray(20 * 96)
    private fun put(n: Int, x: Float, y: Float, c: Float, u: Float, v: Float): Int { verts[n] = x; verts[n + 1] = y; verts[n + 2] = c; verts[n + 3] = u; verts[n + 4] = v; return n + 5 }
    /** A strip along a line: from `y0` down to `y1` under it, in two colours (upper and lower). */
    private fun strip(tex: TextureRegion, scale: Float, from: Float, to: Float, step: Float, slide: Float, d0: Float, d1: Float, c0: Color, c1: Color, line: (Float) -> Float) {
        val a = c0.toFloatBits(); val b = c1.toFloatBits(); var n = 0; var x = from; var y = line(x); while (x < to) {
            val nx = x + step; val ny = line(nx); val u0 = (x + slide) / scale; val u1 = (nx + slide) / scale; val v0 = d0 / scale; val v1 = d1 / scale
            n = put(n, x, y - d1, b, u0, v1); n = put(n, x, y - d0, a, u0, v0); n = put(n, nx, ny - d0, a, u1, v0); n = put(n, nx, ny - d1, b, u1, v1)
            if (n == verts.size) { kit.batch.draw(tex.texture, verts, 0, n); n = 0 }; x = nx; y = ny
        }
        if (n > 0) kit.batch.draw(tex.texture, verts, 0, n)
    }
    private fun wave(x: Float, k: Int) = sin(x * .21f + k * 1.7f) * 1.5f + sin(x * .083f + k) * 2.4f
    private val left get() = cam.position.x - cam.viewportWidth / 2 - .5f; private val right get() = cam.position.x + cam.viewportWidth / 2 + .5f
    /** Two rows of hills behind, and on them what the next land holds, as large as it still is. */
    private fun back() {
        val t = TONES[run.land % LANDS]; val vw = cam.viewportWidth; val next = (run.land + 1) % LANDS; val paint = kit.brush
        for (k in 1 downTo 0) {
            val slow = if (k == 1) .72f else .45f; val slide = cam.position.x * slow; val base = cam.position.y - vw * (if (k == 1) .16f else .34f) - cam.position.y * 0f; mix(t.back, t.foot, if (k == 1) .55f else .1f, c1); mix(t.back, t.body, if (k == 1) 0f else .45f, c2)
            fun line(x: Float) = base + wave(x - slide, k) * vw / 15f
            var i = floor((left - slide) / 7f).toInt() - 1; while (i * 7f + slide < right + 5f) { val h = (i * 92821 + k * 77 + run.land * 131) and 0xffff; if (h % 5 < 3) { val x = i * 7f + slide + (h % 40) * .1f; val kind = h / 7 % THINGS; val p = kit.picture("t$next$kind"); val w = (2.2f + kind * .5f) * (if (k == 1) .8f else 1.25f); val ph = w * p.regionHeight / p.regionWidth; kit.draw(p, x, line(x) + ph * .44f, w, ph, 0f, c1, 1f) }; i++ }
            strip(paint, 9f, left, right, vw / 24, -slide, 0f, vw * 1.2f, c1, c2, ::line)
        }
    }
    private fun ground() {
        val h = run.hills; val t = TONES[run.land % LANDS]; val vw = cam.viewportWidth; val st = vw / 56; val p = kit.brush; val from = floor(left / st) * st; val u = vw / 15f
        fun line(x: Float) = h.y(x)
        strip(p, 7f, from, right, st, 0f, 2.6f * u, vw * 1.6f, t.body, t.deep, ::line); strip(p, 5f, from, right, st, 0f, 1.05f * u, 2.6f * u, t.body, t.body, ::line); strip(p, 4f, from, right, st, 3f, .3f, 1.05f * u, t.band, t.band, ::line); strip(p, 3f, from, right, st, 1f, -.03f, .3f, t.rim, t.rim, ::line)
        // Tufts, stones, kerbs: short strokes along the rim.
        var i = floor(left / .55f).toInt(); while (i * .55f < right) { val k = (i * 73856093) ushr 8 and 0xff; if (k < 120) { val x = i * .55f + k * .001f; val y = h.y(x); val a = h.slope(x); val l = .12f + k * .0018f; kit.line(x, y - .05f, x - a * l + (k % 7 - 3) * .03f, y + l, .07f, t.rim); if (k % 3 == 0) kit.line(x + .1f, y - .55f * u - (k % 5) * .06f, x + .1f + .5f * u, y - .55f * u - (k % 5) * .06f + a * .5f * u, .05f, t.rim, .55f) }; i++ }
    }
    private fun things() {
        val h = run.hills; val might = run.might
        for (t in run.things) {
            if (t.gone || t.x < left - 2 || t.x > right + 2) continue
            val p = kit.picture("t${t.land}${t.kind}"); val y = h.y(t.x); val w = t.size * 1.55f; val ph = w * p.regionHeight / p.regionWidth; val a = atan(h.slope(t.x)) * MathUtils.radiansToDegrees * .75f; val big = t.size > might
            kit.batch.setColor(1f, 1f, 1f, 1f); kit.batch.draw(p, t.x - w / 2, y - .08f, w / 2, 0f, w, ph, 1f, 1f, a + if (big) sin(time * 5f + t.x) * 1.5f else 0f)
            // What is still too large carries a pennant.
            if (big) { val fx = t.x + sin(-a * MathUtils.degreesToRadians) * ph; val fy = y + ph + .1f; kit.line(fx, fy - .2f, fx, fy + 1.15f, .09f, Ink.DARK); for (k in 0 until 4) { val s = sin(time * 9f + k) * .05f; kit.box(fx + k * .2f, fy + .55f + k * .06f + s, .21f, .55f - k * .12f, Ink.RUST) } }
        }
    }
    private fun prizes() {
        for (p in run.prizes) {
            if (p.gone || p.x < left - 2 || p.x > right + 2) continue; val y = p.y + sin(time * 3f + p.x) * .12f
            if (p.rider < 0) { val s = abs(sin(time * 3.2f + p.x * .7f)) * .65f + .35f; kit.draw(kit.picture("leaf"), p.x, y, .92f * s, .92f, sin(time * 2f + p.x) * 14f) }
            else { val q = kit.picture("balloon"); val h = 3.4f; val w = h * q.regionWidth / q.regionHeight; kit.draw(q, p.x, y + 1.9f, w, h, sin(time * 1.6f) * 4f); rider(p.rider, p.x, y - .55f, 1.5f, sin(time * 1.6f) * 6f) }
        }
    }
    private fun rider(k: Int, x: Float, y: Float, tall: Float, tilt: Float, alpha: Float = 1f) { val p = kit.picture("rider$k"); val w = tall * p.regionWidth / p.regionHeight; kit.batch.setColor(1f, 1f, 1f, alpha); kit.batch.draw(p, x - w / 2, y, w / 2, 0f, w, tall, 1f, 1f, tilt) }
    /** The acorn, what sticks to it, and whoever is on top of it: the squirrel, and the passengers on one another's shoulders. */
    private fun acorn() {
        val f = far; val a = atan(if (run.ground) run.hills.slope(run.x) else (run.vy / max(4f, run.vx)) * .4f); val r = run.r; val cx = run.x - sin(a) * 0f; val by = run.y + r
        if (!run.ground) { val g = run.hills.y(run.x); val d = (run.y - g); kit.draw(kit.disc, run.x, g + .05f, r * 2.2f * (1 - min(.6f, d * .05f)), .22f, atan(run.hills.slope(run.x)) * MathUtils.radiansToDegrees, Ink.NIGHT, .28f) }
        if (run.blaze > 0f) { val p = .5f + .5f * sin(time * 22f); kit.draw(kit.puff[0], cx, by, r * (3f + p * .2f), r * (3f + p * .2f), time * 90f, Ink.RUST, .85f); kit.draw(kit.puff[1], cx, by, r * (2.55f + p * .2f), r * (2.55f + p * .2f), -time * 120f, Ink.MUSTARD, .95f) }
        for (s in stuck) { val q = turn * MathUtils.radiansToDegrees + s.at; val p = kit.picture(s.name); val w = min(s.size * 1.0f, r * .95f); kit.draw(p, cx + MathUtils.cosDeg(q) * r * .98f, by + MathUtils.sinDeg(q) * r * .98f, w, w * p.regionHeight / p.regionWidth, q - 90f) }
        val sx = 1 - stretch * .5f; val sy = 1 + stretch; kit.batch.setColor(1f, 1f, 1f, 1f); val p = kit.picture("acorn"); val d = r * 2.12f
        // (Squeezed from above while it turns: turned first, then squeezed.)
        turned(p, cx, by - (1 - sy) * r, d, d, turn * MathUtils.radiansToDegrees, sx, sy)
        // Those on top are as large as the land they came into.
        val k = f; val foot = by + r * sy - .06f; val tall = 1.75f * k; pose = when { run.lost -> 5; ouch > 0f -> 4; joy > 0f && !run.ground -> 3; !run.ground -> if (run.down) 2 else 3; run.down -> 2; else -> (time * (5f + run.vx * .45f)).toInt() % 2 }
        val sp = kit.picture("squirrel$pose"); val sway = -lean * MathUtils.radiansToDegrees * .55f; val sw = tall * sp.regionWidth / 512f; val sh = tall * sp.regionHeight / 512f; val hop = if (run.ground && pose < 2) abs(sin(time * (5f + run.vx * .45f) * MathUtils.PI)) * .07f else 0f
        kit.batch.draw(sp, cx - sw / 2, foot + hop, sw / 2, 0f, sw, sh, 1f, 1f, sway)
        var bx = cx - MathUtils.sinDeg(sway) * tall * .8f; var yy = foot + tall * .80f; for ((n, w) in run.riders.withIndex()) { val tilt = sway * (1.2f + n * .5f) + sin(time * 5f + n * 1.4f) * 3f; val h = 1.3f * k; rider(w, bx, yy + (stretch * -.6f + sin(time * 11f + n) * .02f) * (n + 1), h, tilt); bx -= MathUtils.sinDeg(tilt) * h * .8f; yy += h * .80f }
    }
    private val quad = FloatArray(20)
    private fun turned(p: TextureRegion, x: Float, y: Float, w: Float, h: Float, deg: Float, sx: Float, sy: Float) {
        val c = MathUtils.cosDeg(deg); val s = MathUtils.sinDeg(deg); val col = Color.WHITE.toFloatBits(); var n = 0
        for ((ix, iy) in CORNERS) { val px = ix * w / 2; val py = iy * h / 2; quad[n++] = x + (px * c - py * s) * sx; quad[n++] = y + (px * s + py * c) * sy; quad[n++] = col; quad[n++] = if (ix < 0) p.u else p.u2; quad[n++] = if (iy < 0) p.v2 else p.v }
        kit.batch.draw(p.texture, quad, 0, 20)
    }
    private fun fallen() { for (f in fell) { val p = kit.picture(f.name); val h = 1.5f * far; kit.draw(p, f.x, f.y, h * p.regionWidth / p.regionHeight, h, f.turn) } }
    /** Winter: the north wind's face at the edge of the snow it brings. */
    private fun winter() {
        val x = run.winter; val l = left; if (x < l - 7f) return
        val h = cam.viewportHeight; val y0 = cam.position.y - h / 2; if (x > l) { kit.box(l, y0, max(0f, x - l - .8f), h, Ink.FROST, .93f); for (i in 0..9) { val y = y0 + h * (i + .5f) / 10; kit.draw(kit.puff[i % 4], x - 1f + sin(time * 2f + i * 1.9f) * .5f, y, h * .16f, h * .16f, i * 57f + time * 20f, Ink.FROST, .95f) } }
        val p = kit.picture("wind"); val w = 7.5f; val q = w * p.regionHeight / p.regionWidth; kit.draw(p, x - w * .30f + sin(time * 1.7f) * .3f, run.hills.y(max(run.hills.xs[0], x)) + 3.6f + sin(time * 2.3f) * .4f, w, q, sin(time * 3f) * 3f)
    }
    /** Close behind, the glass freezes from the left. */
    private fun frost() { val near = ((13f - run.lead) / 10f).coerceIn(0f, 1f); if (near <= 0f) return; val h = 10f * tallness; for (i in 0..8) { val s = 3.4f * near + sin(time * 3f + i) * .15f; kit.draw(kit.puff[i % 4], -.6f, h * (i + .5f) / 9, s, s * 1.3f, i * 71f, Ink.FROST, .5f * near) } }

    private fun hud() {
        val y = top - .75f; val name = Words.lands[run.land % LANDS]; val hop = 1f + max(0f, 1 - leap * 1.4f) * .45f
        kit.write(Words.size(shown.toLong()), 5f, y - .55f, 1.15f * hop, px, Ink.PAPER, shade = Ink.NIGHT)
        kit.draw(kit.picture("leaf"), .75f, y - .2f, .62f, .62f); kit.write("${run.leaves}", 1.2f, y - .2f, .5f, px, Ink.PAPER, Align.left, shade = Ink.NIGHT)
        // How much is missing until it has outgrown this land.
        val gy = y - 1.5f; val part = if (run.land > 0 && leap < 1f) 1 - leap else ((run.r - Rules.SMALL) / (Rules.BIG - Rules.SMALL)).coerceIn(0f, 1f); kit.plate(3.1f, gy - .15f, 3.8f, .30f, .14f, Ink.NIGHT, .55f); if (part > .05f) kit.plate(3.16f, gy - .10f, 3.68f * part, .20f, .09f, Ink.MUSTARD)
        kit.draw(kit.picture("acorn"), 3.16f + 3.68f * part, gy, .62f, .62f, turn * 10f); kit.write("${Words.lands[(run.land + 1) % LANDS]}까지", 5f, gy - .58f, .42f, px, Ink.PAPER, big = false, shade = Ink.NIGHT)
        // Winter looks in from the side before it is there: the nearer, the larger.
        val near = ((27f - run.lead) / 20f).coerceIn(0f, 1f); if (near > 0f && gx(run.winter) < .4f) { val wp = kit.picture("wind"); val ws = 1.6f + near * 2.6f; kit.draw(wp, -ws * .5f + near * ws * .62f + sin(time * 14f) * .05f * near, 5f * tallness + 1.2f, ws, ws * wp.regionHeight / wp.regionWidth, sin(time * 3f) * 4f) }
        // How warm it is, and how many broke one after another: under the ground, where the thumb is.
        val hot = run.blaze > 0f; val hy = 5.75f; if (warm > .02f) { kit.plate(2.3f, hy - .24f, 5.4f, .48f, .23f, Ink.NIGHT, .62f); if (warm > .08f) kit.plate(2.38f, hy - .16f, 5.24f * warm, .32f, .15f, if (hot) (if (sin(time * 20f) > 0f) Ink.PAPER else Ink.MUSTARD) else Ink.RUST) }
        if (gone > 0f) { val n = "$rows"; val big = (.95f + min(.6f, rows * .008f)) * (1 + rowed * .28f); kit.write(n, 5f, hy + .95f, big, px, if (rows >= 50) Ink.MUSTARD else Ink.PAPER, alpha = min(1f, gone * 2f), shade = Ink.NIGHT); kit.write("연속", 5f + n.length * big * .30f + .55f, hy + .78f, .36f, px, Ink.PAPER, big = false, alpha = min(1f, gone * 2f), shade = Ink.NIGHT) }
        if (leap < 1f && run.land > 0) { val a = min(1f, (1 - leap) * 4f); kit.write(name, 5f, 10f * tallness * .60f, 1.5f, px, Ink.PAPER, alpha = a, shade = Ink.NIGHT) }
        if (!hinting) found.firstOrNull()?.let { val a = min(1f, min(it.age * 6f, (1.5f - it.age) * 5f)); val fy = 2.1f - (1 - a) * 1.4f; kit.draw(kit.picture("bar"), 5f, fy, 5.6f, 1.5f, 0f, Ink.CREAM, a); val p = kit.picture(it.name); val s = min(1.1f / p.regionWidth, 1.1f / p.regionHeight); kit.draw(p, 3.1f, fy, p.regionWidth * s, p.regionHeight * s, 0f, Color.WHITE, a); kit.write(it.title, 5.5f, fy + .2f, .5f, px, Ink.DARK, alpha = a, within = 3.4f); kit.write(it.word, 5.5f, fy - .35f, .32f, px, Ink.RUST, big = false, alpha = a, within = 3.6f) }
        if (hinting) hint()
    }
    private val hinting get() = !taught && run.land == 0 && !run.lost && (run.time < 10f || run.time in 13f..18f)
    private fun hint() {
        val s = when { run.time < 5f -> "내리막에서 누르고 있으면 빨라져요"; run.time < 10f -> "오르막에서 떼면 튀어 올라요"; else -> "깃발이 꽂힌 것은 아직 커서 부딪혀요" }
        kit.plate(1f, 3.75f, 8f, 1.05f, .3f, Ink.NIGHT, .82f); kit.write(s, 5f, 4.27f, .48f, px, Ink.PAPER, big = false, within = 7.4f)
        if (run.time < 10f) { val on = run.time < 5f; kit.draw(kit.disc, 5f, 2.3f, if (on) 1.5f else 1.9f, if (on) 1.5f else 1.9f, 0f, Ink.PAPER, if (on) .9f else .35f); kit.draw(kit.disc, 5f, 2.3f, 1f, 1f, 0f, Ink.RUST, if (on) 1f else .4f) }
    }
    private companion object { val CORNERS = arrayOf(-1f to -1f, -1f to 1f, 1f to 1f, 1f to -1f) }
}
