package com.jeiel85.dotori.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import com.jeiel85.dotori.core.Best
import com.jeiel85.dotori.core.Breaks
import com.jeiel85.dotori.shop.NoAds
import com.jeiel85.dotori.shop.PlayAds
import com.jeiel85.dotori.shop.PlayShop

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var best: Best
    private lateinit var shop: PlayShop
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    private var resumed = false
    private var focused = false
    private var asked = false
    /** Whether the game is in front: resumed, and its window the one that is touched (not under the notification shade, a system dialog or an ad). */
    private var awake by mutableStateOf(false)
    /** In a build that can be debugged, what happens is also written to the log (tag "dotori"), for tools/play.py: the trail is a picture. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("dotori", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        best = Best(kept.getString("best", "").orEmpty())
        shop = PlayShop(this, kept, tell)
        bars(true)
        // (A debug build can be started on the trail, on a way of its own, for tools/play.py: --ei seed N; and without ads, so that none comes between its touches: --ez ads false;
        // or with a full-screen ad due after the very first run, to see one: --ez eager true.)
        val seed = if (tell != null) intent.getIntExtra("seed", 0) else 0
        val ads = if (tell != null && !intent.getBooleanExtra("ads", true)) NoAds else PlayAds(this, { shop.free }, if (tell != null && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell)
        val taste = Taste(kept.getBoolean("sound", true), kept.getBoolean("feel", true)) { name, on -> kept.edit { putBoolean(name, on) } }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            sound.on = taste.sound
            MaterialTheme(lightColorScheme(primary = LEAF, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
                App(
                    best, sound, taste, shop, ads, save = { kept.edit { putString("best", best.log) } }, buy = { shop.buy(this) }, version = version, awake = awake,
                    first = if (seed != 0) Screen.Play else Screen.Logo, seed = seed, bars = ::bars, tell = tell,
                )
            }
        }
    }
    /** The marks of the system's bars: light ones on the studio's mark, which is dark; over the trail dark ones at the top, on the sky, and light ones at the foot, on the soil. */
    private fun bars(dark: Boolean) = enableEdgeToEdge(if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0), SystemBarStyle.dark(0))
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); resumed = true; awake = focused; if (asked) shop.ask(); asked = true }
    override fun onPause() { resumed = false; awake = false; super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { shop.close(); sound.release(); super.onDestroy() }
}
