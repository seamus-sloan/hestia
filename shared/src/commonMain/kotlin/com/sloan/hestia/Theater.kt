package com.sloan.hestia

import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.BEFORE_FILM
import com.sloan.hestia.gear.FORGET_LIGHTS
import com.sloan.hestia.gear.GOOGLE_TV_REMOTE
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.PROJECTOR
import com.sloan.hestia.gear.PROJECTOR_CAST
import com.sloan.hestia.gear.RECEIVER
import com.sloan.hestia.gear.SCREEN_OFF
import com.sloan.hestia.gear.ServiceCall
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

private val OPEN_JELLYFIN = openLink("theater://jellyfin")

/** How many checks an item gets to start before it is asked for again. */
private const val CHECKS_PER_ATTEMPT = 6

/** How many times a video is opened before giving up. More would keep restarting one that plays but doesn't say so. */
private const val WATCH_ATTEMPTS = 5

/** How many times the receiver's input is checked after a wake. */
private const val RECEIVER_SETTLING_CHECKS = 12

/** Runs the theater as one thing: modes, and movies from the shelf to the screen. */
class Theater(private val gear: Gear, private val jellyfin: ProjectorPlayer) : Stage {

    /** Tries every step of [mode], then throws the first [GearException] if any step failed. */
    override suspend fun switchTo(mode: Mode) {
        val staysDark = mode == Mode.Off && gear.entity(BEFORE_FILM) != null
        switchTo(mode, if (staysDark) callsFor(mode) + FORGET_LIGHTS else callsFor(mode)) {}
    }

    override suspend fun turnScreenOff() = run(SCREEN_OFF)

    /** Runs [show] as soon as the theater is ready for a film, while the receiver is still settling. */
    private suspend fun getReadyTo(show: suspend () -> Unit) = switchTo(Mode.Movie, callsToShow(), show)

    /** Selecting the home screen covers whatever app is open, so that is left out when every input is already right. */
    private fun callsToShow(): List<ServiceCall> {
        val calls = callsFor(Mode.Movie)
        val ready = calls.filter { it.service == "select_source" }.all { it.entityId?.let(gear::entity)?.text("source") == it.data["source"] }
        return if (ready) calls.filter { it.entityId != PROJECTOR } else calls
    }

    private suspend fun switchTo(mode: Mode, calls: List<ServiceCall>, whenReady: suspend () -> Unit) = coroutineScope {
        val justWoke = mode != Mode.Off && wakeProjector()
        run(calls)
        if (justWoke) launch { holdReceiverInput(mode) }
        whenReady()
    }

    private suspend fun run(calls: List<ServiceCall>) {
        val failures = calls.mapNotNull { call ->
            try {
                gear.call(call)
                null
            } catch (e: GearException) {
                e
            }
        }
        failures.firstOrNull()?.let { throw it }
    }

    override suspend fun open(app: App) = gear.call(
        when (app) {
            App.Jellyfin -> OPEN_JELLYFIN
            App.YouTube -> openLink("https://www.youtube.com")
            App.Crunchyroll -> openLink("crunchyroll://")
        },
    )

    override suspend fun play(itemId: String, from: Duration) {
        getReadyTo {
            withTimeoutOrNull(PLAY_TIMEOUT) {
                while (!tryToPlay(itemId, from)) Unit
            } ?: throw GearException("It didn't start on the projector")
        }
    }

    override suspend fun watch(address: String) = getReadyTo {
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
            gear.call(OPEN_JELLYFIN)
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
