package com.jeiel85.dotori

import com.jeiel85.dotori.core.*
import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    /** Ticks until something of a kind happens (or so many ticks are over). Gives what that tick did. */
    private fun Run.until(what: Int, most: Int = 4000): Int { repeat(most) { val d = tick(); if (d and what != 0) return d and (what or OVER) }; return 0 }
    /** The thing next in the way. */
    private fun Run.next() = blocks.first { it.end > far }
    /** Runs on until the next thing is so far ahead of the squirrel's front (or nearer). */
    private fun Run.upTo(ahead: Float) { var n = 0; while (next().x - (far + WIDE) > ahead && n++ < 4000) tick() }
    /** A player who jumps so that the jump's highest point is over the middle of each thing. Gives the bumps. */
    private fun Run.step(): Int { val b = next(); if (grounded && b.middle - (far + WIDE / 2) <= speed * AIR / 2) jump(); return tick() }
    private fun Run.play(seconds: Int): Int { var bumps = 0; repeat(seconds * TICKS) { if (step() and BUMP != 0) bumps++ }; return bumps }

    @Test fun `a jump goes as high and as long as its speed makes it, and one more can be made in the air`() {
        val r = Run(1); assertFalse("the way is clear at first", r.blocks.any { it.x < 12f }); assertEquals(0f, r.y, 0f)
        assertTrue(r.grounded); assertTrue(r.jump()); assertEquals(1, r.jumps); assertFalse(r.grounded); var top = 0f; var ticks = 0
        // (A doubled touch, right after taking off, changes nothing and does not spend the second jump.)
        assertFalse(r.jump()); r.tick(); ticks++; assertFalse(r.jump()); assertEquals(1, r.jumps)
        while (true) { val d = r.tick(); ticks++; top = maxOf(top, r.y); if (d and LANDED != 0) { assertEquals(LANDED, d); break } }
        assertEquals(TOP, top, .08f); assertEquals(AIR, ticks / TICKS.toFloat(), .02f); assertEquals(0f, r.y, 0f); assertEquals(0, r.jumps); assertTrue(r.grounded)
        // Once more in the air, and no more than once: higher than one jump alone.
        assertTrue(r.jump()); repeat(30) { r.tick() }; assertTrue(r.jump()); assertEquals(2, r.jumps); assertEquals(AGAIN, r.vy, 0f); assertFalse(r.jump()); top = 0f
        var d = 0; while (d and LANDED == 0) { d = r.tick(); top = maxOf(top, r.y) }
        assertTrue("two jumps reach $top", top > TOP + 1f); assertEquals("a jump asked for long before landing is forgotten", LANDED, d); assertTrue(r.jump())
    }

    @Test fun `it runs ever a little faster, up to its fastest`() {
        // (Left to itself it would bump into things and the run would end: this is looked at with what it runs into taken away.)
        val r = Run(2); assertEquals(SLOW, r.speed, 0f); repeat(10 * TICKS) { r.blocks.clear(); r.tick() }; assertEquals(SLOW + 10 * QUICKER, r.speed, .001f); assertEquals(10f, r.time, .001f)
        val far = r.far; r.blocks.clear(); r.tick(); assertEquals(r.speed / TICKS, r.far - far, .0005f)
        repeat(((FAST - SLOW) / QUICKER).toInt() * TICKS) { r.blocks.clear(); r.tick() }; assertEquals(FAST, r.speed, 0f); assertEquals(LIVES, r.lives); val then = r.far; repeat(TICKS) { r.blocks.clear(); r.tick() }; assertEquals(FAST, r.far - then, .01f)
    }

    @Test fun `the way is laid well ahead, the same for the same seed, with room after each thing to come down and jump again`() {
        for (seed in 1..20) {
            val r = Run(seed); val seen = ArrayList<Block>(); var n = 0
            while (n++ < 90 * TICKS) { r.blocks.forEach { if (it !in seen) seen += it }; assertTrue(r.blocks.last().end > r.far + 35f); assertTrue(r.blocks.size < 30 && r.acorns.size < 80); val gone = r.blocks.toList(); r.step(); assertFalse(r.over); assertTrue(gone.all { it in r.blocks || it.end < r.far }) }
            assertTrue("seed $seed laid ${seen.size}", seen.size > 20); assertTrue(seen.any { it.kind == LOG } && seen.any { it.kind == STUMP })
            // Between two things: at least a jump's length at the fastest the squirrel can be going there, and a little to see it in.
            for (i in 1 until seen.size) { val gap = seen[i].x - seen[i - 1].end; assertTrue("seed $seed gap $gap", gap >= SLOW * (AIR + .3f) - .01f && gap <= FAST * (AIR + 1.2f) + .01f) }
        }
        val a = Run(5); val b = Run(5); assertEquals(a.blocks.map { it.x to it.kind }, b.blocks.map { it.x to it.kind }); assertEquals(a.acorns.map { it.x to it.y }, b.acorns.map { it.x to it.y })
        assertNotEquals(Run(5).blocks.map { it.x to it.kind }, Run(6).blocks.map { it.x to it.kind })
    }

    @Test fun `a jump over the middle of a log or a stump clears it, and running on or jumping far too early bumps into it`() {
        for (kind in listOf(LOG, STUMP)) {
            val seed = (1..200).first { Run(it).blocks[0].kind == kind }
            // Over its middle.
            val over = Run(seed); val b = over.blocks[0]; over.upTo(over.speed * AIR / 2 - BROAD[kind] / 2 - WIDE / 2); assertTrue(over.jump()); assertEquals(LANDED, over.until(LANDED or BUMP)); assertTrue(over.far > b.end); assertEquals(LIVES, over.lives)
            // Not jumping at all.
            val on = Run(seed); assertEquals(BUMP, on.until(BUMP)); assertEquals(LIVES - 1, on.lives); assertEquals(SAFE, on.safe, 0f); assertTrue(on.far + WIDE > b.x && on.far < b.end)
            // A whole jump too early: it comes down in front of the thing and runs into it.
            val early = Run(seed); early.upTo(early.speed * AIR + 1.5f); early.jump(); assertEquals(LANDED, early.until(LANDED or BUMP)); assertTrue(early.far + WIDE < b.x); assertEquals(BUMP, early.until(BUMP))
            // What looks like a near miss is one: the edges are taken a little smaller than they look.
            assertTrue(SPARE > 0f && SPARE < .2f)
        }
    }

    @Test fun `after a bump nothing hurts for a while, and the third bump ends the run`() {
        val r = Run(3); assertEquals(BUMP, r.until(BUMP)); assertEquals(LIVES - 1, r.lives); val first = r.next()
        // Still in the thing it ran into: no second bump from it.
        var d = 0; repeat((SAFE * TICKS).toInt() - 2) { d = d or r.tick() }; assertEquals(0, d and BUMP); assertTrue(r.safe > 0f && r.safe < .05f); assertTrue(r.far > first.end)
        assertEquals(BUMP, r.until(BUMP)); assertEquals(1, r.lives); assertFalse(r.over)
        assertEquals(BUMP or OVER, r.until(BUMP)); assertTrue(r.over); assertEquals(0, r.lives)
        val far = r.far; assertEquals(0, r.tick()); assertEquals(far, r.far, 0f); assertFalse(r.jump())
    }

    @Test fun `acorns touched are picked up once, and those over a thing lie along the way a jump goes`() {
        val r = Run(1); r.blocks.clear(); r.acorns.clear(); r.acorns += Nut(8f, .6f); r.acorns += Nut(12f, 3.2f); r.acorns += Nut(20f, .6f)
        // (The way goes on being laid far ahead while it runs, with acorns of its own: only the three put here are counted.)
        assertEquals(NUT, r.until(NUT)); assertEquals(1, r.nuts); assertEquals(2, r.acorns.count { it.x < 30f }); assertTrue(r.far + WIDE + REACH > 8f)
        // One high up is run under, and one near the ground is jumped over.
        assertEquals(8f, r.gotX, 0f); assertEquals(.6f, r.gotY, 0f)
        var d = 0; while (r.far < 15f) d = d or r.tick(); assertEquals(0, d and NUT); assertEquals(1, r.nuts)
        while (r.far + WIDE < 18.2f) r.tick(); r.jump(); d = 0; while (r.far < 22f) d = d or r.tick(); assertEquals(0, d and NUT); assertEquals(1, r.nuts)
        // The player who jumps over the middle of things picks up most of the acorns laid over them.
        val p = Run(4); p.play(60); assertTrue("${p.nuts} acorns in a minute", p.nuts >= 20)
    }

    @Test fun `a player who jumps over the middle of each thing runs three minutes without a bump, whatever the way`() {
        for (seed in 1..20) { val r = Run(seed); assertEquals("seed $seed", 0, r.play(180)); assertEquals(LIVES, r.lives); assertEquals(FAST, r.speed, 0f); assertTrue(r.metres > 1400) }
    }

    @Test fun `a jump asked for just before landing is made on landing`() {
        val r = Run(1); r.jump(); repeat(30) { r.tick() }; r.jump(); assertEquals(2, r.jumps)
        while (!(r.vy < 0f && r.y < .3f)) r.tick()
        assertFalse(r.jump()); var d = 0; var n = 0; while (d and LANDED == 0) { d = r.tick(); n++ }
        assertTrue(n / TICKS.toFloat() < BUFFER); assertEquals(LANDED or JUMPED, d and (LANDED or JUMPED)); assertEquals(JUMP, r.vy, 0f); assertEquals(1, r.jumps); assertFalse(r.grounded)
        // (Once made it is not made again.)
        while (r.tick() and LANDED == 0) { }; assertTrue(r.grounded); assertEquals(0, r.jumps)
    }

    @Test fun `an acorn high over a thing needs the second jump`() {
        // The player who jumps once over the middle never gets it; jumping once more at the top does.
        val seed = (1..400).first { s -> Run(s).let { r -> r.acorns.any { it.x == r.blocks[0].middle && it.y > TOP + HIGH + REACH } } }
        val once = Run(seed); val high = once.acorns.first { it.y > TOP + HIGH + REACH }; while (once.far < high.x + 3f) once.step(); assertTrue(high in once.acorns); assertEquals(LIVES, once.lives)
        val twice = Run(seed); while (twice.far < high.x + 3f) { twice.step(); if (twice.jumps == 1 && twice.vy <= 0f) assertTrue(twice.jump()) }
        assertFalse(twice.acorns.any { it.x == high.x && it.y == high.y }); assertTrue(twice.nuts >= 1); assertEquals(LIVES, twice.lives)
        // Coming down from two jumps it is on the ground again in time for the next thing, at the fastest too.
        for (s in 1..10) { val r = Run(s); var bumps = 0; repeat(150 * TICKS) { if (r.step() and BUMP != 0) bumps++; if (r.jumps == 1 && r.vy <= 0f && r.acorns.any { it.y > TOP + HIGH + REACH && it.x > r.far - 1f && it.x < r.far + WIDE + 1f }) r.jump() }; assertEquals("seed $s", 0, bumps); assertEquals(FAST, r.speed, 0f) }
    }

    @Test fun `the score is the metres run and ten for every acorn`() {
        val r = Run(4); r.play(30); assertTrue(r.metres > 180 && r.nuts > 5); assertEquals(r.metres + r.nuts * 10, r.score); assertEquals(r.far.toInt(), r.metres)
    }

    @Test fun `a second jump in the air saves a jump made too early`() {
        val seed = (1..200).first { Run(it).blocks[0].kind == STUMP }
        val r = Run(seed); val b = r.blocks[0]; r.upTo(r.speed * AIR * .8f); assertTrue(r.jump())
        // Coming down short of the stump: once more.
        while (r.vy > -4f) r.tick(); assertTrue(r.far + WIDE < b.x); assertTrue(r.jump()); assertEquals(LANDED, r.until(LANDED or BUMP)); assertTrue(r.far > b.end); assertEquals(LIVES, r.lives)
    }

    @Test fun `the best score, the farthest run and the most acorns are kept, and a wrong save is not read`() {
        val best = Best(); assertEquals("1;0;0;0;0", best.log)
        assertFalse("a first run beats nothing", best.note(340, 240, 10)); assertEquals("1;340;240;10;1", best.log)
        assertFalse(best.note(300, 280, 2)); assertFalse("as much is not more", best.note(340, 100, 24)); assertTrue(best.note(350, 250, 10)); assertEquals("1;350;280;24;4", best.log)
        assertEquals(best.log, Best(best.log).log); assertEquals("1;0;0;0;3", Best("1;0;0;0;3").log)
        for (wrong in listOf("", "2;350;280;24;4", "1;350;280;24", "1;350;280;24;4;1", "1;x;280;24;4", "1;-1;280;24;4", "1;350;351;24;4", "1;350;280;36;4", "1;350;280;24;0")) assertEquals(wrong, "1;0;0;0;0", Best(wrong).log)
    }
}
