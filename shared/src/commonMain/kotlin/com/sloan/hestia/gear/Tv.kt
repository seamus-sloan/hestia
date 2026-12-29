package com.sloan.hestia.gear

import com.sloan.hestia.Env
import kotlin.math.abs
import kotlin.time.Duration

/** A key on a remote, by its name on Google TV, on a Samsung TV and on a Roku. */
enum class Key(internal val google: String, internal val samsung: String, internal val roku: String) {
    Up("DPAD_UP", "KEY_UP", "up"),
    Down("DPAD_DOWN", "KEY_DOWN", "down"),
    Left("DPAD_LEFT", "KEY_LEFT", "left"),
    Right("DPAD_RIGHT", "KEY_RIGHT", "right"),
    Ok("DPAD_CENTER", "KEY_ENTER", "select"),
    Back("BACK", "KEY_RETURN", "back"),
    Home("HOME", "KEY_HOME", "home"),
    PlayPause("MEDIA_PLAY_PAUSE", "KEY_PLAY_BACK", "play"),
}

/** An app that is worth a button on the remote. */
enum class App { Jellyfin, YouTube, Crunchyroll }

/** The screen in a room. [remote] tells whether it is on, and [speaker] sets its volume, never above [maxVolume]. */
enum class Tv(val jellyfinName: String, val remote: String, val speaker: String, val maxVolume: Int) {
    Theater(Env.JELLYFIN_PROJECTOR, GOOGLE_TV_REMOTE, RECEIVER, maxVolume = 75),
    Bedroom(Env.JELLYFIN_BEDROOM, Env.BEDROOM_TV_REMOTE, Env.BEDROOM_TV, maxVolume = 50),

    /** A Roku TV, which tells neither its volume nor its picture mode. */
    LivingRoom(Env.JELLYFIN_LIVING_ROOM, Env.LIVING_ROOM_TV_REMOTE, Env.LIVING_ROOM_TV, maxVolume = 100),
    ;

    fun setVolume(volume: Int) =
        ServiceCall("media_player", "volume_set", speaker, mapOf("volume_level" to volume.coerceIn(0, maxVolume) / 100.0))

    fun setMuted(muted: Boolean) = ServiceCall("media_player", "volume_mute", speaker, mapOf("is_volume_muted" to muted))

    fun press(key: Key) = ServiceCall(
        "remote", "send_command", remote,
        mapOf("command" to when (this) { Theater -> key.google; Bedroom -> key.samsung; LivingRoom -> key.roku }),
    )
}

/** How far one press of an arrow moves a film on the Roku. */
private const val ROKU_STEP_SECONDS = 10

/** Skips [by] in the living room's film, back when it is negative. Play makes the Roku go where the arrows pointed. */
fun skipOnRoku(by: Duration): ServiceCall {
    val arrow = if (by.isNegative()) Key.Left else Key.Right
    val presses = List(abs(by.inWholeSeconds.toInt()) / ROKU_STEP_SECONDS) { arrow } + Key.PlayPause
    return ServiceCall("remote", "send_command", Env.LIVING_ROOM_TV_REMOTE, mapOf("command" to presses.map(Key::roku)))
}
