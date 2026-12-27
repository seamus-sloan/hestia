package com.sloan.hestia

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sloan.hestia.ui.HestiaApp
import com.sloan.hestia.ui.VolumeButtons
import java.io.File

/** A held button repeats about 20 times a second, which would shoot the volume up. */
private const val REPEATS_PER_STEP = 4

class MainActivity : ComponentActivity() {
    private val volumeButtons = VolumeButtons()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val file = File(filesDir, "config.json")
        val store = CredentialStore(read = { file.takeIf(File::exists)?.readText() }, write = file::writeText)
        setContent { HestiaApp(store, volumeButtons) }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val step = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> 1
            KeyEvent.KEYCODE_VOLUME_DOWN -> -1
            else -> return super.dispatchKeyEvent(event)
        }
        val turn = volumeButtons.turn ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount % REPEATS_PER_STEP == 0) turn(step)
        return true
    }
}
