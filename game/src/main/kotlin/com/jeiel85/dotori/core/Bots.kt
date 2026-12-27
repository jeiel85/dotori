package com.jeiel85.dotori.core

import kotlin.random.Random

/** Plays by itself, to see how hard the game is and whether the thumb matters. */
enum class Bot { /** Never touches the screen. */ IDLE, /** Presses and lets go as it likes. */ MASH, /** Presses downhill and lets go uphill, a little late and not always. */ CASUAL, /** Looks where it would land, and hops over what is too large. */ SKILLED }

class Thumb(val bot: Bot, private val rng: Random) {
    private var wait = 0f; private var lazy = 0f; private var wish = false
    fun step(run: Run, dt: Float) {
        wait -= dt; lazy -= dt
        when (bot) {
            Bot.IDLE -> Unit
            Bot.MASH -> if (wait <= 0f) { wait = .15f + rng.nextFloat() * .7f; if (run.down) run.release() else run.press() }
            Bot.CASUAL -> { if (lazy <= -2.5f) lazy = if (rng.nextInt(5) == 0) .8f else 0f; val s = run.hills.slope(run.x + run.vx * .05f); val want = if (lazy > 0f) false else s < -.12f; if (want != wish) { wish = want; wait = .10f + rng.nextFloat() * .14f }; if (wait <= 0f && wish != run.down) { if (wish) run.press() else run.release() } }
            Bot.SKILLED -> {
                if (wait > 0f) return; wait = .05f; val h = run.hills
                val want = if (run.ground) {
                    // Rolling: heavy downhill; let go a little before the top, or before something that is too large.
                    val big = run.things.firstOrNull { !it.gone && it.size > run.might && it.x > run.x && it.x < run.x + 2.2f + run.vx * .22f }; val s = h.slope(run.x + run.vx * .10f); if (big != null && run.down && run.charge > .1f) false else if (big != null && !run.down) true else s < .05f
                } else {
                    // Flying: heavy if that would bring it down onto a slope that falls, not onto one that climbs, and not onto something too large.
                    var x = run.x; var y = run.y; var vy = run.vy; var t = 0f; while (t < 2f && y > h.y(x)) { vy -= (Rules.FALL + Rules.HEAVY) * .02f; x += run.vx * .02f; y += vy * .02f; t += .02f }
                    h.slope(x) < -.2f && run.things.none { !it.gone && it.size > run.might && kotlin.math.abs(it.x - x) < 1.5f + it.size }
                }
                if (want != run.down) { if (want) run.press() else run.release() }
            }
        }
    }
}
class Played(val land: Int, val size: Long, val seconds: Float, val crushed: Int, val leaves: Int, val blazes: Int, val bumps: Int, val clean: Int, val landings: Int, val speed: Float, val riders: Int, val row: Int, val lands: List<Float>)
fun play(bot: Bot, seed: Int, most: Float = 1500f): Played {
    val run = Run(seed); val thumb = Thumb(bot, Random(seed)); var way = 0f; var blazes = 0; var bumps = 0; var clean = 0; var landings = 0; var riders = 0; val lands = ArrayList<Float>(); var since = 0f
    while (!run.lost && run.time < most) {
        thumb.step(run, Rules.STEP); run.step(); way += run.vx * Rules.STEP
        for (e in run.events) when (e) { is Event.Blaze -> blazes++; is Event.Bump -> bumps++; is Event.Land -> { landings++; if (e.clean) clean++ }; is Event.Aboard -> riders++; is Event.Grown -> { lands += run.time - since; since = run.time }; else -> Unit }
        run.events.clear()
    }
    return Played(run.land, run.top, run.time, run.crushed, run.leaves, blazes, bumps, clean, landings, way / run.time, riders, run.bestRow, lands)
}
fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 30
    for (bot in Bot.entries) {
        val all = (1..runs).toList().parallelStream().map { play(bot, it * 7919) }.toList(); val s = all.map { it.land }.sorted(); val t = all.map { it.seconds }.sorted()
        fun avg(f: (Played) -> Number) = all.map { f(it).toDouble() }.average()
        val per = (0..6).map { k -> all.mapNotNull { it.lands.getOrNull(k) }.let { if (it.isEmpty()) "-" else "%.0f".format(it.average()) } }
        println("%-8s lands %d %d %d best %d | seconds %.0f %.0f %.0f | speed %.1f | broken/s %.1f, row %.0f | clean %.0f%% of %.0f | ablaze/min %.1f | knocks/min %.1f | leaves/min %.0f | riders/min %.1f | seconds a land %s".format(bot, s[s.size / 4], s[s.size / 2], s[s.size * 3 / 4], s.last(), t[t.size / 4], t[t.size / 2], t[t.size * 3 / 4], avg { it.speed }, avg { it.crushed / it.seconds }, avg { it.row }, avg { it.clean * 100f / maxOf(1, it.landings) }, avg { it.landings }, avg { it.blazes * 60 / it.seconds }, avg { it.bumps * 60 / it.seconds }, avg { it.leaves * 60 / it.seconds }, avg { it.riders * 60 / it.seconds }, per))
    }
}
