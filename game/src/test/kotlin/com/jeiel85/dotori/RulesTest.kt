package com.jeiel85.dotori

import com.jeiel85.dotori.core.Bot
import com.jeiel85.dotori.core.Event
import com.jeiel85.dotori.core.Gear
import com.jeiel85.dotori.core.Hills
import com.jeiel85.dotori.core.Rider
import com.jeiel85.dotori.core.Rules
import com.jeiel85.dotori.core.Run
import com.jeiel85.dotori.core.Thumb
import com.jeiel85.dotori.core.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class RulesTest {
    private fun roll(run: Run, seconds: Float, bot: Bot = Bot.SKILLED, seed: Int = 1, each: (Run) -> Unit = {}) { val t = Thumb(bot, Random(seed)); var s = 0f; while (s < seconds && !run.lost) { t.step(run, Rules.STEP); run.step(); s += Rules.STEP; each(run); run.events.clear() } }

    @Test fun theGroundIsWholeAndSmooth() {
        val h = Hills(); h.add(0f, 5f); h.add(10f, 0f); val r = Random(3); repeat(40) { h.grow(2, 100f, r) }
        var x = 0f; while (x < h.end - .1f) { assertTrue("a step at $x", abs(h.y(x + .02f) - h.y(x)) < .1f); assertEquals("the slope at $x", (h.y(x + .01f) - h.y(x - .01f).let { if (x == 0f) h.y(0f) else it }) / (if (x == 0f) .01f else .02f), h.slope(x), .08f); x += .37f }
    }
    @Test fun theAcornIsNeverUnderGroundNorStandsStill() { for (seed in 1..6) roll(Run(seed), 60f, if (seed % 2 == 0) Bot.MASH else Bot.SKILLED, seed) { assertTrue("under ground", it.y >= it.hills.y(it.x) - .001f); assertTrue("too slow: ${it.vx}", it.vx > 1f) } }
    @Test fun lettingGoHopsHigherTheLongerItWasHeld() {
        fun hop(held: Float): Float { val r = Run(5); repeat(60) { r.step() }; r.press(); val from = r.vy; repeat((held / Rules.STEP).toInt()) { r.step() }; r.events.clear(); r.release(); assertTrue(from.isFinite()); return (r.events.single() as Event.Hop).power }
        assertTrue(hop(.05f) < hop(.25f)); assertTrue(hop(.25f) < hop(.45f)); assertEquals("no more after the full charge", hop(.5f), hop(.7f), .01f)
    }
    @Test fun smallThingsBreakAndMakeItGrowLargeOnesKnockABitOff() {
        var grew = 0; var knocked = 0
        for (seed in 1..12) { val run = Run(seed); var before = run.r; var riders = 0; var land = 0; roll(run, 40f, Bot.CASUAL, seed) { r ->
            val crush = r.events.count { it is Event.Crush }; val bump = r.events.count { it is Event.Bump }; val aboard = r.events.any { it is Event.Aboard }
            if (r.land == land && bump == 0 && crush > 0) { assertTrue(r.r > before); grew++ }
            if (r.land == land && bump > 0 && crush == 0 && !aboard) { if (riders > 0) assertEquals("whoever fell off saved the acorn", before, r.r, .0001f) else { assertTrue("$before ${r.r}", r.r < before || r.r == Rules.LEAST); knocked++ } }
            before = r.r; riders = r.riders.size; land = r.land } }
        assertTrue("$grew $knocked", grew > 200 && knocked > 3)
    }
    @Test fun outgrowingALandMakesEverythingSmaller() {
        val run = Run(2); var seen = false; var size = 0L; roll(run, 90f, Bot.SKILLED) { r -> if (r.events.any { it is Event.Grown }) { seen = true; assertEquals(Rules.SMALL, r.r, .001f); assertTrue("the size goes on: $size ${r.size}", abs(r.size - size) < size / 20); assertTrue(r.vy > 10f); assertTrue(r.lead > 15f) }; size = r.size }
        assertTrue(seen)
    }
    @Test fun ablazeNothingStandsInTheWay() { var ablaze = 0; for (seed in 1..8) roll(Run(seed), 80f, Bot.SKILLED, seed) { r -> if (r.blaze > .05f) { ablaze++; assertFalse(r.events.any { it is Event.Bump }) } }; assertTrue(ablaze > 500) }
    @Test fun noMoreThanThreeRideAndNoneTwice() { for (seed in 1..8) roll(Run(seed), 120f, Bot.SKILLED, seed) { r -> assertTrue(r.riders.size <= Rules.SEATS); assertEquals(r.riders.size, r.riders.toSet().size) } }
    @Test fun winterCatchesWhoeverDoesNothing() { for (seed in 1..10) { val run = Run(seed); var t = 0f; while (!run.lost && t < 240f) { run.step(); run.events.clear(); t += Rules.STEP }; assertTrue("lost after $t", run.lost) } }
    @Test fun goingOnOnceThrowsWinterBack() {
        val run = Run(9); while (!run.lost) { run.step(); run.events.clear() }; val top = run.top
        assertTrue(run.canRevive); run.revive(); assertFalse(run.lost); assertTrue(run.blaze > 0f); assertTrue(run.lead > 30f); repeat(240) { run.step() }; assertFalse(run.lost); assertTrue(run.top >= top); run.events.clear(); while (!run.lost) { run.step(); run.events.clear() }; assertFalse(run.canRevive)
    }
    @Test fun theSameSeedIsTheSameRun() { fun end(): String { val r = Run(7); roll(r, 50f, Bot.CASUAL, 3); return "${r.x} ${r.y} ${r.r} ${r.crushed} ${r.leaves}" }; assertEquals(end(), end()) }
    @Test fun gearAndAFirstRiderHelp() { val g = IntArray(Gear.entries.size); g[Gear.HEADSTART.ordinal] = 4; g[Gear.COAT.ordinal] = 6; val a = Run(1); val b = Run(1, g, Rider.OWL.ordinal); assertTrue(b.r > a.r); assertTrue(b.lead > a.lead); assertTrue(b.has(Rider.OWL)) }
    @Test fun theThumbMatters() {
        fun middle(bot: Bot) = (1..24).toList().parallelStream().map { play(bot, it * 31).size }.sorted().toList()[12]
        val none = middle(Bot.IDLE); val mash = middle(Bot.MASH); val some = middle(Bot.CASUAL); val skilled = middle(Bot.SKILLED); assertTrue("$none $mash $some $skilled", none < some && mash < some && some * 5 < skilled)
    }
}
