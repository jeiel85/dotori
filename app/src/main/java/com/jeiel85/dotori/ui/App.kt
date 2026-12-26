package com.jeiel85.dotori.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import com.jeiel85.dotori.core.Best
import com.jeiel85.dotori.core.Run
import com.jeiel85.dotori.shop.Ads
import com.jeiel85.dotori.shop.Shop

/** The screens of the game: the studio's mark, the title with its menu, and the trail. */
enum class Screen { Logo, Title, Play }

/** A little shake in the hand: a tick (an acorn picked up), a bad one (a bump). */
enum class Shake { Tick, Bad }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Bad -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
})

/** The best so far as a screen shows it: plain numbers, so that a screen is drawn again when they change (the record itself is not something Compose watches). */
data class Record(val most: Int, val farthest: Int, val nuts: Int, val runs: Int)

/** What the player set: sound, and the shakes in the hand. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
}

/** What the signpost of the title does: it stands on the trail; it is run past, and stays behind with everything else; it is pulled up out of the way (where a stopped run is gone on with); or it is not there. */
enum class Post { Stands, Passes, Lifts, Gone }

/**
 * The whole game. The trail is always there: the title is a signpost standing on it, and starting is nothing but running off, past the sign.
 * Opened, it shows the studio's mark over that; from the sign a run is started, or how to play, the settings and the credits are opened; from the trail back to the sign (a run that is not over is kept, and can be gone on with).
 * `first` is the screen to begin on (the trail, with `seed` for its way, when tools/play.py asks for that: then the squirrel waits for a touch). `page` is for drawing the title with a page open ("how", "settings", "credits"),
 * `kept` for drawing it with a run left unfinished. `bars` is told whether the marks of the system's bars lie on something dark. `tell`, if given, is told which screen is up: "screen title -", "screen title settings", "screen play -".
 */
@Composable
fun App(best: Best, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, save: () -> Unit, buy: () -> Unit, version: String, awake: Boolean = true, first: Screen = Screen.Logo,
        seed: Int = 0, page: String = "", kept: Run? = null, frozen: Boolean = false, bars: (Boolean) -> Unit = {}, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    val walk = remember { Walk(kept ?: if (seed != 0) Run(seed) else Walk.laid()) }
    var post by remember { mutableStateOf(if (screen == Screen.Play) Post.Gone else Post.Stands) }
    // (Counted up when the best is wiped: it is not something Compose watches.)
    var wiped by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }

    LaunchedEffect(screen == Screen.Logo) { bars(screen == Screen.Logo) }
    if (tell != null) LaunchedEffect(screen, open) { tell("screen ${screen.name.lowercase()} ${if (screen == Screen.Title && open != "") open else "-"}") }

    Box(Modifier.fillMaxSize()) {
        if (screen != Screen.Logo) {
            Trail(
                walk, best, sound, taste.sound, setSound = { taste.sound(!taste.sound) }, save = save, on = screen == Screen.Play, awake = awake, frozen = frozen, ads = ads, feel = feel,
                leave = { if (walk.run.over) walk.fresh(); post = Post.Stands; screen = Screen.Title }, tell = tell,
            )
            val record = remember(screen, wiped) { Record(best.most, best.farthest, best.nuts, best.runs) }
            Title(
                record, walk, post, shown = open == "", sound, ads, frozen,
                start = { if (walk.under) walk.fresh(); walk.off(); post = Post.Passes; screen = Screen.Play; tell?.invoke("start") },
                resume = { walk.counting(); post = Post.Lifts; screen = Screen.Play }, show = { open = it }, gone = { if (post != Post.Stands) post = Post.Gone },
            )
            // (The page that is going away is still drawn while it goes.)
            var last by remember { mutableStateOf(open) }
            if (open != "") last = open
            BackHandler(open != "") { open = "" }
            AnimatedVisibility(open != "", Modifier.align(Alignment.Center), enter = slideInVertically(tween(320)) { it }, exit = slideOutVertically(tween(260)) { it }) {
                when (last) {
                    "how" -> How(frozen) { open = "" }
                    "settings" -> Settings(taste, shop, record, version, buy, wipe = { best.wipe(); save(); wiped++ }) { open = "" }
                    else -> Credits(version) { open = "" }
                }
            }
        }
        AnimatedVisibility(screen == Screen.Logo, enter = fadeIn(), exit = fadeOut(tween(360))) { Logo({ if (screen == Screen.Logo) screen = Screen.Title }, frozen) }
    }
}
