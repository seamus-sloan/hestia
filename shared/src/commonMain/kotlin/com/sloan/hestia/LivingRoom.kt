package com.sloan.hestia

import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.library.ProjectorPlayer
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private val START_TIMEOUT = 60.seconds
private val CHECK_INTERVAL = 1.seconds

/** The app's number in Roku's store. */
private val App.id get() = when (this) {
    App.Jellyfin -> "592369"
    App.YouTube -> "837"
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

    /** The TV doesn't tell whether a video started. */
    override suspend fun watch(address: String) = launch(App.YouTube, videoId(address))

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
