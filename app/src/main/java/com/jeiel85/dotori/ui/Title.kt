package com.jeiel85.dotori.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.dotori.R
import com.jeiel85.dotori.shop.Ads
import kotlinx.coroutines.flow.first

private val CREAM = Color(0xFFFFF4DA)
private val BARK = Color(0xFF4A230B)
/** How high the pieces of the sign are for each part of their width: the board with the name, a board of the menu, the whole foot. */
private const val NAME = 329f / 640
private const val BOARD = 138f / 640
private const val FOOT = 164f / 640
/** What the band of ads takes up at the foot of the screen, and a little air. */
private val BAND = 66.dp

/** One board of the menu: what is written on it, and what a touch does. */
internal class Way(val text: String, val first: Boolean, val go: () -> Unit)

/**
 * The title: a signpost planted on the trail (which is drawn under this), with the game's name on its top board and a board for each thing of the menu. It drops into the ground from above.
 * `post` is what it does (see Post): run past, it moves away as the ground does, and `gone` is called when it is out of sight. `shown` is false while a page is open: it is pulled up meanwhile.
 * On a screen lying on its side there are two posts, one with the name and one with the menu. The best so far is written on the soil. `frozen` draws it standing, for a picture.
 */
@Composable
fun Title(best: Record, walk: Walk, post: Post, shown: Boolean, sound: Sounds, ads: Ads, frozen: Boolean = false, start: () -> Unit, resume: () -> Unit, show: (String) -> Unit, gone: () -> Unit) {
    if (post == Post.Gone) return
    val live = post == Post.Stands && shown
    // (Run past, the sign keeps the boards it had.)
    val going = remember { booleanArrayOf(false) }; if (post == Post.Stands) going[0] = walk.under
    val menu = buildList {
        if (going[0]) { add(Way("이어 하기", true, resume)); add(Way("새로 하기", false, start)) } else add(Way("게임 시작", true, start))
        add(Way("놀이 방법", false) { show("how") }); add(Way("설정", false) { show("settings") }); add(Way("만든 이들", false) { show("credits") })
    }
    // How far down the sign is: 0 above the screen, 1 in the ground.
    val down = remember { Animatable(if (frozen && shown) 1f else 0f) }
    if (!frozen) LaunchedEffect(post, shown) {
        if (post == Post.Passes) return@LaunchedEffect
        if (live) { down.animateTo(1f, tween(300)); sound.land(); down.animateTo(1f, spring(.35f, 700f), initialVelocity = .5f) } else { down.animateTo(0f, tween(240)); if (post == Post.Lifts) gone() }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current; val high = maxHeight; val across = maxWidth; val wide = across > high
        val top = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }; val foot = with(density) { WindowInsets.safeDrawing.getBottom(this).toDp() }; val band = if (ads.on) BAND else 8.dp
        // (The same trail as the one under this: laid out by the same rule.)
        val lay = with(density) { Lay(Size(across.toPx(), high.toPx()), (top + HEAD).toPx(), (high - foot).toPx()) }; val floor = with(density) { lay.floor.toDp() }
        if (post == Post.Passes) LaunchedEffect(Unit) { snapshotFlow { walk.clock }.first { walk.run.far * lay.u > lay.size.width }; gone() }
        val move = Modifier.graphicsLayer {
            if (post == Post.Passes) { walk.clock; translationX = -walk.run.far * lay.u } else translationY = (down.value - 1f) * size.height
        }
        val boards = menu.size * BOARD
        Box(Modifier.fillMaxSize().then(move)) {
            if (wide) {
                val ground = high - foot - band; val room = ground - top - 6.dp
                val w = minOf(across * .36f, 330.dp, room / (boards + .1f)); val name = minOf(across * .36f, 330.dp, room / (NAME + .1f))
                Sign(name, room * .92f, Modifier.align(Alignment.TopStart).offset(across * .41f - name / 2, ground - room * .92f), true, emptyList(), live)
                Sign(w, room, Modifier.align(Alignment.TopStart).offset(across * .77f - w / 2, ground - room), false, menu, live)
            } else {
                // It stands where the squirrel runs, if its boards are then high enough to be touched; if not, nearer, at the foot of the screen, which leaves it more room.
                fun fits(room: Dp) = minOf(across * .87f, 352.dp, room / (NAME + boards + .1f))
                val far = floor + 4.dp - top - 6.dp; val near = high - foot - band - top - 6.dp; val close = fits(far) * BOARD < 50.dp
                val room = if (close) near else far
                Sign(fits(room), room, Modifier.align(Alignment.TopCenter).offset(y = top + 6.dp), true, menu, live)
                if (!close && best.runs > 0) Text(
                    "최고 ${best.most}점 · 가장 멀리 ${best.farthest}m", Modifier.align(Alignment.TopCenter).offset(y = floor + 30.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CREAM,
                    style = TextStyle(shadow = Shadow(BARK, Offset(0f, 2f), 5f)), textAlign = TextAlign.Center,
                )
            }
        }
        if (post == Post.Stands) Box(Modifier.align(Alignment.BottomCenter).safeDrawingPadding()) { if (shown) ads.Banner(Modifier) }
    }
}

/** A signpost `room` high and `w` wide, standing on the bottom of its room: the board with the name (if `name`), the boards of the menu, and as much of the foot as is left. */
@Composable
internal fun Sign(w: Dp, room: Dp, modifier: Modifier, name: Boolean, menu: List<Way>, live: Boolean) = Column(modifier.size(w, room), verticalArrangement = Arrangement.Bottom) {
    if (name) Box(Modifier.size(w, w * NAME)) {
        Image(ImageBitmap.imageResource(R.drawable.sign_name), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Box(Modifier.fillMaxSize().padding(top = w * NAME * .3f), contentAlignment = Alignment.Center) { Name(w * .125f) }
    }
    val planks = listOf(ImageBitmap.imageResource(R.drawable.sign_a), ImageBitmap.imageResource(R.drawable.sign_b), ImageBitmap.imageResource(R.drawable.sign_c))
    for ((i, way) in menu.withIndex()) Plank(way, planks[i % 3], w, live)
    val post = ImageBitmap.imageResource(R.drawable.sign_foot); val left = room - w * (if (name) NAME else 0f) - w * BOARD * menu.size.toFloat()
    // (Only its lower part, if there is no room for all of it: the end that goes into the ground has a shadow.)
    Canvas(Modifier.size(w, minOf(left, w * FOOT).coerceAtLeast(0.dp))) {
        val part = (size.height / (size.width * FOOT)).coerceIn(0f, 1f); val from = (post.height * (1 - part)).toInt()
        if (size.height > 0f) drawImage(post, IntOffset(0, from), IntSize(post.width, post.height - from), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()))
    }
}

/** The game's name, cut into the wood and filled with cream. */
@Composable
internal fun Name(letter: Dp) = with(LocalDensity.current) { letter.toSp() }.let {
    Text("도토리 달리기", Modifier.clearAndSetSemantics { contentDescription = "도토리 달리기"; heading() }, fontSize = it, lineHeight = it * 1.2f, fontWeight = FontWeight.Black, color = CREAM, maxLines = 1, softWrap = false, style = TextStyle(shadow = Shadow(BARK, Offset(0f, -3f), 3f)))
}

/** A board of the menu. The first is of lighter wood, with an acorn before its words. Touched, it gives a little. */
@Composable
private fun Plank(way: Way, wood: ImageBitmap, w: Dp, live: Boolean) {
    val h = w * BOARD; val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState()
    // (No larger than the board, however large the letters of the system are set.)
    val letters = with(LocalDensity.current) { minOf((if (way.first) 21.sp else 18.sp).toDp(), h * .4f).toSp() }
    Box(Modifier.size(w, h).graphicsLayer { if (pressed) { scaleX = .97f; scaleY = .97f } }, contentAlignment = Alignment.Center) {
        Image(wood, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, colorFilter = if (way.first) LIGHT else null)
        Row(
            // (Run past or pulled up, it is no longer a button: a touch there is the trail's.)
            Modifier.fillMaxHeight().fillMaxWidth(.76f).then(if (live) Modifier.clickable(touch, null, role = Role.Button, onClick = way.go) else Modifier),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            if (way.first) Image(ImageBitmap.imageResource(R.drawable.acorn), null, Modifier.padding(end = 8.dp).size(h * .44f))
            Text(way.text, fontSize = letters, fontWeight = if (way.first) FontWeight.Black else FontWeight.Bold, color = if (way.first) BARK else CREAM, maxLines = 1, softWrap = false, style = if (way.first) TextStyle() else TextStyle(shadow = Shadow(BARK, Offset(0f, 2f), 3f)))
        }
    }
}
private val LIGHT = ColorFilter.lighting(Color(0xFFFFFFFF), Color(0xFF4A5A3C))
