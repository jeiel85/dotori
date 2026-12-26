package com.jeiel85.dotori.core

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Lengths are in metres, times in seconds; the run goes in ticks. The ground is at height 0. */
const val TICKS = 120
const val G = 34f
/** How fast the squirrel leaves the ground, and how fast it goes up again when it jumps once more in the air. */
const val JUMP = 15f
const val AGAIN = 11.5f
/** A jump asked for this long before landing is made on landing. */
const val BUFFER = .12f
/** How fast it runs at first, how much faster with every second, and its fastest. */
const val SLOW = 6.5f
const val QUICKER = .03f
const val FAST = 9f
/** The squirrel is so wide and high; what it runs into is taken a little smaller than it looks, on every side. */
const val WIDE = 1.1f
const val HIGH = 1.1f
const val SPARE = .12f
/** It can bump into things so many times; after a bump nothing hurts it for a while. */
const val LIVES = 3
const val SAFE = 1.4f
/** How near an acorn's middle has to be to the squirrel to be picked up. */
const val REACH = .35f
/** A jump from the ground and back takes this long, and goes this high. */
const val AIR = 2 * JUMP / G
const val TOP = JUMP * JUMP / (2 * G)

const val LOG = 0
const val STUMP = 1
/** How wide and how high a log and a stump are. */
val BROAD = floatArrayOf(1.7f, 1f)
val TALL = floatArrayOf(.8f, 1.45f)

/** What a tick did. */
const val LANDED = 1
const val NUT = 2
const val BUMP = 4
const val OVER = 8
const val JUMPED = 16

/** Something in the way: its kind and where its near side is. */
class Block(val kind: Int, val x: Float) { val end get() = x + BROAD[kind]; val top get() = TALL[kind]; val middle get() = x + BROAD[kind] / 2 }
/** An acorn in the air or near the ground. */
class Nut(val x: Float, val y: Float)

/** A run: the squirrel runs to the right by itself, ever a little faster, and jumps when told to. */
class Run(seed: Int) {
    private val rng = Random(seed)
    var time = 0f; private set
    /** How far the squirrel's back is from where it set out, and how high its feet are. */
    var far = 0f; private set
    var y = 0f; private set
    var vy = 0f; private set
    /** Jumps made since it last stood on the ground (two at most). */
    var jumps = 0; private set
    var lives = LIVES; private set
    /** How much longer nothing hurts it. */
    var safe = 0f; private set
    var nuts = 0; private set
    /** How much longer a jump that was asked for in the air is remembered. */
    private var wish = 0f
    /** The thing it is passing without being hurt: the one it bumped into, or one it came to while nothing hurt it. */
    private var through: Block? = null
    val over get() = lives == 0
    val grounded get() = y == 0f && vy <= 0f
    val speed get() = min(FAST, SLOW + QUICKER * time)
    val metres get() = far.toInt()
    val score get() = metres + nuts * 10
    /** What lies ahead (and a little behind), nearest first. */
    val blocks = ArrayList<Block>()
    val acorns = ArrayList<Nut>()
    /** Where the acorn last picked up was. */
    var gotX = 0f; private set
    var gotY = 0f; private set
    private var laid = 14f

    init { lay() }

    /** Lays the way some way ahead. After each thing a clear stretch long enough, at the speed the squirrel will have there, to come down from one jump, see the next thing and jump again. */
    private fun lay() {
        while (laid < far + 60f) {
            // (The speed there is not known exactly: the fastest it can have by then is.)
            val fast = min(FAST, speed + QUICKER * (laid - far) / SLOW)
            val kind = if (rng.nextInt(10) < 6) LOG else STUMP; val b = Block(kind, laid); blocks += b
            // Acorns: an arch over the thing, where a jump over its middle passes; or a row near the ground after it; or one high over it, for a second jump.
            when (rng.nextInt(5)) {
                0, 1 -> for (k in -1..1) acorns += Nut(b.middle + k * 1.1f, TOP + HIGH / 2 - k * k * .35f)
                2 -> for (k in 0..2) acorns += Nut(b.end + 2.4f + k * 1.1f, .6f)
                3 -> acorns += Nut(b.middle, TOP + HIGH + REACH + .65f)
            }
            laid = b.end + fast * (AIR + .3f + rng.nextFloat() * .9f)
        }
        // What is well behind is forgotten.
        while (blocks.isNotEmpty() && blocks[0].end < far - 6f) blocks.removeAt(0)
        while (acorns.isNotEmpty() && acorns[0].x < far - 6f) acorns.removeAt(0)
    }

    /**
     * A jump: from the ground, or once more in the air. Says whether it jumped.
     * Asked again right after taking off (while still rising faster than a second jump would), nothing: a doubled touch does not spend the second jump.
     * Asked with both jumps spent, it is remembered for a moment and made on landing.
     */
    fun jump(): Boolean {
        if (over) return false
        if (grounded) { vy = JUMP; jumps = 1; wish = 0f; return true }
        if (jumps < 2) { if (vy > AGAIN) return false; vy = AGAIN; jumps = 2; wish = 0f; return true }
        wish = BUFFER; return false
    }

    /** After the end: what is left of a jump, down to the ground. Nothing else moves. */
    fun settle(seconds: Float) { if (!over || y == 0f) return; vy -= G * seconds; y += vy * seconds; if (y <= 0f) { y = 0f; vy = 0f } }

    /**
     * What a careful runner would do now: a jump so that its highest point is over the middle of the next thing, and once more at the top for an acorn high up.
     * Says whether it jumped. (The page that shows how to play runs by it.)
     */
    fun steer(): Boolean {
        val b = blocks.first { it.end > far }
        if (grounded) return b.middle - (far + WIDE / 2) <= speed * AIR / 2 && jump()
        return jumps == 1 && vy <= 0f && acorns.any { it.y > TOP + HIGH + REACH && it.x > far - 1f && it.x < far + WIDE + 1f } && jump()
    }

    /** A tick. Says what happened, added up. */
    fun tick(): Int {
        if (over) return 0
        val dt = 1f / TICKS; var did = 0
        time += dt; far += speed * dt; if (safe > 0f) safe = max(0f, safe - dt)
        if (y > 0f || vy > 0f) {
            vy -= G * dt; y += vy * dt
            if (y <= 0f) { y = 0f; vy = 0f; jumps = 0; did = did or LANDED; if (wish > 0f) { vy = JUMP; jumps = 1; wish = 0f; did = did or JUMPED } }
        }
        if (wish > 0f) wish = max(0f, wish - dt)
        // Acorns touched are picked up.
        val each = acorns.iterator()
        while (each.hasNext()) { val n = each.next(); if (n.x > far - REACH && n.x < far + WIDE + REACH && n.y > y - REACH && n.y < y + HIGH + REACH) { each.remove(); nuts++; gotX = n.x; gotY = n.y; did = did or NUT } }
        // Something run into: a life less, and for a while nothing hurts. A thing it came to in that while does not hurt either, until it is past it:
        // the squirrel is not hurt in the middle of something it was let into.
        through?.let { if (it.end - SPARE <= far + SPARE) through = null }
        for (b in blocks) if (b.x + SPARE < far + WIDE - SPARE && b.end - SPARE > far + SPARE && y < b.top - SPARE) {
            if (safe > 0f) through = b
            else if (b !== through) { lives--; safe = SAFE; through = b; did = did or BUMP; if (over) did = did or OVER }
            break
        }
        lay()
        return did
    }
}

/** What is remembered between runs: the best score, the farthest run, the most acorns in a run, and the runs made. */
class Best(saved: String = "") {
    var most = 0; private set
    var farthest = 0; private set
    var nuts = 0; private set
    var runs = 0; private set

    init {
        val p = saved.split(";").map { it.toIntOrNull() }
        if (p.size == 5 && p[0] == 1 && p.all { it != null && it >= 0 } && p[1]!! <= 9_999_999 && p[2]!! <= p[1]!! && p[3]!! * 10 <= p[1]!! && (p[4]!! > 0 || p[1] == 0)) { most = p[1]!!; farthest = p[2]!!; nuts = p[3]!!; runs = p[4]!! }
    }

    /** Forgets everything. */
    fun wipe() { most = 0; farthest = 0; nuts = 0; runs = 0 }

    /** Writes a run down. Says whether it beat the best score that was there. */
    fun note(score: Int, metres: Int, acorns: Int): Boolean { val beat = runs > 0 && score > most; runs++; most = max(most, score); farthest = max(farthest, metres); nuts = max(nuts, acorns); return beat }

    val log get() = "1;$most;$farthest;$nuts;$runs"
}
