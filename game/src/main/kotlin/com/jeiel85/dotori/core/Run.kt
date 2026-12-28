package com.jeiel85.dotori.core

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** Who jumps aboard, and what it is good for while it rides along. */
enum class Rider {
    /** Leaves come flying from afar. */ OWL, /** Things a third too large break as well. */ BOAR, /** A bad landing costs no speed. */ FROG, /** Knocks take nothing off the acorn. */ HEDGEHOG, /** Clean landings push twice as hard. */ RABBIT,
    /** The acorn grows faster. */ BEAVER, /** It falls slowly unless the thumb is down. */ SWALLOW, /** A heavy landing breaks everything around. */ BEAR, /** It is ablaze half as soon again. */ FOX
}

/** Something on the ground: which of the land's six, at x, `size` as in Rules.SIZES. `land` says whose picture it has. */
class Thing(var x: Float, var size: Float, val kind: Int, val land: Int) { var gone = false }
/** A golden leaf in the air, or (rider >= 0) somebody waiting. */
class Prize(var x: Float, var y: Float, val rider: Int) { var gone = false }

sealed class Event {
    class Crush(val x: Float, val y: Float, val size: Float, val kind: Int, val land: Int, val n: Int) : Event(); class Bump(val x: Float, val y: Float, val fell: Int) : Event()
    class Leaf(val x: Float, val y: Float, val n: Int) : Event(); class Aboard(val rider: Int, val left: Int) : Event()
    class Land(val x: Float, val y: Float, val force: Float, val clean: Boolean, val streak: Int) : Event(); class Hop(val power: Float) : Event(); class Pound(val x: Float, val y: Float) : Event()
    object Blaze : Event(); object Cool : Event(); class Grown(val land: Int) : Event(); object Lost : Event()
}

/** A run: rolling on until winter has come. */
class Run(val seed: Int, private val gear: IntArray = IntArray(Gear.entries.size), first: Int = -1) {
    private var rng = Random(seed)
    var hills = Hills(); private set
    val things = ArrayList<Thing>(); val prizes = ArrayList<Prize>()
    /** Where it touches (or would touch) the ground, and how it moves. */
    var x = 0f; private set
    var y = 0f; private set
    var vx = 9f; private set
    var vy = 0f; private set
    var r = Rules.SMALL; private set
    var land = 0; private set
    /** How far it has come in this land, and in all (in lengths of the time). */
    var far = 0f; private set
    var time = 0f; private set
    var ground = true; private set
    var air = 0f; private set
    /** The thumb. */
    var down = false; private set
    var charge = 0f; private set
    var winter = -Rules.LEAD; private set
    var streak = 0; private set
    /** How warm it is (1: it catches fire), and how long it is still ablaze. */
    var heat = 0f; private set
    var blaze = 0f; private set
    var leaves = 0; private set
    var crushed = 0; private set
    /** Things broken one after another, without a second between. */
    var row = 0; private set
    private var link = 0f
    var bestRow = 0; private set
    var bestStreak = 0; private set
    val riders = ArrayList<Int>()
    /** Every kind of thing broken in this run: land * 6 + kind. */
    val seen = LinkedHashSet<Int>()
    var lost = false; private set
    var top = 0L; private set
    private var numb = 0f; private var nextRider = 60f; private var revived = false; private var thaw = 0f
    val events = ArrayList<Event>()
    val size get() = Rules.size(land, r)
    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(who: Rider) = who.ordinal in riders
    /** What it can break now. */
    val might get() = if (blaze > 0f) 99f else r * if (has(Rider.BOAR)) 1.36f else 1.03f
    val lead get() = x - winter

    init {
        hills.add(-40f, 7f); hills.add(-14f, 3.2f); hills.add(-2f, 4.2f); hills.add(9f, 0f)
        r += .05f * this[Gear.HEADSTART]; if (first >= 0) riders += first; winter -= 3f * this[Gear.COAT]; y = hills.y(0f); top = size; ahead()
    }

    /** Makes the way ahead: hills, things on them, leaves over them. */
    private fun ahead() {
        while (hills.end < x + 75f) {
            val n = hills.size; val x0 = hills.end; hills.grow(land, far + (x0 - x), rng); val x1 = hills.end; val falls = hills.ys[n] < hills.ys[n - 1]
            if (x0 < x + 9f) continue
            stand(x0, x1)
            // Golden leaves hang along the way that a good leap takes from the top; sometimes low, along the slope.
            if (falls && rng.nextInt(3) > 0) { val v = 12f + rng.nextFloat() * 5f; val up = 3f + rng.nextFloat() * 4f; for (k in 1..5) { val t = k * .13f + .1f; val lx = x0 + v * t; prizes += Prize(lx, max(hills.y(min(lx, x1)) + 1.4f, hills.ys[n - 1] + 1.6f + up * t - 11f * t * t), -1) } }
            nextRider -= x1 - x0
            if (falls && nextRider <= 0f) { nextRider = Rules.RIDERS * (.8f + rng.nextFloat() * .5f); val free = Rider.entries.map { it.ordinal }.filter { it !in riders }; prizes += Prize(x0, hills.ys[n - 1] + 1f + rng.nextFloat() * 2.2f, free[rng.nextInt(free.size)]) }
        }
        hills.trim(x - 45f); things.removeAll { it.gone || it.x < x - 30f }; prizes.removeAll { it.gone || it.x < x - 30f }
    }
    /** Puts things on a stretch of the way. */
    private fun stand(x0: Float, x1: Float) {
        // (By the time it gets there it is a little larger than now.)
        val soon = r * 1.04f; val can = Rules.SIZES.count { it * 1.06f <= soon }.coerceIn(1, THINGS - 1); val w = x1 - x0; val a = rng.nextFloat(); val guarded = Rules.GUARDED + .02f * min(land, 6)
        fun put(x: Float, kind: Int) { things += Thing(x, Rules.SIZES[kind] * (.94f + rng.nextFloat() * .12f), kind, land % LANDS) }
        when {
            a < Rules.ROWS -> { val k = max(0, can - 1 - rng.nextInt(2)); val gap = Rules.SIZES[k] * 1.25f + .25f; val n = min(4 + rng.nextInt(4), ((w - 1f) / gap).toInt()); val at = x0 + .5f + rng.nextFloat() * (w - 1f - n * gap).coerceAtLeast(0f); repeat(n) { put(at + it * gap, k) } }
            a < Rules.ROWS + Rules.MIXED -> { var at = x0 + rng.nextFloat() * 2f; while (at < x1 - .8f) { val k = rng.nextInt(can); put(at, k); at += Rules.SIZES[k] * 1.6f + .8f + rng.nextFloat() * 2f } }
            a < Rules.ROWS + Rules.MIXED + guarded -> { val at = x0 + w * (.25f + rng.nextFloat() * .5f); val k = min(THINGS - 1, can + rng.nextInt(2)); put(at, k); for (s in intArrayOf(-1, 1)) repeat(2) { val sx = at + s * (Rules.SIZES[k] + .9f + it * 1f); if (sx > x0 && sx < x1) put(sx, 0) } }
        }
    }

    fun press() { if (!lost) { down = true; charge = 0f } }
    fun release() {
        if (!down) return; down = false; if (!ground || lost) return
        val s = hills.slope(x); val n = sqrt(1 + s * s); val p = Rules.HOP + Rules.HOPS * min(1f, charge / Rules.CHARGE); vx += -s / n * p * .5f; vy += p / n; vx = max(vx, Rules.MIN * .7f); ground = false; air = 0f; y += .02f; events += Event.Hop(p)
    }

    fun step(dt: Float = Rules.STEP) {
        if (lost) return
        time += dt; numb = max(0f, numb - dt); link -= dt; if (link <= 0f) row = 0; if (down) charge += dt
        if (blaze > 0f) { blaze -= dt; if (blaze <= 0f) { blaze = 0f; heat = 0f; events += Event.Cool } }
        val soft = if (has(Rider.SWALLOW) && !down && vy < 0f && !ground) .5f else 1f
        vy -= (Rules.FALL * soft * (1 - .06f * this[Gear.WINGS]) + if (down) Rules.HEAVY else 0f) * dt
        val ox = x; x += vx * dt; y += vy * dt; far += x - ox
        val h = hills.y(x)
        if (y <= h) touch(h, dt) else { if (ground) { ground = false; air = 0f }; air += dt }
        val most = (Rules.MAX + if (blaze > 0f) 5f else 0f) * 1f; val v = hypot(vx, vy); if (v > most && ground) { val k = 1 - min(1f, (v - most) * .06f) * dt * 20; vx *= k; vy *= k }
        meet(); chase(dt)
        if (r >= Rules.BIG) grown()
        top = max(top, size); ahead()
    }
    private fun touch(h: Float, dt: Float) {
        val s = hills.slope(x); val n = sqrt(1 + s * s); val along = (vx + vy * s) / n; val into = (vx * s - vy) / n; val v = hypot(vx, vy); y = h; var now = along
        if (!ground && air > Rules.FLIGHT) {
            val off = abs(atan2(vy, vx) - atan(s)); val clean = s < -.12f && off < Rules.CLEAN
            if (clean) { now = v + Rules.KICK * (if (has(Rider.RABBIT)) 2f else 1f); streak++; bestStreak = max(bestStreak, streak) } else { if (has(Rider.FROG)) now = max(along, v * .92f); if (s > .1f) { streak = 0; heat = max(0f, heat - Rules.DAMP) } }
            events += Event.Land(x, y, into, clean, streak)
            if (clean) { if (blaze > 0f) blaze = min(blaze + Rules.LONGER, burns) else warm(Rules.WARM) }
            if (has(Rider.BEAR) && into > 9f) { events += Event.Pound(x, y); for (t in things) if (!t.gone && abs(t.x - x) < 5f && t.size < r * 2.2f) crush(t) }
        }
        ground = true; air = 0f; now -= now * Rules.ROLL * dt; if (now < Rules.MIN) now = min(Rules.MIN, max(now, Rules.CRAWL) + Rules.PUSH * dt * 3); vx = now / n; vy = now * s / n
    }
    private val burns get() = Rules.BLAZE + this[Gear.EMBER] * .6f
    private fun warm(by: Float) { if (blaze > 0f) return; heat += by * if (has(Rider.FOX)) 1.5f else 1f; if (heat >= 1f) { heat = 1f; blaze = burns; events += Event.Blaze } }
    private fun meet() {
        for (t in things) {
            if (t.gone || t.x > x + r + t.size + 1f || t.x < x - r - t.size - 1f) continue
            // (The acorn is a ball of r standing on (x, y); a thing is a post of its size, broad at the foot.)
            val ty = hills.y(t.x); val cx = x; val cy = y + r; val nx = cx.coerceIn(t.x - t.size * .5f, t.x + t.size * .5f); val ny = cy.coerceIn(ty, ty + t.size * 1.5f); if (hypot(cx - nx, cy - ny) > r * .92f) continue
            if (t.size <= might) crush(t) else if (numb <= 0f) bump(t)
        }
        val pull = if (has(Rider.OWL)) 5f else 0f
        for (p in prizes) {
            if (p.gone) continue; val d = hypot(p.x - x, p.y - (y + r)); val reach = r + if (p.rider >= 0) 1.5f else .75f
            if (p.rider < 0 && pull > 0f && d < pull) { p.x += (x - p.x) * .10f; p.y += (y + r - p.y) * .10f }
            if (d > reach) continue
            p.gone = true; if (p.rider < 0) { leaves += 1 + if (rng.nextFloat() < .15f * this[Gear.BASKET]) 1 else 0; events += Event.Leaf(p.x, p.y, leaves) } else { val left = if (riders.size >= Rules.SEATS) riders.removeAt(0) else -1; riders += p.rider; events += Event.Aboard(p.rider, left) }
        }
    }
    private fun crush(t: Thing) {
        t.gone = true; crushed++; row++; link = 1.1f; bestRow = max(bestRow, row); seen += t.land * THINGS + t.kind
        r += Rules.GROWTH * t.size * t.size / r * (if (has(Rider.BEAVER)) 1.4f else 1f) * (if (blaze > 0f) 1.5f else 1f) + .0012f; events += Event.Crush(t.x, hills.y(t.x), t.size, t.kind, t.land, row); warm(Rules.WARMTH)
    }
    private fun bump(t: Thing) {
        numb = 1.1f; t.gone = true; streak = 0; row = 0; vx *= .42f; vy = 7.5f; y += .05f; ground = false; air = 0f
        // Whoever has jumped on last falls off instead of a piece of the acorn.
        val fell = if (riders.isNotEmpty()) riders.removeAt(riders.size - 1) else -1; if (fell < 0 && !has(Rider.HEDGEHOG)) r = max(Rules.LEAST, r - .13f); events += Event.Bump(t.x, hills.y(t.x) + t.size * .7f, fell)
    }
    private fun chase(dt: Float) {
        thaw = max(0f, thaw - dt); if (thaw <= 0f) winter += (Rules.WINTER + Rules.COLDER * land + Rules.LATER * time * (1 - .06f * this[Gear.COAT])).coerceAtMost(Rules.COLDEST) * dt
        winter = max(winter, x - Rules.LAG); if (winter > x - r * .5f) { lost = true; events += Event.Lost }
    }
    /** It has outgrown the land: it leaps, and everything is seen from further away. */
    private fun grown() {
        val f = Rules.SHRINK; land++; far = 0f; hills.shrink(x, y, f, 9f); for (t in things) { t.x = x + (t.x - x) * f; t.size *= f }; for (p in prizes) { p.x = x + (p.x - x) * f; p.y = y + (p.y - y) * f }
        things.removeAll { it.x > x + 9f }; prizes.removeAll { it.x > x + 9f || it.rider >= 0 }; r = Rules.SMALL; winter = x - min(Rules.LAG, (x - winter) * f + 20f + this[Gear.COAT] * 2f); vx = 15f; vy = 17f; ground = false; air = 0f; y += .05f; numb = 1.2f; events += Event.Grown(land)
    }
    val canRevive get() = lost && !revived
    /** The run as it stands, as one line: what is left of it when the system closes the game. The land around the acorn, everything on it, and how it moves; a thumb that is down is not in it. */
    val line: String get() = (listOf(1, seed, land, if (ground) 1 else 0, streak, leaves, crushed, bestRow, bestStreak, if (lost) 1 else 0, if (revived) 1 else 0, top) + listOf(x, y, vx, vy, r, far, time, air, winter, heat, blaze, numb, nextRider, thaw) + listOf(gear.joinToString(","), riders.joinToString(","), seen.joinToString(","),
        (0 until hills.size).joinToString("/") { "${hills.xs[it]},${hills.ys[it]}" }, things.filter { !it.gone }.joinToString("/") { "${it.x},${it.size},${it.kind},${it.land}" }, prizes.filter { !it.gone }.joinToString("/") { "${it.x},${it.y},${it.rider}" })).joinToString(";")
    /** Going on after the end: winter is thrown back, and the acorn takes off ablaze. */
    fun revive() { check(canRevive); revived = true; lost = false; winter = x - 36f; thaw = 1.5f; vx = 16f; vy = 9f; ground = false; air = 0f; y += .05f; heat = 1f; blaze = burns; numb = 1f; down = false; events += Event.Blaze }

    companion object {
        /** The run that wrote this line; null where the line makes no sense. */
        fun read(line: String): Run? {
            val p = line.split(";"); if (p.size != 32 || p[0] != "1") return null
            fun numbers(l: List<String>): List<Int>? { return l.map { it.toIntOrNull() ?: return null } }
            fun decimals(l: List<String>): List<Float>? { return l.map { it.toFloatOrNull()?.takeIf { v -> v.isFinite() } ?: return null } }
            fun list(s: String) = numbers(if (s.isEmpty()) emptyList() else s.split(","))
            fun rows(s: String, wide: Int): List<List<Float>>? { return (if (s.isEmpty()) emptyList() else s.split("/")).map { t -> decimals(t.split(","))?.takeIf { it.size == wide } ?: return null } }
            val n = numbers(p.subList(1, 11)) ?: return null; val top = p[11].toLongOrNull() ?: return null; val f = decimals(p.subList(12, 26)) ?: return null; if (n.drop(1).any { it < 0 } || n[1] > 999 || n[2] > 1 || n[8] > 1 || n[9] > 1 || top < 0) return null
            val gear = list(p[26]) ?: return null; val riders = list(p[27]) ?: return null; val seen = list(p[28]) ?: return null; if (gear.size != Gear.entries.size || Gear.entries.any { gear[it.ordinal] !in 0..it.most } || riders.size > Rules.SEATS || riders.any { it !in Rider.entries.indices } || seen.any { it !in 0 until LANDS * THINGS }) return null
            val hills = rows(p[29], 2) ?: return null; val things = rows(p[30], 4) ?: return null; val prizes = rows(p[31], 3) ?: return null
            // (The ground has to go on from left to right, and to be there under the acorn.)
            if (hills.size !in 3..400 || hills.zipWithNext().any { (a, b) -> b[0] <= a[0] } || f[0] < hills.first()[0] || f[0] >= hills.last()[0] || f[4] !in Rules.LEAST * .9f..Rules.BIG * 1.5f || things.size > 900 || prizes.size > 900) return null
            if (things.any { it[1] <= 0f || it[2].toInt() !in 0 until THINGS || it[3].toInt() !in 0 until LANDS } || prizes.any { it[2].toInt() !in -1..Rider.entries.lastIndex } || n[8] == 0 && f[8] >= f[0]) return null
            // (Dice of its own from here on, the same every time this line is read.)
            val r = Run(n[0], gear.toIntArray()); r.rng = Random(line.hashCode()); r.land = n[1]; r.ground = n[2] == 1; r.streak = n[3]; r.leaves = n[4]; r.crushed = n[5]; r.bestRow = n[6]; r.bestStreak = n[7]; r.lost = n[8] == 1; r.revived = n[9] == 1; r.top = top
            r.x = f[0]; r.y = f[1]; r.vx = f[2]; r.vy = f[3]; r.r = f[4]; r.far = f[5]; r.time = f[6]; r.air = f[7]; r.winter = f[8]; r.heat = f[9]; r.blaze = f[10]; r.numb = f[11]; r.nextRider = f[12]; r.thaw = f[13]
            r.riders.clear(); r.riders += riders; r.seen.clear(); r.seen += seen; r.hills = Hills().also { h -> for (q in hills) h.add(q[0], q[1]) }
            r.things.clear(); for (t in things) r.things += Thing(t[0], t[1], t[2].toInt(), t[3].toInt()); r.prizes.clear(); for (q in prizes) r.prizes += Prize(q[0], q[1], q[2].toInt()); r.events.clear(); return r
        }
    }
}
