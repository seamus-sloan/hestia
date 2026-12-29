package com.sloan.hestia

import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Key
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.library.ProjectorPlayer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private val START_TIMEOUT = 60.seconds
private val CHECK_INTERVAL = 1.seconds

/** How long YouTube takes to load and to start a video. It misses keys before that, and one too many would pause it. */
private val VIDEO_TIME = 15.seconds
private const val VIDEO_CHECKS = 4

private val ASK_TV = ServiceCall("homeassistant", "update_entity", Env.LIVING_ROOM_TV)

/** The app's number in Roku's store. */
private val App.id get() = when (this) {
    App.Jellyfin -> "592369"
    App.YouTube -> "837"
    App.Crunchyroll -> "2595"
}

/** Runs the living room's Roku TV. Opening an app wakes it. */
class LivingRoom(private val gear: Gear, private val jellyfin: ProjectorPlayer) : Stage {
    override suspend fun switchTo(mode: Mode) =
        gear.call(ServiceCall("media_player", if (mode == Mode.Off) "turn_off" else "turn_on", Env.LIVING_ROOM_TV))

    /** Jellyfin on Roku starts from the place its server remembers, whatever [from] says. */
    override suspend fun play(itemId: String, from: Duration) {
        launch(App.Jellyfin, itemId)
        withTimeoutOrNull(START_TIMEOUT) {
            while (jellyfin.projector()?.nowPlaying?.itemId != itemId) delay(CHECK_INTERVAL)
        } ?: throw GearException("It didn't start on the TV")
    }

    /** YouTube asks who's watching before most videos, and OK picks whoever it suggests. */
    override suspend fun watch(address: String) {
        launch(App.YouTube, videoId(address))
        repeat(VIDEO_CHECKS) { check ->
            if (check > 0) gear.call(Tv.LivingRoom.press(Key.Ok))
            delay(VIDEO_TIME)
            if (isPlayingVideo()) return
        }
        throw GearException("It didn't start on the TV")
    }

    /** Home Assistant only asks the TV every ten seconds by itself. */
    private suspend fun isPlayingVideo(): Boolean {
        gear.call(ASK_TV)
        delay(CHECK_INTERVAL)
        return gear.entity(Env.LIVING_ROOM_TV)?.run { state == "playing" && text("app_name") == App.YouTube.name } == true
    }

    override suspend fun open(app: App) = launch(app)

    private suspend fun launch(app: App, content: String? = null) = gear.call(
        ServiceCall(
            "media_player", "play_media", Env.LIVING_ROOM_TV,
            mapOf(
                "media_content_type" to "app",
                "media_content_id" to app.id,
                "extra" to if (content == null) emptyMap() else mapOf("content_id" to content, "media_type" to "video"),
            ),
        ),
    )
}
