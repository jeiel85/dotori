package com.jeiel85.dotori.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.dotori.R
import com.jeiel85.dotori.core.*
import com.jeiel85.dotori.shop.Offer
import com.jeiel85.dotori.shop.Shop
import com.jeiel85.dotori.shop.Why

private const val POLICY = "https://jeiel85.github.io/dotori/privacy.html"
private val FAINT = Color(0xFF6B6350)
private val LINE = Color(0xFFEDE3CB)

/** A page: a notice in a wooden frame, put up in front of the trail. What it holds scrolls. */
@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(
    // (A touch beside the notice takes it down.)
    Modifier.fillMaxSize().pointerInput(close) { detectTapGestures { close() } }.safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PANEL).border(7.dp, WOOD, RoundedCornerShape(18.dp)).padding(7.dp).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name },
    ) {
        Box(Modifier.fillMaxWidth().background(WOOD.copy(alpha = .12f)).heightIn(min = 54.dp).padding(start = 18.dp, end = 4.dp)) {
            Text(name, Modifier.align(Alignment.CenterStart).padding(end = 52.dp).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.Black, color = INK)
            IconButton(close, Modifier.align(Alignment.CenterEnd).size(48.dp)) { Icon(Icons.Outlined.Close, "닫기", tint = INK) }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 18.dp), content = content)
    }
}

/** A part of a page: nothing but its words, one under the other. */
@Composable
private fun Plate(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth(), content = content)
@Composable
private fun Head(text: String) = Row(Modifier.padding(top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Image(ImageBitmap.imageResource(R.drawable.acorn), null, Modifier.size(18.dp)); Text(text, Modifier.padding(start = 6.dp).semantics { heading() }, fontSize = 15.sp, fontWeight = FontWeight.Black, color = WOOD)
}

// ---------------------------------------------------------------- how to play

/** How to play: a small trail on which the squirrel is made to jump as it should be, with a ring wherever the screen would be touched; and under it what there is on the way. */
@Composable
fun How(frozen: Boolean = false, close: () -> Unit) = Page("놀이 방법", close) {
    val art = art()
    Spacer(Modifier.height(14.dp)); Shown(art, frozen)
    Told({ Finger() }, "화면을 누르면 뛰어요", "어디를 눌러도 돼요. 공중에서 한 번 더 누르면 한 번 더 뛰어요.")
    Told({ Image(art.log, null, Modifier.width(30.dp)); Image(art.stump, null, Modifier.height(38.dp)) }, "부딪히면 하트가 줄어요", "하트는 세 개예요. 부딪힌 뒤 잠깐은 다시 부딪히지 않고, 세 번 부딪히면 끝나요.")
    Told({ Image(art.acorn, null, Modifier.size(38.dp)) }, "도토리 하나에 10점", "높이 뜬 도토리는 두 번 뛰어야 닿아요.")
    Told({ Text("1m", fontSize = 22.sp, fontWeight = FontWeight.Black, color = WOOD) }, "1m 달릴 때마다 1점", "달릴수록 조금씩 빨라져요.")
}

@Composable
private fun Told(sign: @Composable RowScope.() -> Unit, name: String, text: String) = Row(Modifier.fillMaxWidth().padding(top = 16.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
    Row(Modifier.width(66.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom, content = sign)
    Column(Modifier.padding(start = 12.dp)) { Text(name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK); Text(text, Modifier.padding(top = 2.dp), fontSize = 15.sp, lineHeight = 21.sp, color = FAINT) }
}
@Composable
private fun Finger() = Canvas(Modifier.size(36.dp)) { drawCircle(RED, size.width * .2f); drawCircle(RED.copy(alpha = .45f), size.width * .42f, style = Stroke(size.width * .07f)) }

/** The small trail: a run that steers itself (see Run.steer). Every time it jumps, a ring shows the touch. */
@Composable
private fun Shown(art: Art, frozen: Boolean) {
    val walk = remember { Walk(Run(if (frozen) 7 else (System.nanoTime() % 1000).toInt() + 1), true).also { if (frozen) { var n = 0; while (n++ < 40 * TICKS && !(it.run.jumps == 2 && it.run.vy < 6f)) { it.run.steer(); it.run.tick() } } } }
    val pops = remember { ArrayList<Pop>() }; val touch = remember { floatArrayOf(if (frozen) walk.clock - .12f else -9f) }
    if (!frozen) LaunchedEffect(Unit) {
        var last = 0L; var owed = 0f
        while (true) {
            val now = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f); last = now
            walk.clock += passed; owed += passed * TICKS
            while (owed >= 1f) { owed -= 1f; if (walk.run.steer()) touch[0] = walk.clock; if (walk.run.tick() and NUT != 0) pops += Pop(walk.run.gotX, walk.run.gotY, walk.clock) }
            pops.removeAll { walk.clock - it.born > .4f }
        }
    }
    // (On a low screen it is a lower strip, so that the words under it are seen too.)
    Canvas(Modifier.fillMaxWidth().aspectRatio(if (LocalConfiguration.current.screenHeightDp < 480) 3.2f else 1.75f).clip(RoundedCornerShape(12.dp)).semantics { contentDescription = "다람쥐가 통나무와 그루터기를 뛰어넘으며 달리는 모습" }) {
        forest(art, walk.run, pops, Look(walk.clock, true), null, 0f, size.height)
        val age = walk.clock - touch[0]; val at = Offset(size.width * .86f, size.height * .85f); val u = size.height * .09f
        if (age < .3f) { drawCircle(RED, u * .55f, at); drawCircle(RED.copy(alpha = 1f - age / .3f), u * (.7f + 2f * age), at, style = Stroke(u * .16f)) } else drawCircle(Color.White.copy(alpha = .75f), u * .45f, at)
    }
}

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, taking the ads away for good (`buy` opens Play's sheet), and the best so far, which can be wiped (`wipe`).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, best: Record, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }
    Plate { Toggle("소리", taste.sound) { taste.sound(it) }; HorizontalDivider(color = LINE); Toggle("진동", taste.feel) { taste.feel(it) } }

    Head("기록")
    Plate {
        if (best.runs > 0) Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)) { Count("최고 점수", "${best.most}점"); Count("가장 멀리", "${best.farthest}m"); Count("도토리", "${best.nuts}개"); Count("달린 횟수", "${best.runs}번") }
        else Text("아직 기록이 없어요", Modifier.padding(top = 14.dp), fontSize = 15.sp, color = INK)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = best.runs > 0) { Text("기록 지우기", fontSize = 15.sp, color = if (best.runs > 0) RED else FAINT.copy(alpha = .5f)) }
    }

    Head("광고")
    Plate {
        val offer = shop.offer
        Text("광고 영구 제거", Modifier.padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 14.sp, lineHeight = 20.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = LEAF); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK)
            }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("${offer.price}에 사기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LINE).padding(horizontal = 12.dp, vertical = 10.dp), fontSize = 14.sp, color = INK,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.heightIn(min = 48.dp)) { Text("구매 복원", fontSize = 15.sp, color = INK) } else Spacer(Modifier.height(2.dp))
    }
    Policy()
    Text("버전 $version", Modifier.fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") }, text = { Text("최고 점수와 달린 횟수가 모두 지워져요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = RED) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = INK) } }, containerColor = PANEL,
    )
}

/** A number of the record over what it counts. */
@Composable
private fun RowScope.Count(what: String, number: String) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
    // (Set by the line the letters stand on: with and without Hangul in it a line is not as high.)
    Text(number, Modifier.paddingFromBaseline(top = 22.sp), fontSize = 19.sp, fontWeight = FontWeight.Black, color = INK, maxLines = 1); Text(what, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = FAINT, textAlign = TextAlign.Center)
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text("개인정보처리방침", fontSize = 15.sp, color = INK) }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = INK, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 16.sp, color = INK); Switch(on, null) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(250.dp).height(250.dp * 329 / 640)) {
            Image(ImageBitmap.imageResource(R.drawable.sign_name), null, Modifier.fillMaxSize()); Box(Modifier.fillMaxSize().padding(top = 38.dp), contentAlignment = Alignment.Center) { Name(31.dp) }
        }
        Text("버전 $version", Modifier.padding(top = 12.dp), fontSize = 13.sp, color = FAINT)
    }
    Head("만든 곳")
    Plate { Line("기획 · 개발", "EL Studio"); HorizontalDivider(color = LINE); Line("그림", "이미지 생성 AI로 그렸어요"); HorizontalDivider(color = LINE); Line("소리", "게임 안에서 만들어 내는 소리예요") }
    Head("쓰인 것들")
    Plate {
        Line("Jetpack Compose · AndroidX", "Apache License 2.0"); HorizontalDivider(color = LINE); Line("Kotlin · kotlinx.coroutines", "Apache License 2.0"); HorizontalDivider(color = LINE)
        Line("Google Mobile Ads SDK", "Google"); HorizontalDivider(color = LINE); Line("Google Play Billing Library", "Google")
    }
    Text("© 2026 EL Studio", Modifier.padding(top = 20.dp).fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)
}

@Composable
private fun Line(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
}
