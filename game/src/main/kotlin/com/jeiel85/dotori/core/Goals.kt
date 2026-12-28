package com.jeiel85.dotori.core

import kotlin.math.max

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Sort { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Sort, val need: Int, val pay: Int) {
    /** Things broken. */ CRUSH_40(Sort.ALL, 40, 30), /** Golden leaves. */ LEAF_20(Sort.ALL, 20, 30), /** Landings down a slope. */ CLEAN_3(Sort.ALL, 3, 30),
    /** Broken one after another. */ ROW_10(Sort.ONCE, 10, 30), /** Ablaze. */ BLAZE_1(Sort.ALL, 1, 40), /** How many lands were outgrown. */ LAND_1(Sort.RUN, 1, 40),
    /** Friends that came aboard. */ RIDER_3(Sort.ALL, 3, 40), /** Clean landings one after another. */ STREAK_2(Sort.ONCE, 2, 40), /** The largest thing of a land. */ TOP_1(Sort.ALL, 1, 50),
    ROW_25(Sort.ONCE, 25, 50), LAND_2(Sort.RUN, 2, 50), CLEAN_10(Sort.RUN, 10, 60), /** Every seat taken. */ FULL_3(Sort.ONCE, Rules.SEATS, 60),
    /** Lands outgrown without a knock. */ SAFE_2(Sort.ALL, 2, 60), BLAZE_5(Sort.RUN, 5, 60), LEAF_80(Sort.RUN, 80, 70), LAND_3(Sort.RUN, 3, 70),
    ROW_50(Sort.ONCE, 50, 80), TOP_15(Sort.ALL, 15, 80), /** Different things broken in all runs. */ KINDS_24(Sort.ONCE, 24, 80), STREAK_6(Sort.ONCE, 6, 90),
    LAND_4(Sort.RUN, 4, 90), /** Every friend met. */ MET_9(Sort.ONCE, FRIENDS, 90), CRUSH_500(Sort.RUN, 500, 100), BLAZE_10(Sort.RUN, 10, 100),
    LAND_5(Sort.RUN, 5, 120), ROW_100(Sort.ONCE, 100, 120), SAFE_3(Sort.RUN, 3, 130), LAND_6(Sort.RUN, 6, 150), KINDS_42(Sort.ONCE, LANDS * THINGS, 200)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; c.forEachIndexed { i, v -> count[i] = v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Sort.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

private const val FRIENDS = 9

/** Looks on while a run goes on, and counts what the goals ask for. `found`, `met`: how many things and friends are in the book. */
class Watch(private val goals: Goals, private val run: Run, private val found: () -> Int, private val met: () -> Int) {
    /** Whether something was too large in this land (not known where a line was read in the middle of one: then it counts as so). */
    private var knocked = run.time > 0f && run.far > 0f
    fun see(e: Event) {
        when (e) {
            is Event.Crush -> { goals.add(Goal.CRUSH_40); goals.top(Goal.CRUSH_500, run.crushed); for (g in listOf(Goal.ROW_10, Goal.ROW_25, Goal.ROW_50, Goal.ROW_100)) goals.top(g, e.n); if (e.kind == THINGS - 1) { goals.add(Goal.TOP_1); goals.add(Goal.TOP_15) }; goals.top(Goal.KINDS_24, found()); goals.top(Goal.KINDS_42, found()) }
            is Event.Leaf -> { goals.add(Goal.LEAF_20); goals.top(Goal.LEAF_80, run.leaves) }
            is Event.Land -> if (e.clean) { goals.add(Goal.CLEAN_3); goals.add(Goal.CLEAN_10); goals.top(Goal.STREAK_2, e.streak); goals.top(Goal.STREAK_6, e.streak) }
            is Event.Blaze -> { goals.add(Goal.BLAZE_1); goals.add(Goal.BLAZE_5); goals.add(Goal.BLAZE_10) }
            is Event.Aboard -> { goals.add(Goal.RIDER_3); goals.top(Goal.FULL_3, run.riders.size); goals.top(Goal.MET_9, met()) }
            is Event.Bump -> knocked = true
            is Event.Grown -> { for (g in listOf(Goal.LAND_1, Goal.LAND_2, Goal.LAND_3, Goal.LAND_4, Goal.LAND_5, Goal.LAND_6)) goals.top(g, e.land); if (!knocked) { goals.add(Goal.SAFE_2); goals.add(Goal.SAFE_3) }; knocked = false }
            else -> Unit
        }
    }
}
