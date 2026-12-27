package com.jeiel85.dotori.core

import kotlin.math.pow

/**
 * Every number that decides how the game feels. Lengths are the same in every land: the acorn is .6 across the half when it comes into a land and 1.4 when it has outgrown it.
 * Then everything is seen from further away: all lengths are made smaller by `SHRINK`, and the next land, with bigger things, begins.
 */
object Rules {
    const val STEP = 1f / 120
    const val SMALL = .6f
    const val BIG = 1.4f
    const val SHRINK = SMALL / BIG
    /** The least the acorn can be knocked down to. */
    const val LEAST = .45f

    /** What pulls it down, and what is added while the thumb is down. */
    const val FALL = 22f
    const val HEAVY = 46f
    const val MIN = 5.2f
    const val PUSH = 11f
    /** However badly it lands, so much is left. */
    const val CRAWL = 2.4f
    const val MAX = 24f
    const val ROLL = .17f
    /** Let go on the ground it hops: so much at once, and so much more for a thumb that was down for `CHARGE` seconds. */
    const val HOP = 2.5f
    const val HOPS = 7.5f
    const val CHARGE = .45f

    /** A landing down a slope, along it to within this angle, is a clean one: nothing is lost and there is a push. */
    const val CLEAN = .72f
    const val KICK = 2.6f
    /** Shorter flights are not landings at all. */
    const val FLIGHT = .30f
    /** What warms it up until it is ablaze (1): a clean landing, a thing broken; and what a landing against a slope takes away. Ablaze it is for so long, and a little longer with every clean landing. */
    const val WARM = .30f
    const val WARMTH = .0055f
    const val DAMP = .06f
    const val BLAZE = 5f
    const val LONGER = .6f

    /** The six things of a land, by how large the acorn must be to break them. The last is only broken ablaze or with a boar aboard. */
    val SIZES = floatArrayOf(.36f, .5f, .7f, .95f, 1.25f, 1.7f)
    /** What stands on the next stretch: a row of small things, a few different ones, or one that is too large among small ones (more often in later lands); else nothing. */
    const val ROWS = .46f
    const val MIXED = .30f
    const val GUARDED = .10f
    const val GROWTH = .020f

    /** Winter comes from behind: how far off it is at first, how fast at first, and how much faster with every land and second. */
    const val LEAD = 34f
    const val WINTER = 7.8f
    const val COLDER = .95f
    const val COLDEST = 23f
    const val LATER = .035f
    /** It never falls further back than this. */
    const val LAG = 46f

    /** A passenger waits about every so many lengths. */
    const val RIDERS = 150f
    const val SEATS = 3

    /** What is said of its size, in millimetres: five times as much with every land, from 5 cm on. */
    fun size(land: Int, r: Float) = (50.0 * 5.0.pow(land + ((r - SMALL) / (BIG - SMALL)).toDouble())).toLong()
}
const val LANDS = 7
const val THINGS = 6
