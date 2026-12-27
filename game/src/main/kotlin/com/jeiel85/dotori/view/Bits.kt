package com.jeiel85.dotori.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import kotlin.math.max
import kotlin.random.Random

/** Pieces of broken things, leaves, snow, sparks, dust and words: what flies about and is gone. Everything is in the lengths of the world. */
class Bits(private val kit: Kit) {
    private class Bit(val p: TextureRegion, var x: Float, var y: Float, var vx: Float, var vy: Float, var size: Float, val life: Float, val color: Color, var turn: Float, val spin: Float, val pull: Float, val drag: Float, val grow: Float, val inked: Boolean, val long: Boolean) { var age = 0f }
    private class Word(val s: String, val x: Float, var y: Float, val high: Float, val color: Color, val life: Float) { var age = 0f }
    private val bits = ArrayList<Bit>()
    private val words = ArrayList<Word>()
    private val r = Random(1)
    private fun way(from: Float, to: Float) = from + r.nextFloat() * (to - from)
    private fun put(b: Bit) { if (bits.size < 800) bits += b }

    /** A thing in pieces: its own picture, cut up. `w` is how wide it stood; it is hit by something that moves at (vx, vy). */
    fun pieces(p: TextureRegion, x: Float, y: Float, w: Float, vx: Float, vy: Float, across: Int, down: Int) {
        val h = w * p.regionHeight / p.regionWidth; val pw = p.regionWidth / across; val ph = p.regionHeight / down
        for (i in 0 until across) for (k in 0 until down) {
            val cx = x + ((i + .5f) / across - .5f) * w; val cy = y + (1 - (k + .5f) / down) * h
            put(Bit(TextureRegion(p, i * pw, k * ph, pw, ph), cx, cy, vx * way(.5f, 1.25f) + (cx - x) * 5f, vy * .4f + way(3f, 11f), w / across, way(.6f, 1.1f), Color.WHITE, 0f, way(-420f, 420f), -26f, .4f, 0f, false, false))
        }
    }
    /** Chips and sparks that fly and fall. */
    fun chips(x: Float, y: Float, count: Int, force: Float, color: Color, size: Float = 1f, along: Float = 0f) = repeat(count) {
        val a = way(0f, 360f); val v = force * way(.3f, 1f); put(Bit(kit.shard[r.nextInt(5)], x + way(-.2f, .2f), y + way(-.2f, .2f), MathUtils.cosDeg(a) * v + along, MathUtils.sinDeg(a) * v + force * .45f, size * way(.12f, .34f), way(.35f, .8f), color, way(0f, 360f), way(-500f, 500f), -28f, .3f, -.5f, true, false))
    }
    fun dust(x: Float, y: Float, count: Int, force: Float, color: Color, size: Float = 1f) = repeat(count) {
        val a = way(20f, 160f); val v = force * way(.2f, 1f); put(Bit(kit.puff[r.nextInt(4)], x, y, MathUtils.cosDeg(a) * v, MathUtils.sinDeg(a) * v * .6f, size * way(.4f, .9f), way(.3f, .7f), color, way(0f, 360f), way(-60f, 60f), 1f, 3f, .9f, false, false))
    }
    fun flame(x: Float, y: Float, vx: Float, vy: Float, size: Float) { put(Bit(kit.puff[r.nextInt(4)], x + way(-.2f, .2f), y + way(-.2f, .2f), vx * .35f + way(-1f, 1f), vy * .3f + way(1f, 4f), size * way(.5f, 1.1f), way(.2f, .45f), if (r.nextInt(3) == 0) Ink.PAPER else if (r.nextInt(2) == 0) Ink.MUSTARD else Ink.RUST, way(0f, 360f), way(-200f, 200f), 2f, 1f, -.7f, false, false)) }
    fun snow(x: Float, y: Float, size: Float) { put(Bit(kit.disc, x, y, way(2f, 11f), way(-3f, 3f), size * way(.1f, .32f), way(.5f, 1.2f), Ink.PAPER, 0f, 0f, -2f, .6f, 0f, false, false)) }
    /** Everything is seen from further away now, as from (x, y). */
    fun shrink(x: Float, y: Float, f: Float) { for (b in bits) { b.x = x + (b.x - x) * f; b.y = y + (b.y - y) * f; b.vx *= f; b.vy *= f; b.size *= f }; words.clear() }
    /** (A word never lands on another: it goes above.) */
    fun word(s: String, x: Float, y: Float, high: Float, color: Color, life: Float = 1f) {
        val at = x; var up = y
        repeat(6) { val o = words.firstOrNull { kotlin.math.abs(it.x - at) < 3f && kotlin.math.abs(it.y - up) < (it.high + high) * .55f } ?: return@repeat; up = o.y + (o.high + high) * .56f }
        words += Word(s, at, up, high, color, life)
    }
    fun clear() { bits.clear(); words.clear() }

    fun step(dt: Float) {
        bits.removeAll { b -> b.age += dt; val k = max(0f, 1 - b.drag * dt); b.vx *= k; b.vy = b.vy * k + b.pull * dt; b.x += b.vx * dt; b.y += b.vy * dt; b.turn += b.spin * dt; b.age >= b.life }
        words.removeAll { it.age += dt; it.y += dt * 1.5f * (1 - it.age / it.life); it.age >= it.life }
    }
    fun draw() {
        for (b in bits) {
            val t = b.age / b.life; val s = b.size * (1 + b.grow * t); val a = if (b.inked) 1f else ((1 - t) * 2.4f).coerceAtMost(1f); val h = s * b.p.regionHeight / b.p.regionWidth
            if (b.long) { val v = kotlin.math.hypot(b.vx, b.vy); val l = s * (1 + v * .06f); val w = s * (1 - t * .6f); val d = MathUtils.atan2(b.vy, b.vx) * MathUtils.radiansToDegrees; kit.draw(b.p, b.x + .03f, b.y - .05f, l * 1.25f, w * 1.3f, d, Ink.NIGHT, .75f); kit.draw(b.p, b.x, b.y, l, w, d, b.color, a) }
            else kit.draw(b.p, b.x, b.y, s, h, b.turn, b.color, a)
        }
    }
    fun words(px: Float) {
        for (w in words) {
            val t = w.age / w.life; val pop = if (t < .12f) .5f + t / .12f * .75f else if (t < .22f) 1.25f - (t - .12f) * 2.5f else 1f
            kit.write(w.s, w.x, w.y, w.high * pop, px, w.color, alpha = (1 - t).coerceAtMost(.3f) / .3f, shade = Ink.NIGHT)
        }
    }
}
