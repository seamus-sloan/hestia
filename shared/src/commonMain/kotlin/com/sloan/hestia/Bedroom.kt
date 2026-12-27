package com.sloan.hestia

import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.SmartTv
import com.sloan.hestia.library.ProjectorPlayer
import io.ktor.http.Url
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

private val WAKE = ServiceCall("button", "press", Env.BEDROOM_TV_WAKE_BUTTON)
private val TURN_OFF = ServiceCall("media_player", "turn_off", Env.BEDROOM_TV)
private val WAKE_TIMEOUT = 45.seconds
private val START_TIMEOUT = 60.seconds
private val CHECK_INTERVAL = 1.seconds
private const val APP_CHECKS = 10

/** Jellyfin on the TV takes up to eight seconds to say what it plays. */
private const val PLAY_CHECKS = 12

/** Runs the bedroom's TV: movies from the shelf to the screen, whatever app it was showing. */
class Bedroom(private val gear: Gear, private val tv: SmartTv, private val jellyfin: ProjectorPlayer) : Stage {
    override suspend fun switchTo(mode: Mode) {
        if (mode != Mode.Off) wake() else if (tv.isOn()) gear.call(TURN_OFF)
    }

    override suspend fun play(itemId: String, from: Duration) = start { tryToPlay(itemId, from) }

    /** The TV doesn't tell which video YouTube is on, so this only makes sure of the app. */
    override suspend fun watch(address: String) = start {
        tv.openVideo(videoId(address))
        appears(App.YouTube)
    }

    override suspend fun open(app: App) = start { show(app) }

    private suspend fun start(attempt: suspend () -> Boolean) {
        wake()
        withTimeoutOrNull(START_TIMEOUT) {
            while (!succeeds(attempt)) delay(CHECK_INTERVAL)
        } ?: throw GearException("It didn't start on the TV")
    }

    /** The TV refuses apps for a while after waking, and Jellyfin forgets a session when its app comes back. */
    private suspend fun succeeds(attempt: suspend () -> Boolean) = try {
        attempt()
    } catch (e: IOException) {
        if (e is StatusException && e.status == 401) throw e
        false
    }

    private suspend fun wake() {
        withTimeoutOrNull(WAKE_TIMEOUT) {
            while (!tv.isOn()) {
                gear.call(WAKE)
                delay(CHECK_INTERVAL)
            }
        } ?: throw GearException("The TV didn't wake up")
    }

    /** Jellyfin is listed while another app covers it, but plays nothing until it is in front. */
    private suspend fun tryToPlay(itemId: String, from: Duration): Boolean {
        if (!show(App.Jellyfin)) return false
        val player = jellyfin.projector() ?: return false
        jellyfin.play(player, itemId, from)
        repeat(PLAY_CHECKS) {
            delay(CHECK_INTERVAL)
            if (jellyfin.projector()?.nowPlaying?.itemId == itemId) return true
        }
        return false
    }

    private suspend fun show(app: App): Boolean {
        if (tv.isShowing(app)) return true
        tv.open(app)
        return appears(app)
    }

    private suspend fun appears(app: App): Boolean {
        repeat(APP_CHECKS) {
            if (tv.isShowing(app)) return true
            delay(CHECK_INTERVAL)
        }
        return false
    }
}

/** Picks the id out of either kind of YouTube address, `youtube.com/watch?v=` or `youtu.be/`. */
internal fun videoId(address: String): String = Url(address).run { parameters["v"] ?: segments.last() }
