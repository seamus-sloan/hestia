package com.sloan.hestia.gear

import com.sloan.hestia.Env
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A scene that turns the lights on is recorded a moment before they report being on. */
private val SCENE_LEAD = 10.seconds

/** A light scene and the name to show for it. */
data class Scene(val entityId: String, val label: String)

/** Lights that are switched together. Scenes belong to them when their id starts with one of the prefixes. */
enum class Lights(val id: String, private val homeAssistantPrefix: String, private val huePrefix: String? = null) {
    Theater(THEATER_LIGHTS, Env.THEATER_SCENES, Env.THEATER_HUE_SCENES),
    Gaming(Env.GAMING_LIGHTS, Env.GAMING_SCENES, Env.GAMING_HUE_SCENES),
    Bar(Env.BAR_LIGHTS, Env.BAR_SCENES, Env.BAR_HUE_SCENES),
    Office(Env.OFFICE_LIGHTS, Env.OFFICE_SCENES),
    ;

    /** Picks these lights' scenes out of [entityIds], sorted by label. Home Assistant's own win over Hue's namesakes. */
    fun scenesIn(entityIds: Collection<String>): List<Scene> {
        val fromHue = entityIds.filter { huePrefix != null && it.startsWith(huePrefix) }
        val fromHomeAssistant = entityIds.filter { it.startsWith(homeAssistantPrefix) } - fromHue.toSet()
        return (fromHomeAssistant.map { it.toScene(homeAssistantPrefix) } + fromHue.map { it.toScene(huePrefix.orEmpty()) })
            .distinctBy(Scene::label)
            .sortedBy(Scene::label)
    }

    /** Returns the scene picked last, unless they are off or were switched on without one since. */
    fun sceneOn(entities: Map<String, Entity>): Scene? {
        val lights = entities[id]?.takeIf { it.state == "on" } ?: return null
        val (scene, pickedAt) = scenesIn(entities.keys)
            .mapNotNull { scene -> entities[scene.entityId]?.state?.let(Instant::parseOrNull)?.let { scene to it } }
            .maxByOrNull { (_, pickedAt) -> pickedAt } ?: return null
        return scene.takeIf { lights.changedAt == null || pickedAt + SCENE_LEAD >= lights.changedAt }
    }

    private fun String.toScene(prefix: String) =
        Scene(this, removePrefix(prefix).replace('_', ' ').replaceFirstChar(Char::uppercase))
}

/** Where in the home this device is being used, which decides what it shows. */
enum class Room(val lights: List<Lights>, val tv: Tv? = null) {
    Theater(listOf(Lights.Theater, Lights.Bar), Tv.Theater),
    Gaming(listOf(Lights.Gaming)),
    LivingRoom(emptyList(), Tv.LivingRoom),
    Bedroom(emptyList(), Tv.Bedroom),
    Office(listOf(Lights.Office)),
    ;

    val label get() = if (this == LivingRoom) "Living room" else name
}
