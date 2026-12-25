package com.jeiel85.dotori.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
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
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jeiel85.dotori.R
import com.jeiel85.dotori.core.*

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var best: Best
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    private var resumed = false
    private var focused = false
    /** Whether the game is in front: resumed, and its window the one that is touched (not under the notification shade or a system dialog). */
    private var awake by mutableStateOf(false)
    /** In a build that can be debugged, what happens on the trail is also written to the log (tag "dotori"), for tools/play.py: the trail is a picture. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("dotori", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        best = Best(kept.getString("best", "").orEmpty())
        // (Dark marks over the pale sky at the top, light ones over the soil at the bottom.)
        enableEdgeToEdge(SystemBarStyle.light(0, 0), SystemBarStyle.dark(0))
        // (A debug build can be started on a way of its own, for tools/play.py: --ei seed N.)
        val seed = if (tell != null) intent.getIntExtra("seed", 0) else 0
        setContent {
            var on by remember { mutableStateOf(kept.getBoolean("sound", true)) }
            sound.on = on
            MaterialTheme(lightColorScheme(primary = LEAF, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
                Trail(best, sound, on, setSound = { on = !on; kept.edit { putBoolean("sound", on) } }, save = { kept.edit { putString("best", best.log) } }, awake = awake, seed = seed, tell = tell)
            }
        }
    }
    override fun onResume() { super.onResume(); resumed = true; awake = focused }
    override fun onPause() { resumed = false; awake = false; super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private const val RULES = "다람쥐가 숲길을 달려요. 화면을 누르면 뛰고, 공중에서 한 번 더 누르면 한 번 더 뛰어요.\n\n" +
    "통나무와 그루터기에 부딪히면 하트가 하나 줄어요. 부딪힌 뒤 잠깐은 다시 부딪히지 않아요. 세 번 부딪히면 끝나요.\n\n" +
    "달릴수록 조금씩 빨라져요.\n\n" +
    "점수는 달린 거리(1m에 1점)에 도토리 하나마다 10점을 더한 값이에요. 높이 뜬 도토리는 두 번 뛰어야 닿아요."
/** How long after the last bump the end panel comes, in seconds. */
private const val END = .9f

/**
 * The whole trail: the hearts left and the acorns picked up on top, and the way, where a touch anywhere sets the squirrel off and then makes it jump.
 * `awake` is whether it is in front. `seed` (if not 0) is the way to begin with. `open`, `at`, `paused`, `record` and `frozen` are for drawing it as a picture:
 * a panel that is open ("rules" or none), a run under way or over, the run held, whether it beat the best, and nothing moving by itself.
 * `tell`, if given, is told what happens as it happens (see MainActivity.tell): "start", "jump 1" or "jump 2" (which jump), "land", "nut 3" (acorns so far), "bump 2" (hearts left),
 * "over 230 180 5" (score, metres, acorns), "held", "resumed", "again".
 */
@Composable
fun Trail(best: Best, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: () -> Unit, awake: Boolean = true, seed: Int = 0, open: String = "", at: Run? = null,
          paused: Boolean = false, record: Boolean = false, frozen: Boolean = false, tell: ((String) -> Unit)? = null) {
    var game by remember { mutableStateOf(at ?: Run(if (seed != 0) seed else (System.nanoTime() % 100000).toInt() + 1)) }
    var beat by remember { mutableIntStateOf(0) }
    // What moves, read only where things are drawn: the time in seconds. The rings where acorns were picked up; when the run ended.
    var clock by remember { mutableFloatStateOf(10f) }
    val pops = remember { ArrayList<Pop>() }
    val marks = remember { floatArrayOf(-9f) }
    var started by remember { mutableStateOf(at != null && at.time > 0f) }
    var held by remember { mutableStateOf(paused) }
    var shown by remember { mutableStateOf(game.over) }
    var fresh by remember { mutableStateOf(record) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    val art = Art(ImageBitmap.imageResource(R.drawable.run), ImageBitmap.imageResource(R.drawable.jump), ImageBitmap.imageResource(R.drawable.log), ImageBitmap.imageResource(R.drawable.stump), ImageBitmap.imageResource(R.drawable.acorn))
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val digits = remember(measurer, density) {
        Digits((0..9).map { measurer.measure("$it", TextStyle(fontSize = 60.sp, fontWeight = FontWeight.Black)) }, measurer.measure("m", TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold)))
    }

    // (The run is not something Compose watches: whatever changes what is shown as words counts `beat` up, and it is read here, after it.)
    val g = beat.let { game }
    val over = g.over; val running = started && !over
    // (What is said of the run is taken out here, as numbers: a description that only held the run itself would be taken for unchanged, and what is read out would stay as it was.)
    val lives = g.lives; val nuts = g.nuts; val metres = g.metres
    val still = sheet != "" || !awake || frozen || held || !started || (over && shown)

    /** Held: nothing moves until the player says to go on. */
    fun hold() { if (started && !game.over && !held) { held = true; tell?.invoke("held") } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { hold() }
    LaunchedEffect(awake) { if (!awake) hold() }

    LaunchedEffect(still, game) {
        if (still) return@LaunchedEffect
        var last = 0L; var owed = 0f
        while (true) {
            val now = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f); last = now
            clock += passed
            val q = game
            if (q.over) { if (!shown && clock - marks[0] >= END) shown = true; continue }
            owed += passed * TICKS; var did = 0
            while (owed >= 1f) {
                owed -= 1f; val d = q.tick(); did = did or d
                if (d and NUT != 0) pops += Pop(q.gotX, q.gotY, clock)
                // (Told tick by tick: a landing and a jump made on it are one tick, and two things can happen within one frame.)
                if (tell != null && d != 0) { if (d and LANDED != 0) tell("land"); if (d and JUMPED != 0) tell("jump 1"); if (d and NUT != 0) tell("nut ${q.nuts}"); if (d and BUMP != 0) tell("bump ${q.lives}") }
            }
            if (pops.isNotEmpty()) pops.removeAll { clock - it.born > .4f }
            if (did != 0) {
                if (did and JUMPED != 0) sound.jump(false) else if (did and LANDED != 0) sound.land()
                if (did and NUT != 0) sound.nut()
                if (did and OVER != 0) { marks[0] = clock; sound.bump(); sound.end(); fresh = best.note(q.score, q.metres, q.nuts); save(); tell?.invoke("over ${q.score} ${q.metres} ${q.nuts}") }
                else if (did and BUMP != 0) sound.bump()
                if (did and (NUT or BUMP or OVER) != 0) beat++
            }
        }
    }

    /** A finger put down: the first sets the squirrel off, each one after that is a jump. */
    val tap by rememberUpdatedState {
        val q = game
        // (While a panel is up or the run is held, a touch beside the panel does nothing.)
        if (sheet == "" && !held && !q.over) {
            if (!started) { started = true; tell?.invoke("start") }
            else { val second = !q.grounded; if (q.jump()) { sound.jump(second); tell?.invoke("jump ${q.jumps}") } }
        }
    }
    fun again() { game = Run((System.nanoTime() % 100000).toInt() + 1); pops.clear(); shown = false; fresh = false; held = false; started = false; tell?.invoke("again"); beat++ }

    BackHandler(sheet == "rules") { sheet = "" }
    // (Back while running holds the run rather than leaving it.)
    BackHandler(sheet == "" && running && !held) { hold() }

    Box(Modifier.fillMaxSize()) {
        val top = with(density) { WindowInsets.safeDrawing.getTop(this) + 60.dp.toPx() }; val foot = with(density) { WindowInsets.safeDrawing.getBottom(this).toFloat() }
        Canvas(
            Modifier.fillMaxSize()
                .semantics { contentDescription = "숲길. 달린 거리 ${metres}미터" }
                .pointerInput(Unit) {
                    // (Every finger that comes down counts, also while another still rests on the screen: thumbs take turns.)
                    awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); for (c in e.changes) if (c.changedToDown()) { tap(); c.consume() } } }
                },
        ) { forest(art, game, pops, Look(clock, started), digits, top, size.height - foot) }

        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x66FFFFFF)).padding(horizontal = 8.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = "남은 하트 ${lives}개" }) {
                    for (i in 0 until LIVES) Icon(if (i < lives) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, null, Modifier.size(20.dp), tint = if (i < lives) RED else INK.copy(alpha = .4f))
                }
                Row(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x66FFFFFF)).padding(horizontal = 8.dp, vertical = 4.dp).clearAndSetSemantics { contentDescription = "도토리 ${nuts}개" }, verticalAlignment = Alignment.CenterVertically) {
                    Image(art.acorn, null, Modifier.size(24.dp))
                    Text("$nuts", Modifier.padding(start = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = INK, maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.weight(1f))
                if (running && !held) Round(Icons.Outlined.Pause, "잠깐 멈춤") { hold() }
                Round(Icons.AutoMirrored.Outlined.HelpOutline, "놀이 방법") { hold(); sheet = "rules" }
                Round(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", setSound)
            }
            if (!started && !over && sheet == "") Text(
                if (best.runs == 0) "화면을 누르면 달리기 시작해요\n달리는 동안 누르면 뛰고, 공중에서 한 번 더 뛸 수 있어요" else "화면을 누르면 달리기 시작해요",
                Modifier.align(Alignment.Center).padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp)).background(PANEL.copy(alpha = .95f)).padding(horizontal = 16.dp, vertical = 9.dp),
                fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = INK, textAlign = TextAlign.Center,
            )
        }

        if (over && shown && sheet == "") Panel("${g.score}점", null) {
            Text("달린 거리 ${g.metres}m · 도토리 ${g.nuts}개", fontSize = 15.sp, color = INK)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("최고 ${best.most}점", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
                if (fresh) Text("새 기록", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(RED).padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Button({ again() }, Modifier.padding(top = 16.dp).heightIn(min = 52.dp).widthIn(min = 180.dp)) { Text("다시 달리기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        }
        if (held && !over && sheet == "") Panel("잠깐 멈춤", null) {
            Button({ held = false; tell?.invoke("resumed") }, Modifier.heightIn(min = 52.dp).widthIn(min = 180.dp)) { Text("이어 달리기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        }
        if (sheet == "rules") Panel("놀이 방법", { sheet = "" }) {
            Text(RULES, fontSize = 15.sp, lineHeight = 22.sp, color = INK)
            TextButton({ sheet = "" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
    }
}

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
