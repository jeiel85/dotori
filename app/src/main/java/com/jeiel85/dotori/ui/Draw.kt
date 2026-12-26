package com.jeiel85.dotori.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jeiel85.dotori.core.*
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

val INK = Color(0xFF2A2F23)
val PANEL = Color(0xFFFFFBEF)
val LEAF = Color(0xFF3E8E45)
val RED = Color(0xFFD9472F)
val VEIL = Color(0xFFF3FAEC)
val WOOD = Color(0xFF8A4A1F)
private val SKY = Color(0xFFA9DDF3)
private val SKY_LOW = Color(0xFFE6F6E2)
private val HILL_FAR = Color(0xFFB7E2AE)
private val HILL = Color(0xFF97D08B)
private val TREE = Color(0xFF74BF70)
private val TREE_LOW = Color(0xFF63B066)
private val TRUNK = Color(0xFFA98562)
private val BUSH = Color(0xFF58A552)
private val GRASS = Color(0xFF6CBB5A)
private val GRASS_LOW = Color(0xFF4F9C45)
private val SOIL = Color(0xFFB98452)
private val SOIL_LOW = Color(0xFF93643B)

class Art(val run: ImageBitmap, val run2: ImageBitmap, val jump: ImageBitmap, val log: ImageBitmap, val stump: ImageBitmap, val acorn: ImageBitmap)
/** An acorn picked up: where it was (in metres) and when. */
class Pop(val x: Float, val y: Float, val born: Float)
/** The figures 0 to 9 and the "m" after them, laid out once: the metres run are written large in the sky, and change too often to be laid out anew each time. */
class Digits(val glyphs: List<TextLayoutResult>, val m: TextLayoutResult)
/** What moves besides the run itself: the time in seconds, and whether the squirrel has set out. */
class Look(val time: Float, val started: Boolean)

/** A number between 0 and 1 that is always the same for the same two numbers. */
fun chance(a: Int, b: Int): Float { var h = a * 374761393 + b * 668265263; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65536f }

/** How the trail lies in a space, from `top` (under what is written at the top) to `bottom`. */
class Lay(val size: Size, val top: Float, val bottom: Float) {
    /** A metre on the screen: at least twelve of them are seen across, and over the ground there is room for two jumps, one on top of the other. */
    val u = min(size.width / 12f, (bottom - top) * .7f / (TOP + AGAIN * AGAIN / (2 * G) + HIGH + .3f))
    val across = size.width / u
    /** How far from the left edge the squirrel's back is. */
    val back = max(1.8f, across * .16f)
    val floor = top + (bottom - top) * .7f
    /** Where on the screen a place on the way is, when the squirrel's back is at `far`. */
    fun x(far: Float, at: Float) = (at - far + back) * u
    fun y(high: Float) = floor - high * u
}

/** How many metres the squirrel goes in one bound. */
private const val BOUND = 1.9f

internal fun DrawScope.picture(im: ImageBitmap, left: Float, top: Float, wide: Float, high: Float, alpha: Float = 1f) =
    drawImage(im, IntOffset.Zero, IntSize(im.width, im.height), IntOffset(left.toInt(), top.toInt()), IntSize(wide.toInt().coerceAtLeast(1), high.toInt().coerceAtLeast(1)), alpha = alpha)

/** The trail: the sky with the metres run, hills and trees that pass slowly, the ground that passes as fast as the squirrel runs, what is in the way, the acorns and the squirrel. */
fun DrawScope.forest(art: Art, run: Run, pops: List<Pop>, look: Look, digits: Digits?, top: Float, bottom: Float) {
    val lay = Lay(size, top, bottom); val u = lay.u; val floor = lay.floor; val far = run.far; val w = size.width
    drawRect(Brush.verticalGradient(listOf(SKY, SKY_LOW), 0f, floor), size = Size(w, floor))
    drawCircle(Color(0xFFFFF8DC).copy(alpha = .7f), u * 1.5f, Offset(w * .82f, top + u * 2f))

    for (n in 0 until 5) {
        val span = w + u * 8f; val cx = ((n * .23f + chance(n, 1) * .1f) * span - far * u * .05f - look.time * u * .06f).mod(span) - u * 4f
        val cy = top + (floor - top) * (.3f + .3f * chance(n, 2)); val r = u * (.8f + .6f * chance(n, 3))
        for (k in -1..1) drawOval(Color.White.copy(alpha = .7f), Offset(cx + k * r * .9f - r, cy - r * (if (k == 0) .75f else .5f)), Size(2 * r, r * (if (k == 0) 1.5f else 1f)))
    }
    fun hills(colour: Color, slow: Float, high: Float, wave: Float) {
        val p = Path(); p.moveTo(0f, floor); var sx = 0f
        while (sx <= w + u) { val wx = sx / u + far * slow; p.lineTo(sx, floor - u * (high + wave * (sin(wx * .23f) * .6f + sin(wx * .61f + 1.3f) * .4f))); sx += u * .5f }
        p.lineTo(w + u, floor); p.close(); drawPath(p, colour)
    }
    hills(HILL_FAR, .06f, 3.6f, 1.3f); hills(HILL, .15f, 2f, .9f)
    // Trees pass at less than half the squirrel's pace, bushes a little faster.
    val slow = .42f; val apart = 4.6f; val first = floor((far * slow - lay.back) / apart).toInt() - 1
    for (n in first..first + (lay.across / apart).toInt() + 3) {
        val tx = (n * apart + chance(n, 5) * 2.2f - far * slow + lay.back) * u; val tall = u * (3f + 2.6f * chance(n, 6)); val r = u * (1.25f + .6f * chance(n, 7)); val green = if (n and 1 == 0) TREE else TREE_LOW
        drawRect(TRUNK, Offset(tx - u * .17f, floor - tall), Size(u * .34f, tall))
        drawCircle(green, r, Offset(tx, floor - tall)); drawCircle(green, r * .78f, Offset(tx - r * .7f, floor - tall + r * .45f)); drawCircle(green, r * .78f, Offset(tx + r * .7f, floor - tall + r * .4f))
        drawCircle(Color.White.copy(alpha = .13f), r * .5f, Offset(tx - r * .3f, floor - tall - r * .35f))
    }
    val nearer = .75f; val bushes = 3.7f; val b0 = floor((far * nearer - lay.back) / bushes).toInt() - 1
    for (n in b0..b0 + (lay.across / bushes).toInt() + 3) {
        val bx = (n * bushes + chance(n, 8) * 2f - far * nearer + lay.back) * u; val r = u * (.6f + .5f * chance(n, 9))
        drawCircle(BUSH, r, Offset(bx, floor - r * .5f)); drawCircle(BUSH, r * .75f, Offset(bx + r * .9f, floor - r * .3f)); drawCircle(BUSH, r * .7f, Offset(bx - r * .85f, floor - r * .25f))
    }

    // The metres run, large and pale: over the trees (on a screen lying on its side they reach that high), behind all that is played with. (None on the title.)
    if (digits != null) {
        val text = run.metres.toString(); var wide = digits.m.size.width.toFloat(); for (c in text) wide += digits.glyphs[c - '0'].size.width
        var gx = (w - wide) / 2; val gy = top + (floor - top) * .08f
        for (c in text) { val g = digits.glyphs[c - '0']; drawText(g, Color.White, Offset(gx, gy), .85f); gx += g.size.width }
        drawText(digits.m, Color.White, Offset(gx + u * .08f, gy + digits.glyphs[0].firstBaseline - digits.m.firstBaseline), .85f)
    }

    // The ground: soil with stones in it, grass on top.
    drawRect(Brush.verticalGradient(listOf(SOIL, SOIL_LOW), floor, size.height), Offset(0f, floor), Size(w, size.height - floor))
    val deep = size.height - floor; val s0 = floor((far - lay.back) / 1.3f).toInt() - 1
    for (n in s0..s0 + (lay.across / 1.3f).toInt() + 2) {
        val px = lay.x(far, n * 1.3f + chance(n, 11)); val py = floor + u * .7f + (deep - u * 1.1f).coerceAtLeast(0f) * chance(n, 12); val s = u * (.12f + .2f * chance(n, 13))
        drawOval(if (n and 1 == 0) Color(0x30FFFFFF) else Color(0x26000000), Offset(px, py), Size(s * 2f, s))
    }
    drawRect(GRASS, Offset(0f, floor - u * .06f), Size(w, u * .42f)); drawRect(GRASS_LOW, Offset(0f, floor + u * .3f), Size(w, u * .1f))
    val blades = Path(); val t0 = floor((far - lay.back) / .8f).toInt() - 1
    for (n in t0..t0 + (lay.across / .8f).toInt() + 2) {
        val x = lay.x(far, n * .8f + chance(n, 14) * .5f); val h = u * (.14f + .16f * chance(n, 15))
        blades.moveTo(x - u * .09f, floor - u * .04f); blades.lineTo(x, floor - u * .04f - h); blades.lineTo(x + u * .09f, floor - u * .04f); blades.close()
    }
    drawPath(blades, GRASS_LOW)

    // What is in the way. (A picture is a little larger than what is run into: the log's has its leaf, the stump's its roots.)
    for (b in run.blocks) {
        val mid = lay.x(far, b.middle); if (mid > w + u * 2f || mid < -u * 2f) continue
        drawOval(Color(0x24000000), Offset(mid - (BROAD[b.kind] / 2 + .2f) * u, floor - u * .1f), Size((BROAD[b.kind] + .4f) * u, u * .26f))
        if (b.kind == LOG) { val pw = 1.85f * u; val ph = pw * art.log.height / art.log.width; picture(art.log, mid - pw / 2, floor + u * .05f - ph, pw, ph) }
        else { val ph = 1.52f * u; val pw = ph * art.stump.width / art.stump.height; picture(art.stump, mid - pw / 2, floor + u * .06f - ph, pw, ph) }
    }
    val ah = .62f * u; val aw = ah * art.acorn.width / art.acorn.height
    for (n in run.acorns) { val ax = lay.x(far, n.x); if (ax > w + u || ax < -u) continue; picture(art.acorn, ax - aw / 2, lay.y(n.y) - ah / 2 + sin(look.time * 4f + n.x * 1.7f) * u * .06f, aw, ah) }

    // The squirrel: its shadow on the ground, smaller the higher it is. After a bump it flickers for as long as nothing hurts it.
    val y = run.y; val right = lay.x(far, far + WIDE); val under = (1.3f - y * .09f).coerceAtLeast(.5f)
    drawOval(Color.Black.copy(alpha = .2f * (1f - y / 9f).coerceIn(.3f, 1f)), Offset(lay.x(far, far + WIDE / 2 - under / 2), floor - u * .03f), Size(under * u, u * .2f))
    val alpha = if (run.safe > 0f && !run.over && (look.time * 9f).toInt() % 2 == 0) .4f else 1f
    if (run.grounded) {
        // (Two pictures for running, stretched and gathered: a bound every so many metres, off the ground while it is stretched.)
        val going = look.started && !run.over; val bound = if (going) (far / BOUND).mod(1f) else 0f; val stretched = bound < .5f; val im = if (stretched) art.run else art.run2
        // (Both were made small alike: the gathered one is as much narrower as its picture is.)
        val pw = 1.95f * u * im.width / art.run.width; val ph = pw * im.height / im.width; val lift = if (going && stretched) sin(bound * 2 * PI.toFloat()) * u * .14f else 0f
        rotate(if (run.over) -22f else if (going) sin(bound * 2 * PI.toFloat()) * -3f else 0f, Offset(right - u * .5f, lay.y(.5f))) { picture(im, right + u * (if (stretched) .12f else 0f) - pw, floor + u * .04f - lift - ph, pw, ph, alpha) }
    } else {
        val pw = 1.75f * u; val ph = pw * art.jump.height / art.jump.width
        rotate(if (run.over) -22f else (-run.vy * 1.4f).coerceIn(-20f, 20f), Offset(right - u * .55f, lay.y(y + .55f))) { picture(art.jump, right + u * .1f - pw, lay.y(y) + u * .12f - ph, pw, ph, alpha) }
    }
    for (p in pops) {
        val age = look.time - p.born; if (age < 0f || age > .4f) continue; val k = age / .4f
        drawCircle(Color.White.copy(alpha = .9f * (1f - k)), u * (.25f + .55f * k), Offset(lay.x(far, p.x), lay.y(p.y)), style = Stroke(u * .09f))
    }
}
