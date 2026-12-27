package com.sloan.hestia.gear

import com.sloan.hestia.Env

/** A key on a remote, by its name on Google TV and on a Samsung TV. */
enum class Key(internal val google: String, internal val samsung: String) {
    Up("DPAD_UP", "KEY_UP"),
    Down("DPAD_DOWN", "KEY_DOWN"),
    Left("DPAD_LEFT", "KEY_LEFT"),
    Right("DPAD_RIGHT", "KEY_RIGHT"),
    Ok("DPAD_CENTER", "KEY_ENTER"),
    Back("BACK", "KEY_RETURN"),
    Home("HOME", "KEY_HOME"),
    PlayPause("MEDIA_PLAY_PAUSE", "KEY_PLAY_BACK"),
}

/** An app that is worth a button on the remote. */
enum class App { Jellyfin, YouTube }

/** The screen in a room. [remote] tells whether it is on, and [speaker] sets its volume, never above [maxVolume]. */
enum class Tv(val jellyfinName: String, val remote: String, val speaker: String, val maxVolume: Int) {
    Theater(Env.JELLYFIN_PROJECTOR, GOOGLE_TV_REMOTE, RECEIVER, maxVolume = 75),
    Bedroom(Env.JELLYFIN_BEDROOM, Env.BEDROOM_TV_REMOTE, Env.BEDROOM_TV, maxVolume = 50),
    ;

    fun setVolume(volume: Int) =
        ServiceCall("media_player", "volume_set", speaker, mapOf("volume_level" to volume.coerceIn(0, maxVolume) / 100.0))

    fun setMuted(muted: Boolean) = ServiceCall("media_player", "volume_mute", speaker, mapOf("is_volume_muted" to muted))

    fun press(key: Key) = ServiceCall(
        "remote", "send_command", remote,
        mapOf("command" to when (this) { Theater -> key.google; Bedroom -> key.samsung }),
    )
}
