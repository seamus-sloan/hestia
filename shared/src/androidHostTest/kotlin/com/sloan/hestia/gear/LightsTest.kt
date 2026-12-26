package com.sloan.hestia.gear

import com.sloan.hestia.Env
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

class LightsTest : DescribeSpec({
    val scenes = listOf(
        "${Env.GAMING_SCENES}rainbow_cycle",
        "${Env.GAMING_HUE_SCENES}gaming",
        "${Env.GAMING_HUE_SCENES}nighttime",
        "${Env.THEATER_SCENES}eating",
        "${Env.THEATER_HUE_SCENES}ayo",
        "${Env.THEATER_HUE_SCENES}eating",
        Env.GAMING_LIGHTS,
    )

    describe("scenesIn") {
        it("returns the gaming scenes from both Hue and Home Assistant") {
            Lights.Gaming.scenesIn(scenes) shouldBe listOf(
                Scene("${Env.GAMING_HUE_SCENES}gaming", "Gaming"),
                Scene("${Env.GAMING_HUE_SCENES}nighttime", "Nighttime"),
                Scene("${Env.GAMING_SCENES}rainbow_cycle", "Rainbow cycle"),
            )
        }

        it("lists a scene once when Home Assistant and Hue both have it") {
            Lights.Theater.scenesIn(scenes) shouldBe listOf(
                Scene("${Env.THEATER_HUE_SCENES}ayo", "Ayo"),
                Scene("${Env.THEATER_SCENES}eating", "Eating"),
            )
        }
    }

    describe("scenesIn without Hue scenes") {
        it("returns only the scenes made in Home Assistant") {
            Lights.Office.scenesIn(scenes + "${Env.OFFICE_SCENES}late_night") shouldBe
                listOf(Scene("${Env.OFFICE_SCENES}late_night", "Late night"))
        }
    }

    describe("sceneOn") {
        fun entity(state: String, changedAt: String? = null) =
            Entity(state, JsonObject(emptyMap()), changedAt?.let(Instant::parse))
        val picked = mapOf(
            "${Env.THEATER_HUE_SCENES}ayo" to entity("2026-12-25T20:00:00+00:00"),
            "${Env.THEATER_SCENES}eating" to entity("2026-12-25T21:00:00+00:00"),
        )

        it("returns the scene picked last") {
            Lights.Theater.sceneOn(picked + (THEATER_LIGHTS to entity("on", "2026-12-25T21:00:02+00:00")))?.label shouldBe "Eating"
        }

        it("returns nothing while the lights are off") {
            Lights.Theater.sceneOn(picked + (THEATER_LIGHTS to entity("off", "2026-12-25T21:00:02+00:00"))) shouldBe null
        }

        it("returns nothing when the lights were switched on after the scene") {
            Lights.Theater.sceneOn(picked + (THEATER_LIGHTS to entity("on", "2026-12-25T22:00:00+00:00"))) shouldBe null
        }

        it("ignores a scene that was never used") {
            val unused = mapOf("${Env.THEATER_SCENES}eating" to entity("unknown"), THEATER_LIGHTS to entity("on", "2026-12-25T22:00:00+00:00"))
            Lights.Theater.sceneOn(unused) shouldBe null
        }
    }
})
