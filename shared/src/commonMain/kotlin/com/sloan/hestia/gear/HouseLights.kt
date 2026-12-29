package com.sloan.hestia.gear

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val FADE_SECONDS = 20
private const val SCENE_ID = "hestia_before_film"

/** What the lights come up to when they were off before the film: a fifth of 255. */
private const val LOW = 51

/** Several devices may dim for the same film. What one of them remembered this recently belongs to it. */
private val SAME_FILM = 1.minutes

/** How the theater's lights were before the film. Home Assistant holds it only between dimming and raising them, for every device. */
const val BEFORE_FILM = "scene.$SCENE_ID"

/** Forgets how the lights were, so that they stay as they are when the film ends. */
val FORGET_LIGHTS = ServiceCall("scene", "delete", BEFORE_FILM)

/** The theater's own lights, which fade like a movie theater's. */
class HouseLights(private val gear: Gear) {

    /** Fades the lights out, and remembers how they were. */
    suspend fun dim(now: Instant) {
        val lights = gear.entity(THEATER_LIGHTS) ?: return
        val remembered = gear.entity(BEFORE_FILM)
        if (lights.state != "on") {
            if (remembered == null) remember("entities" to mapOf(THEATER_LIGHTS to mapOf("state" to "on", "brightness" to LOW)))
            return
        }
        val isOld = remembered?.changedAt?.let { now - it > SAME_FILM } ?: true
        if (isOld) remember("snapshot_entities" to lights.texts("entity_id").ifEmpty { listOf(THEATER_LIGHTS) })
        gear.call(ServiceCall("light", "turn_off", THEATER_LIGHTS, mapOf("transition" to FADE_SECONDS)))
    }

    /** Fades the lights back to how they were, unless someone has turned them on since. */
    suspend fun raise() {
        if (gear.entity(BEFORE_FILM) == null) return
        if (gear.entity(THEATER_LIGHTS)?.state == "off") {
            gear.call(ServiceCall("scene", "turn_on", BEFORE_FILM, mapOf("transition" to FADE_SECONDS)))
        }
        try {
            gear.call(FORGET_LIGHTS)
        } catch (_: GearException) {
            // Another device was first.
        }
    }

    private suspend fun remember(lights: Pair<String, Any>) = gear.call(ServiceCall("scene", "create", null, mapOf("scene_id" to SCENE_ID, lights)))
}
