package com.jeiel85.dotori

import com.jeiel85.dotori.core.*
import com.jeiel85.dotori.view.Words
import org.junit.Assert.*
import org.junit.Test

class SaveTest {
    @Test fun `what is written is read back`() {
        val s = Save(); s.earn(500); assertTrue(s.buy(Gear.COAT)); assertTrue(s.broke(3)); assertFalse(s.broke(3)); assertTrue(s.met(8)); assertFalse("the first run beats nothing", s.note(12_000, 4)); assertTrue(s.note(15_000_000_000, 3))
        val again = Save(s.line); assertEquals(s.line, again.line); assertEquals(15_000_000_000, again.best); assertEquals(4, again.land); assertEquals(2, again.things[3]); assertEquals(1, again.riders[8]); assertEquals(1, again[Gear.COAT]); assertEquals(500 - Gear.COAT.cost(0), again.leaves); assertEquals(1, again.found)
    }
    @Test fun `a line that makes no sense starts anew`() {
        val none = Save().line; val good = Save().also { it.earn(9) }.line
        for (bad in listOf("", "hello", "1;50;2;3", good.replace(";9;", ";-9;"), good.dropLast(2), "$good;1", good.replace("2;0", "3;0"), good.replaceFirst("0,0,0,0,0;", "0,0,99,0,0;"))) assertEquals("read: $bad", none, Save(bad).line)
    }
    @Test fun `nothing is bought without leaves or past the last level`() {
        val s = Save(); assertFalse(s.buy(Gear.BASKET)); s.earn(9_999_999)
        for (g in Gear.entries) { repeat(g.most) { assertTrue(s.buy(g)) }; val left = s.leaves; assertFalse(s.buy(g)); assertEquals(left, s.leaves) }
    }
    @Test fun `what is got ready helps`() {
        val plain = Run(4); val gear = IntArray(Gear.entries.size); gear[Gear.HEADSTART.ordinal] = 4; gear[Gear.COAT.ordinal] = 6; val geared = Run(4, gear); val friend = Run(4, first = Rider.BEAR.ordinal)
        assertTrue(geared.size > plain.size); assertTrue(geared.lead > plain.lead); assertTrue(plain.riders.isEmpty()); assertEquals(listOf(Rider.BEAR), friend.riders.map { Rider.entries[it] })
    }
    @Test fun `everything has words`() {
        assertEquals(LANDS * THINGS, Words.things.toSet().size); assertEquals(LANDS, Words.lands.toSet().size); assertEquals(Rider.entries.size, Rider.entries.map(Words::effect).toSet().size)
        for (g in Gear.entries) for (l in 1..g.most) { assertTrue(Words.name(g).isNotEmpty()); assertTrue(Words.effect(g, l).isNotEmpty()) }
        assertEquals("5 cm", Words.size(50)); assertEquals("9.99 m", Words.size(9_990)); assertEquals("12.0 m", Words.size(12_000)); assertEquals("999 m", Words.size(999_999)); assertEquals("1.0 km", Words.size(1_000_000)); assertEquals("12,742 km", Words.size(12_742_000_000))
    }
    @Test fun `no ad before the second run is over nor soon after another`() {
        val b = Breaks(); assertFalse(b.due(1000)); b.finished(); assertFalse(b.due(1000)); b.finished(); assertTrue(b.due(1000)); b.shown(1000); assertFalse(b.due(1179)); assertTrue(b.due(1180))
    }

    @Test fun `a run goes on just as it stood`() {
        var grown = 0; var lost = 0; var ablaze = 0; var aboard = 0
        for (seed in 1..10) {
            val r = Run(seed, IntArray(Gear.entries.size) { minOf(seed % 3, Gear.entries[it].most) }, if (seed % 2 == 0) seed % Rider.entries.size else -1); val thumb = Thumb(if (seed % 3 == 0) Bot.CASUAL else Bot.SKILLED, kotlin.random.Random(seed)); var n = 0
            fun same(): Run {
                val q = Run.read(r.line)!!; assertEquals(r.line, q.line); assertEquals(r.size, q.size); assertEquals(r.might, q.might, 0f); assertEquals(r.lead, q.lead, 0f); assertEquals(r.hills.slope(r.x), q.hills.slope(q.x), 0f); assertEquals(r.canRevive, q.canRevive)
                // The next second goes the same way, as long as no dice are thrown; and the dice are the same every time.
                val a = Run.read(r.line)!!; val b = Run.read(r.line)!!; repeat(300) { a.step(); b.step() }; assertEquals(a.line, b.line); return Run.read(r.line)!!
            }
            while (!r.lost && r.time < 120f) { if (n++ % 400 == 0) same(); thumb.step(r, Rules.STEP); r.step(); r.events.clear() }
            grown += r.land; if (r.blaze > 0f) ablaze++; if (r.riders.isNotEmpty()) aboard++; while (!r.lost) r.step(); lost++; r.events.clear(); val q = same(); q.revive(); assertFalse(q.lost); while (!q.lost) q.step(); assertFalse("only once", Run.read(q.line)!!.canRevive)
        }
        assertTrue("grown $grown", grown > 3); assertEquals(10, lost); assertTrue("aboard $aboard", aboard > 0)
    }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).also { repeat(200) { _ -> it.step() } }.line; assertNotNull(Run.read(good)); val p = good.split(";")
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(2, "-1"), with(3, "2"), with(9, "2"), with(11, "-5"), with(12, "NaN"), with(12, "99999"), with(12, "-99999"), with(16, "0"), with(16, "9"), with(20, "99999"), with(26, "0,0"), with(26, p[26].replaceFirst("0", "99")), with(27, "99"), with(27, "0,1,2,3,4"), with(28, "999"), with(29, ""), with(29, "1,2/3,4"), with(29, p[29] + "/0,0"), with(30, "1,2,3"), with(30, "1,2,99,0"), with(31, "1,2,99"))) assertNull(bad.take(200), Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Sort): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Sort.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Sort.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Sort.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }
}
