package com.jeiel85.dotori.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The ground: tops and bottoms one after another, joined by half waves. */
class Hills {
    /** x, y of each top and bottom, from left to right. */
    var xs = FloatArray(64); var ys = FloatArray(64); var size = 0; private set
    fun add(x: Float, y: Float) { if (size == xs.size) { xs = xs.copyOf(size * 2); ys = ys.copyOf(size * 2) }; xs[size] = x; ys[size++] = y }
    val end get() = xs[size - 1]
    private var last = 0
    private fun at(x: Float): Int { var i = last.coerceIn(0, size - 2); while (i > 0 && xs[i] > x) i--; while (i < size - 2 && xs[i + 1] <= x) i++; last = i; return i }
    fun y(x: Float): Float { val i = at(x); val t = ((x - xs[i]) / (xs[i + 1] - xs[i])).coerceIn(0f, 1f); return ys[i] + (ys[i + 1] - ys[i]) * (1 - cos(PI.toFloat() * t)) / 2 }
    fun slope(x: Float): Float { val i = at(x); val w = xs[i + 1] - xs[i]; val t = (x - xs[i]) / w; return if (t !in 0f..1f) 0f else (ys[i + 1] - ys[i]) * PI.toFloat() * sin(PI.toFloat() * t) / 2 / w }
    /** Forgets what lies further left than x. */
    fun trim(x: Float) { var k = 0; while (k < size - 3 && xs[k + 1] < x) k++; if (k > 8) { xs.copyInto(xs, 0, k, size); ys.copyInto(ys, 0, k, size); size -= k; last = 0 } }
    /** Everything seen from further away, as from (x, y); what lies further right than `keep` (in new lengths) is taken away. */
    fun shrink(x: Float, y: Float, f: Float, keep: Float) { for (i in 0 until size) { xs[i] = x + (xs[i] - x) * f; ys[i] = y + (ys[i] - y) * f }; while (size > 2 && xs[size - 1] > x + keep) size-- }
    fun copy(): Hills { val o = Hills(); o.xs = xs.copyOf(); o.ys = ys.copyOf(); o.size = size; return o }

    /** The next half wave: down after a top, up after a bottom, larger later in a land and in later lands. */
    fun grow(land: Int, far: Float, rng: Random) {
        val down = size < 2 || ys[size - 1] > ys[size - 2]; val wild = (far / 260f).coerceIn(0f, 1f); val more = (land * .1f).coerceAtMost(.5f)
        val w = 7.5f + rng.nextFloat() * (3f + 2f * wild); val d = (2.6f + rng.nextFloat() * (1.6f + 1.8f * wild)) * (1f + more * .5f)
        add(end + w, ys[size - 1] + if (down) -d - .35f else d * .96f - .1f)
    }
}
