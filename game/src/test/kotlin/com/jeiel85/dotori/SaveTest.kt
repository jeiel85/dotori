package com.jeiel85.dotori

import com.jeiel85.dotori.core.Breaks
import com.jeiel85.dotori.core.Gear
import com.jeiel85.dotori.core.LANDS
import com.jeiel85.dotori.core.Rider
import com.jeiel85.dotori.core.Run
import com.jeiel85.dotori.core.Save
import com.jeiel85.dotori.core.THINGS
import com.jeiel85.dotori.view.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
