package com.sloan.hestia.gear

import com.sloan.hestia.Env

const val PROJECTOR = Env.PROJECTOR
const val RECEIVER = Env.RECEIVER
const val GOOGLE_TV_REMOTE = Env.GOOGLE_TV_REMOTE
const val THEATER_LIGHTS = Env.THEATER_LIGHTS

const val PROJECTOR_CAST = Env.PROJECTOR_CAST

/** What a room is being used for. */
enum class Mode { Movie, PlayStation, Off }

/** One Home Assistant action aimed at one entity, or at none when it makes something new. */
data class ServiceCall(
    val domain: String,
    val service: String,
    val entityId: String?,
    val data: Map<String, Any> = emptyMap(),
)

/** Turns off the theater's picture and sound, and leaves its lights. */
val SCREEN_OFF = listOf(
    ServiceCall("media_player", "turn_off", PROJECTOR),
    ServiceCall("media_player", "turn_off", RECEIVER),
)

/** Returns the calls that put a theater whose projector is awake in [mode], in the order they must run. */
fun callsFor(mode: Mode): List<ServiceCall> = when (mode) {
    Mode.Movie -> watch(receiverSource = "TV Audio", projectorSource = "Home")
    Mode.PlayStation -> watch(receiverSource = "PlayStation 5", projectorSource = "HDMI 3")
    Mode.Off -> SCREEN_OFF + Room.Theater.lights.map { setLight(it.id, on = false) }
}

private fun watch(receiverSource: String, projectorSource: String) = listOf(
    ServiceCall("media_player", "turn_on", RECEIVER),
    ServiceCall("media_player", "select_source", RECEIVER, mapOf("source" to receiverSource)),
    ServiceCall("media_player", "select_source", PROJECTOR, mapOf("source" to projectorSource)),
)

/** Wakes the projector over the network. Waking it twice is harmless. */
val WAKE_PROJECTOR = ServiceCall("button", "press", Env.PROJECTOR_WAKE_BUTTON)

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
