package com.jeiel85.dotori

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.jeiel85.dotori.core.Bot
import com.jeiel85.dotori.core.Rules
import com.jeiel85.dotori.core.Thumb
import com.jeiel85.dotori.view.Bare
import com.jeiel85.dotori.view.Game
import com.jeiel85.dotori.view.Over
import java.util.zip.Deflater
import kotlin.random.Random

private val SIZE = (System.getenv("SIZE") ?: "540x1200").split("x").map { it.toInt() }
private val WIDE = SIZE[0]
private val TALL = SIZE[1]

/**
 * No words: the game in a window. "film <folder> <seed> <from> <until> <every> [land]": the game plays itself without a window,
 * and what is seen between two moments (in seconds) is saved every so many seconds, 540x1200 each (or as large as SIZE=1080x1920 in the environment says). With a land, the moments count from when it came there.
 * "monkey <seed> <minutes>": everything is pressed at random, to see whether something breaks (Monkey.kt).
 * "pages <folder>": every screen once, as after some runs.
 */
fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration(); config.setTitle("도토리 달리기")
    if (args.isEmpty()) { config.setWindowedMode(486, 1080); config.setForegroundFPS(60); Lwjgl3Application(Game(Bare("desktop", false)), config); return }
    config.setInitialVisible(false); config.setWindowedMode(270, 600); config.disableAudio(true)
    if (args[0] == "monkey") monkey(args[1].toInt(), args[2].toFloat(), "2;7420;3;8;99999;1,2,0,1,0;90,86,82,0,74,70,66,62,0,54,50,46,42,0,34,30,26,22,0,14,10,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0;2,1,0,1,0,3,0,1,1", WIDE, TALL, config) else if (args[0] == "pages") pages(args[1], config) else film(args[1], args[2].toInt(), args[3].toFloat(), args[4].toFloat(), args[5].toFloat(), args.getOrNull(6)?.toInt() ?: 0, config)
}
/** The hand that plays. */
private class Hand(val game: Game, seed: Int) { private val thumb = Thumb(Bot.SKILLED, Random(seed)); fun step(dt: Float) { val f = game.field ?: return; if (game.over == Over.NONE && !f.run.lost) { var t = 0f; while (t < dt) { thumb.step(f.run, Rules.STEP); t += Rules.STEP } } } }
private fun shoot(buffer: FrameBuffer, path: String) { buffer.begin(); val p = Pixmap.createFromFrameBuffer(0, 0, WIDE, TALL); buffer.end(); PixmapIO.writePNG(FileHandle(path), p, Deflater.BEST_SPEED, true); p.dispose() }

private fun film(out: String, seed: Int, from: Float, until: Float, every: Float, land: Int, config: Lwjgl3ApplicationConfiguration) {
    val game = Game(Bare()).also { it.seed = seed; it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            game.start(); val run = game.field!!.run; val hand = Hand(game, seed); val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0; var next = from; var t = 0f
            // (Up to the land asked for only the game goes on, unseen.)
            while (run.land < land && !run.lost) { hand.step(1f / 60); game.field!!.step(1f / 60) }
            while (t < until && !run.lost) { hand.step(1f / 60); buffer.begin(); game.render(); buffer.end(); if (t >= next) { next += every; shoot(buffer, "$out/%03d.png".format(n++)) }; t += 1f / 60 }
            println("$n pictures, land ${run.land}, size ${run.size}, ${if (run.lost) "lost" else "rolling"}, broken ${run.crushed}, row ${run.bestRow}"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}

private fun pages(out: String, config: Lwjgl3ApplicationConfiguration) {
    val things = List(42) { if (it < 21 && it % 5 != 3) 90 - it * 4 else 0 }.joinToString(","); val host = Bare("0.3.0").also { it.write("save", "2;7420;3;8;214;1,2,0,1,0;$things;2,1,0,1,0,3,0,1,1"); it.write("goals", "1;1,1,1,1,1,0,1,0,0" + ",0".repeat(21) + ";5,7,8;0,2,0") }
    val game = Game(host).also { it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL; it.seed = 11 }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0; val hand = Hand(game, 3)
            fun wait(s: Float, play: Boolean = false) { var t = 0f; while (t < s) { if (play) hand.step(1f / 60); buffer.begin(); game.render(); buffer.end(); t += 1f / 60 } }
            fun shot(name: String, after: Float = 1f) { wait(after); shoot(buffer, "$out/%02d-$name.png".format(n++)) }
            shot("logo", .7f); wait(1.9f); shot("title")
            for (o in listOf(Over.SHED, Over.GOALS, Over.BOOK, Over.SETTINGS, Over.HOW, Over.CREDITS)) { game.show(o); shot(o.name.lowercase(), .3f) }
            game.show(Over.BOOK); wait(.2f); repeat(7) { game.ui.tap("뒤 쪽"); wait(.1f) }; shot("riders", .2f)
            game.show(Over.NONE); wait(.1f); game.ui.tap("게임 시작"); wait(9f, true); game.show(Over.PAUSE); shot("pause", .3f); game.show(Over.NONE); wait(14f, true)
            val run = game.field!!.run; var t = 0f; while (!run.lost && t < 120f) { wait(.5f); t += .5f }; shot("lost", 1.6f); game.ui.tap("끝내기"); shot("result", 1.4f); println("$n pages"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}
