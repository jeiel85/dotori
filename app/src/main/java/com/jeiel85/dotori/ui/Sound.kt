package com.jeiel85.dotori.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** What the trail asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    /** The squirrel jumps: from the ground, or once more in the air. */
    fun jump(second: Boolean)
    /** It lands. */
    fun land()
    /** An acorn picked up. */
    fun nut()
    /** It runs into something. */
    fun bump()
    /** The run is over. */
    fun end()
}

/** Small sounds made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var hop: Int? = null
    @Volatile private var thud: Int? = null
    @Volatile private var chime: Int? = null
    @Volatile private var knock: Int? = null
    @Volatile private var fall: Int? = null
    private var row = 0
    private var picked = 0L

    init {
        // Making the waves takes a moment on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            /** A hiss that is the same every time: a number between -1 and 1 for each sample. */
            fun hiss(t: Double) = (sin((t * RATE).toInt() * 12.9898) * 43758.5453).let { it - Math.floor(it) } * 2 - 1
            /** A soft struck note. */
            fun note(t: Double, at: Double, pitch: Double, dies: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .3 * sin(4 * PI * pitch * d)) * exp(-dies * d) * (d / .004).coerceAtMost(1.0) }
            // A hop: a note sliding up.
            hop = load("hop-v1", .16) { t -> sin(2 * PI * (400 * t + 1500 * t * t)) * exp(-20 * t) * (t / .004).coerceAtMost(1.0) * .32 }
            thud = load("thud-v1", .12) { t -> (sin(2 * PI * 92 * t) * exp(-45 * t) * .4 + hiss(t) * exp(-110 * t) * .1) * (t / .002).coerceAtMost(1.0) }
            chime = load("chime-v1", .3) { t -> note(t, 0.0, 1318.5, 16.0) * .2 + note(t, .045, 1975.5, 18.0) * .16 }
            knock = load("knock-v1", .3) { t -> (hiss(t) * exp(-65 * t) * .4 + sin(2 * PI * 128 * t) * exp(-20 * t) * .5 + sin(2 * PI * 190 * t) * exp(-30 * t) * .2) * (t / .001).coerceAtMost(1.0) }
            fall = load("fall-v1", .95) { t -> (note(t, 0.0, 523.25, 6.0) + note(t, .17, 392.0, 6.0) + note(t, .34, 329.63, 5.0)) * .24 }
        }
    }

    /** (The second jump sounds higher.) */
    override fun jump(second: Boolean) { val id = hop; if (on && id != null) pool.play(id, .55f, .55f, 1, 0, if (second) 1.4f else 1f) }
    override fun land() = play(thud, .45f)
    /** (Acorns picked up one after another sound a little higher each time.) */
    override fun nut() { val now = SystemClock.uptimeMillis(); row = if (now - picked < 500) (row + 1).coerceAtMost(5) else 0; picked = now; val id = chime; if (on && id != null) pool.play(id, .6f, .6f, 1, 0, 1f + row * .06f) }
    override fun bump() = play(knock, .7f)
    override fun end() = play(fall, .6f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 1500.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Dotori", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}
