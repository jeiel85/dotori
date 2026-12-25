package com.jeiel85.dotori.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.dotori.core.*

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nothing moves by itself in any of them. */
@Composable
private fun Screen(at: () -> Run, best: (Run) -> String = { "" }, open: String = "", paused: Boolean = false, record: Boolean = false) {
    val sound = remember { object : Sounds { override fun jump(second: Boolean) {}; override fun land() {}; override fun nut() {}; override fun bump() {}; override fun end() {} } }
    MaterialTheme(lightColorScheme(primary = LEAF, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        val run = remember { at() }
        Trail(remember { Best(best(run)) }, sound, true, {}, {}, open = open, at = run, paused = paused, record = record, frozen = true)
    }
}

/** A run made as the rule test makes it (a jump whose top is over the middle of each thing; once more for an acorn high up, if `twice`), until something is so. */
private fun ran(seed: Int, twice: Boolean = false, until: (Run) -> Boolean): Run {
    val r = Run(seed); var n = 0
    while (n++ < 200 * TICKS && !until(r)) {
        val b = r.blocks.first { it.end > r.far }; if (r.grounded && b.middle - (r.far + WIDE / 2) <= r.speed * AIR / 2) r.jump()
        if (twice && r.jumps == 1 && r.vy <= 0f && r.acorns.any { it.y > TOP + HIGH + REACH && it.x > r.far - 1f && it.x < r.far + WIDE + 1f }) r.jump()
        r.tick()
    }
    return r
}
/** A run with no jumping at all, until so many bumps and a little longer. */
private fun bumped(seed: Int, bumps: Int, more: Int): Run { val r = Run(seed); var n = 0; while (LIVES - r.lives < bumps && n++ < 100 * TICKS) r.tick(); repeat(more) { r.tick() }; return r }

@Preview(widthDp = 411, heightDp = 914) @Composable fun First() = Screen({ Run(7) })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Going() = Screen({ ran(7) { it.time > 20f && it.jumps == 1 && it.vy < 3f && it.vy > 0f } }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun High() = Screen({ ran(7, twice = true) { it.time > 8f && it.jumps == 2 && it.vy < 2f } }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Hurt() = Screen({ bumped(3, 1, 24) }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Screen({ ran(7) { it.time > 20f && it.grounded } }, best = { "1;1240;980;31;3" }, paused = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Over() = Screen({ ran(5) { it.time > 55f }.also { r -> var n = 0; while (!r.over && n++ < 100 * TICKS) r.tick() } }, best = { "1;${it.score};${it.metres};${it.nuts};4" }, record = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Rules() = Screen({ Run(7) }, open = "rules")
@Preview(widthDp = 914, heightDp = 411) @Composable fun Wide() = Screen({ ran(7) { it.time > 20f && it.jumps == 1 && it.vy < 3f && it.vy > 0f } }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen({ ran(7) { it.time > 12f && it.jumps == 1 && it.vy < 0f } })
