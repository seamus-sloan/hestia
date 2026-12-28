package com.sloan.hestia

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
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
    private var leftAlone = false
    private var pluggedIn = true
    private val battery = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            pluggedIn = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            keepScreenOn()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ContextCompat.registerReceiver(this, battery, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        keepScreenOn()
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val file = File(filesDir, "config.json")
        val store = CredentialStore(read = { file.takeIf(File::exists)?.readText() }, write = file::writeText)
        setContent {
            HestiaApp(store, volumeButtons, onLeftAlone = {
                leftAlone = it
                keepScreenOn()
            })
        }
    }

    override fun onDestroy() {
        unregisterReceiver(battery)
        super.onDestroy()
    }

    /** Lets the screen turn off by itself only on battery and once nobody needs it. */
    private fun keepScreenOn() {
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (pluggedIn || !leftAlone) window.addFlags(flag) else window.clearFlags(flag)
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
