package com.sloan.hestia.gear

import com.sloan.hestia.Env

const val PROJECTOR = Env.PROJECTOR
const val RECEIVER = Env.RECEIVER
const val GOOGLE_TV_REMOTE = Env.GOOGLE_TV_REMOTE
const val THEATER_LIGHTS = Env.THEATER_LIGHTS

const val PROJECTOR_CAST = Env.PROJECTOR_CAST

/** The loudest the tablet may set the receiver, on its own 0 to 98 scale. */
const val MAX_VOLUME = 75

/** What the theater is being used for. */
enum class Mode { Movie, PlayStation, Off }

/** One Home Assistant action aimed at one entity. */
data class ServiceCall(
    val domain: String,
    val service: String,
    val entityId: String,
    val data: Map<String, Any> = emptyMap(),
)

/** Returns the calls that put a theater whose projector is awake in [mode], in the order they must run. */
fun callsFor(mode: Mode): List<ServiceCall> = when (mode) {
    Mode.Movie -> watch(receiverSource = "TV Audio", projectorSource = "Home")
    Mode.PlayStation -> watch(receiverSource = "PlayStation 5", projectorSource = "HDMI 3")
    Mode.Off -> listOf(
        ServiceCall("media_player", "turn_off", PROJECTOR),
        ServiceCall("media_player", "turn_off", RECEIVER),
        ServiceCall("light", "turn_off", THEATER_LIGHTS),
    )
}

private fun watch(receiverSource: String, projectorSource: String) = listOf(
    ServiceCall("media_player", "turn_on", RECEIVER),
    ServiceCall("media_player", "select_source", RECEIVER, mapOf("source" to receiverSource)),
    ServiceCall("media_player", "select_source", PROJECTOR, mapOf("source" to projectorSource)),
)

/** Sets the receiver to [volume], never above [MAX_VOLUME]. */
fun setVolume(volume: Int) =
    ServiceCall("media_player", "volume_set", RECEIVER, mapOf("volume_level" to volume.coerceIn(0, MAX_VOLUME) / 100.0))

fun setMuted(muted: Boolean) =
    ServiceCall("media_player", "volume_mute", RECEIVER, mapOf("is_volume_muted" to muted))

/** Wakes the projector over the network. Waking it twice is harmless. */
val WAKE_PROJECTOR = ServiceCall("button", "press", Env.PROJECTOR_WAKE_BUTTON)

/** Presses [key], a Google TV key name such as `DPAD_UP`. */
fun pressKey(key: String) =
    ServiceCall("remote", "send_command", GOOGLE_TV_REMOTE, mapOf("command" to key))

/** Opens [link] on the projector's Google TV. */
fun openLink(link: String) =
    ServiceCall("remote", "turn_on", GOOGLE_TV_REMOTE, mapOf("activity" to link))

/** Controls the app the projector is showing, such as YouTube. [action] is `media_pause` or `media_play`. */
fun controlProjectorApp(action: String) = ServiceCall("media_player", action, PROJECTOR_CAST)

fun setLight(light: String, on: Boolean) = ServiceCall("light", if (on) "turn_on" else "turn_off", light)

/** Dims [light] to [percent]; zero turns it off. */
fun setBrightness(light: String, percent: Int) =
    ServiceCall("light", "turn_on", light, mapOf("brightness_pct" to percent.coerceIn(0, 100)))

fun activateScene(scene: String) = ServiceCall("scene", "turn_on", scene)
