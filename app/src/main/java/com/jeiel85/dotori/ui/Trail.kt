package com.jeiel85.dotori.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jeiel85.dotori.R
import com.jeiel85.dotori.core.*
import com.jeiel85.dotori.shop.Ads
import com.jeiel85.dotori.shop.NoAds
import kotlin.math.ceil

private const val RULES = "다람쥐가 숲길을 달려요. 화면을 누르면 뛰고, 공중에서 한 번 더 누르면 한 번 더 뛰어요.\n\n" +
    "통나무와 그루터기에 부딪히면 하트가 하나 줄어요. 부딪힌 뒤 잠깐은 다시 부딪히지 않아요. 세 번 부딪히면 끝나요.\n\n" +
    "달릴수록 조금씩 빨라져요.\n\n" +
    "점수는 달린 거리(1m에 1점)에 도토리 하나마다 10점을 더한 값이에요. 높이 뜬 도토리는 두 번 뛰어야 닿아요."
/** How long each of the three numbers counted before a run goes on again stands, in seconds. */
private const val COUNT = .55f
/** How long after the last bump the end panel comes, in seconds. */
private const val END = .9f

/** What is written over the way at the top is so high. */
internal val HEAD = 60.dp

/**
 * A run as the screens share it: the title stands at the start of the very way that is then run, so the run, the time that goes by and how far it has got are kept outside both.
 * `run` is being run, or lies ready; `started` is whether the squirrel has set out. `count` is the number being counted before a stopped run goes on (0: none), `ready` how long is left of it.
 */
class Walk(run: Run = laid(), started: Boolean = run.time > 0f) {
    var run by mutableStateOf(run); private set
    var started by mutableStateOf(started); private set
    var count by mutableIntStateOf(0)
    var ready = 0f
    /** The time in seconds: what moves by itself (the clouds, the acorns) moves by it. Read only where things are drawn. */
    var clock by mutableFloatStateOf(10f)
    /** A new way comes out of a pale veil, so that the old one does not simply jump away: how much of the veil is left. */
    var veil = 0f
    /** A new way, with the squirrel at its start. */
    fun fresh() { veil = if (run.far > 0f) 1f else 0f; run = laid(); started = false; ready = 0f; count = 0 }
    fun off() { started = true }
    /** A run under way that was stopped waits for three numbers to be counted. */
    fun counting() { if (started && !run.over) { ready = 3 * COUNT; count = 3 } }
    /** Whether a run was begun and not brought to its end: such a one can be gone on with. */
    val under get() = run.time > 0f && !run.over
    companion object { fun laid() = Run((System.nanoTime() % 100000).toInt() + 1) }
}

/**
 * The trail, where the game is played: the hearts left and the acorns picked up on top, and the way, where a touch anywhere makes the squirrel jump.
 * `on` is whether it is played on; if not, it is what is seen behind the title, and nothing but the clouds and the acorns moves.
 * `ads` is told when a run is over and asked before the next one starts; `feel` gives a little shake in the hand; `leave`, if given, goes back to the title (a run that is not over is kept in `walk`).
 * `awake` is whether it is in front. A run that lies ready and has not set out (tools/play.py asks for such a one) sets out at the first touch.
 * `open`, `counting`, `record` and `frozen` are for drawing it as a picture: a panel that is open ("pause", "rules" or none), the number being counted, whether the run beat the best, and nothing moving by itself.
 * `tell`, if given, is told what happens as it happens (see MainActivity.tell): "start", "jump 1" or "jump 2" (which jump), "land", "nut 3" (acorns so far), "bump 2" (hearts left),
 * "over 230 180 5" (score, metres, acorns), "held", "resumed", "go" (counted, and running again), "again", "leave".
 */
@Composable
fun Trail(walk: Walk, best: Best, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: () -> Unit, on: Boolean = true, awake: Boolean = true, open: String = "",
          counting: Int = 0, record: Boolean = false, frozen: Boolean = false, ads: Ads = NoAds, feel: (Shake) -> Unit = {}, leave: (() -> Unit)? = null, tell: ((String) -> Unit)? = null) {
    val game = walk.run; val started = walk.started
    var beat by remember { mutableIntStateOf(0) }
    // The rings where acorns were picked up; when the run ended.
    val pops = remember(game) { ArrayList<Pop>() }
    val marks = remember(game) { floatArrayOf(-9f) }
    var shown by remember(game) { mutableStateOf(game.over) }
    var fresh by remember(game) { mutableStateOf(record) }
    // (On the very first run it is said, for a moment, what a touch does.)
    var hint by remember(game) { mutableStateOf(best.runs == 0) }
    val count = if (frozen) counting else walk.count
    var sheet by rememberSaveable { mutableStateOf(open) }
    val art = art()
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val digits = remember(measurer, density) {
        Digits((0..9).map { measurer.measure("$it", TextStyle(fontSize = 60.sp, fontWeight = FontWeight.Black)) }, measurer.measure("m", TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold)))
    }

    // (The run is not something Compose watches: whatever changes what is shown as words counts `beat` up, and it is read here, after it.)
    val g = beat.let { game }
    val over = g.over
    // (What is said of the run is taken out here, as numbers: a description that only held the run itself would be taken for unchanged, and what is read out would stay as it was.)
    val lives = g.lives; val nuts = g.nuts; val metres = g.metres
    val still = !awake || frozen || sheet != "" || (over && shown)

    /** Held: nothing moves until the player says to go on. */
    fun hold() { if (on && !game.over && sheet == "") { sheet = "pause"; tell?.invoke("held") } }
    /** Gone on with: a run under way waits for the counting. */
    fun resume() { sheet = ""; walk.counting(); tell?.invoke("resumed") }
    // (Put aside, only a run under way is worth holding.)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (started) hold() }
    LaunchedEffect(awake) { if (!awake && started) hold() }

    LaunchedEffect(still, game, on, started) {
        if (still) return@LaunchedEffect
        var last = 0L; var owed = 0f
        while (true) {
            val now = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f); last = now
            walk.clock += passed; walk.veil = (walk.veil - passed * 2.5f).coerceAtLeast(0f)
            val q = game; val clock = walk.clock
            if (!on || !started) continue
            // (Bumped for the last time in the air, the squirrel still comes down.)
            if (q.over) { q.settle(passed); if (!shown && clock - marks[0] >= END) shown = true; continue }
            if (walk.ready > 0f) {
                walk.ready -= passed; val n = ceil(walk.ready / COUNT).toInt().coerceAtLeast(0)
                if (n != walk.count) { walk.count = n; if (n > 0) sound.land() else tell?.invoke("go") }
                continue
            }
            owed += passed * TICKS; var did = 0
            while (owed >= 1f) {
                owed -= 1f; val d = q.tick(); did = did or d
                if (d and NUT != 0) pops += Pop(q.gotX, q.gotY, clock)
                // (Told tick by tick: a landing and a jump made on it are one tick, and two things can happen within one frame.)
                if (tell != null && d != 0) { if (d and LANDED != 0) tell("land"); if (d and JUMPED != 0) tell("jump 1"); if (d and NUT != 0) tell("nut ${q.nuts}"); if (d and BUMP != 0) tell("bump ${q.lives}") }
            }
            if (hint && q.time > 5f) hint = false
            if (pops.isNotEmpty()) pops.removeAll { clock - it.born > .4f }
            if (did != 0) {
                if (did and JUMPED != 0) sound.jump(false) else if (did and LANDED != 0) sound.land()
                if (did and NUT != 0) { sound.nut(); feel(Shake.Tick) }
                if (did and OVER != 0) { marks[0] = clock; sound.bump(); sound.end(); feel(Shake.Bad); fresh = best.note(q.score, q.metres, q.nuts); save(); ads.finished(); tell?.invoke("over ${q.score} ${q.metres} ${q.nuts}") }
                else if (did and BUMP != 0) { sound.bump(); feel(Shake.Bad) }
                if (did and (NUT or BUMP or OVER) != 0) beat++
            }
        }
    }

    /** A finger put down: a jump (or, if the squirrel is still waiting to be set off, that). */
    val tap by rememberUpdatedState {
        val q = game
        // (While a panel is up, or it is being counted, a touch does nothing.)
        if (on && sheet == "" && walk.ready <= 0f && !q.over) {
            if (!started) { walk.off(); tell?.invoke("start") }
            else { val second = !q.grounded; if (q.jump()) { sound.jump(second); if (second) hint = false; tell?.invoke("jump ${q.jumps}") } }
        }
    }
    fun again() { walk.fresh(); walk.off(); tell?.invoke("again") }

    // (Back stops the run rather than leaving it. From the end panel it goes to the title.)
    BackHandler(on && (sheet != "" || leave != null)) { when { sheet == "rules" -> sheet = "pause"; sheet == "pause" -> resume(); over && shown -> { tell?.invoke("leave"); leave?.invoke() }; else -> hold() } }

    Box(Modifier.fillMaxSize()) {
        val top = with(density) { WindowInsets.safeDrawing.getTop(this) + HEAD.toPx() }; val foot = with(density) { WindowInsets.safeDrawing.getBottom(this).toFloat() }
        Canvas(
            Modifier.fillMaxSize()
                .then(if (on) Modifier.semantics { contentDescription = "숲길. 달린 거리 ${metres}미터" } else Modifier)
                .pointerInput(Unit) {
                    // (Every finger that comes down counts, also while another still rests on the screen: thumbs take turns.)
                    awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); for (c in e.changes) if (c.changedToDown()) { tap(); c.consume() } } }
                },
        ) { forest(art, game, pops, Look(walk.clock, started), if (on && game.far > 0f) digits else null, top, size.height - foot); if (walk.veil > 0f) drawRect(VEIL.copy(alpha = walk.veil)) }

        AnimatedVisibility(on, enter = if (frozen) EnterTransition.None else fadeIn(tween(300)), exit = fadeOut(tween(160))) { Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x66FFFFFF)).padding(horizontal = 8.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = "남은 하트 ${lives}개" }) {
                    for (i in 0 until LIVES) Icon(if (i < lives) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, null, Modifier.size(20.dp), tint = if (i < lives) RED else INK.copy(alpha = .4f))
                }
                Row(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x66FFFFFF)).padding(horizontal = 8.dp, vertical = 4.dp).clearAndSetSemantics { contentDescription = "도토리 ${nuts}개" }, verticalAlignment = Alignment.CenterVertically) {
                    Image(art.acorn, null, Modifier.size(24.dp))
                    Text("$nuts", Modifier.padding(start = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = INK, maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.weight(1f))
                Round(Icons.Outlined.Pause, "잠깐 멈춤") { hold() }
            }
            if (!over && sheet == "" && count == 0 && (!started || hint)) Text(
                (if (started) "" else "화면을 누르면 달리기 시작해요") + (if (!started && best.runs == 0) "\n" else "") + (if (best.runs == 0) "화면을 누르면 뛰어요\n공중에서 한 번 더 누르면 한 번 더 뛰어요" else ""),
                Modifier.align(Alignment.TopCenter).padding(top = 72.dp, start = 16.dp, end = 16.dp).clip(RoundedCornerShape(14.dp)).background(PANEL.copy(alpha = .95f)).padding(horizontal = 16.dp, vertical = 9.dp),
                fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = INK, textAlign = TextAlign.Center,
            )
            if (count > 0 && sheet == "" && !over) Text("$count", Modifier.align(Alignment.Center), fontSize = 96.sp, fontWeight = FontWeight.Black, color = RED, style = TextStyle(shadow = Shadow(Color.White, Offset(0f, 3f), 14f)))
        } }

        if (on && over && shown && sheet == "") Panel("${g.score}점", null) {
            Text("달린 거리 ${g.metres}m · 도토리 ${g.nuts}개", fontSize = 15.sp, color = INK)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("최고 ${best.most}점", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
                if (fresh) Text("새 기록", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(RED).padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            // (Between two runs is where a full-screen ad may come, now and then.)
            Button({ ads.between { again() } }, Modifier.padding(top = 16.dp).heightIn(min = 52.dp).widthIn(min = 180.dp)) { Text("다시 달리기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            if (leave != null) TextButton({ ads.between { tell?.invoke("leave"); leave() } }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
        }
        // (A touch beside this one does nothing: a run gone on with by accident would be bumped.)
        if (sheet == "pause") Panel("잠깐 멈춤", null) {
            Button({ resume() }, Modifier.heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("계속하기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton({ sheet = "rules" }, Modifier.padding(top = 8.dp).heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("놀이 방법", fontSize = 16.sp, color = INK) }
            Row(
                Modifier.padding(top = 4.dp).width(200.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).toggleable(soundOn, role = Role.Switch) { setSound() }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) { Text("소리", fontSize = 16.sp, color = INK); Switch(soundOn, null) }
            if (leave != null) TextButton({ sheet = ""; tell?.invoke("leave"); leave() }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
        }
        if (sheet == "rules") Panel("놀이 방법", { sheet = "pause" }) {
            Text(RULES, fontSize = 15.sp, lineHeight = 22.sp, color = INK)
            TextButton({ sheet = "pause" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
    }
}

/** The game's pictures. */
@Composable
internal fun art() = Art(
    ImageBitmap.imageResource(R.drawable.run), ImageBitmap.imageResource(R.drawable.run2), ImageBitmap.imageResource(R.drawable.jump), ImageBitmap.imageResource(R.drawable.log), ImageBitmap.imageResource(R.drawable.stump),
    ImageBitmap.imageResource(R.drawable.acorn),
)

@Composable
private fun Round(icon: ImageVector, says: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(48.dp)) { Icon(icon, says, tint = INK) }

/** A panel over the trail. A touch beside it closes it, if it can be closed. */
@Composable
private fun Panel(title: String, close: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x99203526)).then(if (close != null) Modifier.pointerInput(close) { detectTapGestures { close() } } else Modifier).safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(24.dp)).background(PANEL).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.padding(bottom = 12.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = INK, textAlign = TextAlign.Center)
        content()
    }
}
