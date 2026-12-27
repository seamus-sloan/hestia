package com.sloan.hestia

import com.sloan.hestia.gear.GOOGLE_TV_REMOTE
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.PROJECTOR_CAST
import com.sloan.hestia.gear.RECEIVER
import com.sloan.hestia.gear.WAKE_PROJECTOR
import com.sloan.hestia.gear.YouTube
import com.sloan.hestia.gear.callsFor
import com.sloan.hestia.gear.openLink
import com.sloan.hestia.gear.toYouTube
import com.sloan.hestia.library.ProjectorPlayer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val WAKE_TIMEOUT = 45.seconds
private val PLAY_TIMEOUT = 60.seconds
private val WATCH_TIMEOUT = 2.minutes
private val CHECK_INTERVAL = 1.seconds
private val JELLYFIN_OPENING_TIME = 2.seconds

/** How many checks an item gets to start before it is asked for again. */
private const val CHECKS_PER_ATTEMPT = 6

/** How many times a video is opened before giving up. More would keep restarting one that plays but doesn't say so. */
private const val WATCH_ATTEMPTS = 5

/** How many times the receiver's input is checked after a wake. */
private const val RECEIVER_SETTLING_CHECKS = 12

/** Runs the theater as one thing: modes, and movies from the shelf to the screen. */
class Theater(private val gear: Gear, private val jellyfin: ProjectorPlayer) {

    /** Tries every step of [mode], then throws the first [GearException] if any step failed. */
    suspend fun switchTo(mode: Mode) = switchTo(mode) {}

    /** Runs [whenReady] as soon as [mode] is set, while the receiver is still settling. */
    private suspend fun switchTo(mode: Mode, whenReady: suspend () -> Unit) = coroutineScope {
        val justWoke = mode != Mode.Off && wakeProjector()
        run(mode)
        if (justWoke) launch { holdReceiverInput(mode) }
        whenReady()
    }

    private suspend fun run(mode: Mode) {
        val failures = callsFor(mode).mapNotNull { call ->
            try {
                gear.call(call)
                null
            } catch (e: GearException) {
                e
            }
        }
        failures.firstOrNull()?.let { throw it }
    }

    /** Gets the theater ready, starts an item from the library [from] into it, and returns once it is playing. */
    suspend fun play(itemId: String, from: Duration = Duration.ZERO) {
        switchTo(Mode.Movie) {
            withTimeoutOrNull(PLAY_TIMEOUT) {
                while (!tryToPlay(itemId, from)) Unit
            } ?: throw GearException("It didn't start on the projector")
        }
    }

    /** Gets the theater ready, opens a video's [address] on the projector, and returns once it is playing. */
    suspend fun watch(address: String) = switchTo(Mode.Movie) {
        val playing = withTimeoutOrNull(WATCH_TIMEOUT) { (1..WATCH_ATTEMPTS).any { tryToWatch(address) } }
        if (playing != true) throw GearException("It didn't start on the projector")
    }

    /** HDMI-CEC can move the receiver to another input several seconds after everything wakes. */
    private suspend fun holdReceiverInput(mode: Mode) {
        val selectInput = callsFor(mode).first { it.entityId == RECEIVER && it.service == "select_source" }
        repeat(RECEIVER_SETTLING_CHECKS) {
            delay(CHECK_INTERVAL)
            gear.call(selectInput)
        }
    }

    /**
     * Turning on the projector entity instead would block every other call to it for 45 seconds.
     * The Google TV remote reports power changes at once, while the projector entity is polled.
     * Returns whether the projector was asleep.
     */
    private suspend fun wakeProjector(): Boolean {
        if (isAwake()) return false
        withTimeoutOrNull(WAKE_TIMEOUT) {
            while (!isAwake()) {
                gear.call(WAKE_PROJECTOR)
                delay(CHECK_INTERVAL)
            }
        } ?: throw GearException("The projector didn't wake up")
        return true
    }

    private fun isAwake() = gear.entity(GOOGLE_TV_REMOTE)?.state == "on"

    /**
     * The home screen can cover YouTube as it opens, and YouTube shows a title for a moment before asking who's watching.
     * Opening the video again gets past both, so only a title that stays counts.
     */
    private suspend fun tryToWatch(address: String): Boolean {
        val before = videoTitle()
        gear.call(openLink(address))
        while (gear.entity(PROJECTOR_CAST).let { it == null || it.state == "unavailable" }) delay(CHECK_INTERVAL)
        var last = before
        repeat(CHECKS_PER_ATTEMPT) {
            delay(CHECK_INTERVAL)
            val title = videoTitle()
            if (title != null && title == last && title != before) return true
            last = title
        }
        return last != null
    }

    private fun videoTitle() = (gear.entity(PROJECTOR_CAST)?.toYouTube() as? YouTube.Video)?.title

    /** Jellyfin's server lists the projector for a while after its app stops listening, so only playback counts. */
    private suspend fun tryToPlay(itemId: String, from: Duration): Boolean {
        if (jellyfin.projector()?.nowPlaying == null) {
            gear.call(openLink("theater://jellyfin"))
            delay(JELLYFIN_OPENING_TIME)
        }
        jellyfin.projector()?.let { jellyfin.play(it, itemId, from) }
        repeat(CHECKS_PER_ATTEMPT) {
            delay(CHECK_INTERVAL)
            if (jellyfin.projector()?.nowPlaying?.itemId == itemId) return true
        }
        return false
    }
}
