package com.jeiel85.dotori.core

/** What is bought with leaves, for every run to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** The acorn is larger at the start. */ HEADSTART(4, 60, 60), /** Winter is further off and gets faster more slowly. */ COAT(6, 40, 45), /** It falls more slowly. */ WINGS(4, 50, 50), /** It stays ablaze longer. */ EMBER(5, 50, 50), /** A leaf is now and then worth two. */ BASKET(4, 80, 80);
    fun cost(level: Int) = price + dearer * level
}

/** What is kept between runs. It is written as one line: `2;best size in mm;land;runs;leaves;gear,…;things broken,…;riders met,…`. */
class Save(line: String = "") {
    var best = 0L; private set
    var land = 0; private set
    var runs = 0; private set
    var leaves = 0; private set
    val gear = IntArray(Gear.entries.size)
    /** How often each of the things was broken, land after land. */
    val things = IntArray(LANDS * THINGS)
    val riders = IntArray(Rider.entries.size)

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 8 && p[0] == "2") {
            val b = p[1].toLongOrNull() ?: -1; val whole = p.subList(2, 5).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val t = numbers(p[6], things.size) { 1_000_000_000 }; val f = numbers(p[7], riders.size) { 1_000_000_000 }
            // (All or nothing: a line that makes no sense is not half believed.)
            if (b >= 0 && whole.all { it >= 0 } && g != null && t != null && f != null) { best = b; land = whole[0]; runs = whole[1]; leaves = whole[2]; g.forEachIndexed { i, v -> gear[i] = v }; t.forEachIndexed { i, v -> things[i] = v }; f.forEachIndexed { i, v -> riders[i] = v } }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    val line get() = "2;$best;$land;$runs;$leaves;${gear.joinToString(",")};${things.joinToString(",")};${riders.joinToString(",")}"
    val found get() = things.count { it > 0 }

    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= g.most || leaves < g.cost(l)) return false; leaves -= g.cost(l); gear[g.ordinal]++; return true }
    /** Something was broken, or somebody came aboard. Says whether it was the first time. */
    fun broke(thing: Int): Boolean { things[thing]++; return things[thing] == 1 }
    fun met(rider: Int): Boolean { riders[rider]++; return riders[rider] == 1 }
    fun earn(n: Int) { leaves = (leaves + n).coerceAtMost(9_999_999) }
    /** A run is over. Says whether it beat the best there was. */
    fun note(size: Long, land: Int): Boolean { val beat = runs > 0 && size > best; runs++; best = maxOf(best, size); this.land = maxOf(this.land, land); return beat }
    fun wipe() { best = 0; land = 0; runs = 0; leaves = 0; gear.fill(0); things.fill(0); riders.fill(0) }
}
