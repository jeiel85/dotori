package com.jeiel85.dotori.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.dotori.R
import com.jeiel85.dotori.core.*
import com.jeiel85.dotori.shop.*

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and nothing moves by itself in any of them. */
private object Mute : Sounds { override fun jump(second: Boolean) {}; override fun land() {}; override fun nut() {}; override fun bump() {}; override fun end() {} }

@Composable
private fun Way(at: () -> Run, best: (Run) -> String = { "" }, open: String = "", counting: Int = 0, record: Boolean = false) {
    MaterialTheme(lightColorScheme(primary = LEAF, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        val run = remember { at() }
        Trail(remember { Walk(run) }, remember { Best(best(run)) }, Mute, true, {}, {}, open = open, counting = counting, record = record, leave = {}, frozen = true)
    }
}

/** A run that steers itself, until something is so. */
private fun ran(seed: Int, until: (Run) -> Boolean): Run { val r = Run(seed); var n = 0; while (n++ < 200 * TICKS && !until(r)) { r.steer(); r.tick() }; return r }
/** A run with no jumping at all, until so many bumps and a little longer. */
private fun bumped(seed: Int, bumps: Int, more: Int): Run { val r = Run(seed); var n = 0; while (LIVES - r.lives < bumps && n++ < 100 * TICKS) r.tick(); repeat(more) { r.tick() }; return r }

@Preview(widthDp = 411, heightDp = 914) @Composable fun First() = Way({ Run(7) })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Going() = Way({ ran(7) { it.time > 20f && it.jumps == 1 && it.vy < 3f && it.vy > 0f } }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun High() = Way({ ran(7) { it.time > 8f && it.jumps == 2 && it.vy < 2f } }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Hurt() = Way({ bumped(3, 1, 24) }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Way({ ran(7) { it.time > 20f && it.grounded } }, best = { "1;1240;980;31;3" }, open = "pause")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Counting() = Way({ ran(7) { it.time > 20f && it.grounded } }, best = { "1;1240;980;31;3" }, counting = 2)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Over() = Way({ ran(5) { it.time > 55f }.also { r -> var n = 0; while (!r.over && n++ < 100 * TICKS) r.tick() } }, best = { "1;${it.score};${it.metres};${it.nuts};4" }, record = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Rules() = Way({ Run(7) }, open = "rules")
@Preview(widthDp = 914, heightDp = 411) @Composable fun Wide() = Way({ ran(7) { it.time > 20f && it.jumps == 1 && it.vy < 3f && it.vy > 0f } }, best = { "1;1240;980;31;3" })
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Way({ ran(7) { it.time > 12f && it.jumps == 1 && it.vy < 0f } })

/** The screens around the trail. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. */
@Composable
private fun Shell(page: String = "", best: String = "1;1240;980;31;12", kept: Run? = null, offer: Offer = Offer.Closed(Why.NotOnSale), ads: Ads = NoAds, first: Screen = Screen.Title) {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    MaterialTheme(lightColorScheme(primary = LEAF, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        App(remember { Best(best) }, Mute, Taste(true, true) { _, _ -> }, shop, ads, {}, {}, "0.2.1", first = first, seed = 7, page = page, kept = kept, frozen = true)
    }
}
/** Where the band of ads lies. */
private object Band : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(58.dp).background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
private fun halfway() = ran(7) { it.time > 20f && it.grounded }

@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(first = Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell(best = "")
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(kept = halfway(), ads = Band)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo() = Shell("how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell("settings")
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell("settings", best = "", offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell("settings", offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell("credits")
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(kept = halfway(), ads = Band)
@Preview(widthDp = 914, heightDp = 411) @Composable fun HowToWide() = Shell("how")
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(kept = halfway(), ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun MenuLarge() = Shell(ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun HowToLarge() = Shell("how")

// ---------------------------------------------------------------- the store's pictures (tools/store.sh)
private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: the trail, with the title's sign beside it. */
@Preview(device = COVER) @Composable fun StoreCover() = Box(Modifier.fillMaxSize()) {
    val art = art(); val run = remember { ran(7) { it.time > 20f && it.jumps == 1 && it.vy < 3f && it.vy > 0f } }
    Canvas(Modifier.fillMaxSize()) { forest(art, run, emptyList(), Look(10f, true), null, 0f, size.height) }
    Sign(430.dp, 340.dp, Modifier.offset(430.dp, 40.dp), true, emptyList(), false)
}
@Preview(device = PHONE) @Composable fun Store1() = Shell()
@Preview(device = PHONE) @Composable fun Store2() = Way({ ran(7) { it.time > 20f && it.jumps == 1 && it.vy < 3f && it.vy > 0f } }, best = { "1;1240;980;31;3" })
@Preview(device = PHONE) @Composable fun Store3() = Way({ ran(7) { it.time > 8f && it.jumps == 2 && it.vy < 2f } }, best = { "1;1240;980;31;3" })
@Preview(device = PHONE) @Composable fun Store4() = Shell("how")
@Preview(device = PHONE) @Composable fun Store5() = Way({ ran(5) { it.time > 55f }.also { r -> var n = 0; while (!r.over && n++ < 100 * TICKS) r.tick() } }, best = { "1;${it.score};${it.metres};${it.nuts};4" }, record = true)
