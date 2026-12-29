package com.sloan.hestia.gear

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val now = Instant.parse("2026-12-29T20:00:00Z")
private val fadeOut = ServiceCall("light", "turn_off", THEATER_LIGHTS, mapOf("transition" to 20))
private val restore = ServiceCall("scene", "turn_on", BEFORE_FILM, mapOf("transition" to 20))
private val forget = ServiceCall("scene", "delete", BEFORE_FILM)
private val remember = ServiceCall("scene", "create", null, mapOf("scene_id" to "hestia_before_film", "snapshot_entities" to listOf("light.front", "light.back")))
private val rememberLow =
    ServiceCall("scene", "create", null, mapOf("scene_id" to "hestia_before_film", "entities" to mapOf(THEATER_LIGHTS to mapOf("state" to "on", "brightness" to 51))))

/** A theater whose lights are [on], and which remembers how they were before a film since [remembered] ago. */
private class FakeRoom(on: Boolean, remembered: Duration? = null) : Gear {
    val calls = mutableListOf<ServiceCall>()
    private val lamps = JsonObject(mapOf("entity_id" to JsonArray(listOf(JsonPrimitive("light.front"), JsonPrimitive("light.back")))))
    private val entities = buildMap {
        put(THEATER_LIGHTS, Entity(if (on) "on" else "off", lamps))
        if (remembered != null) put(BEFORE_FILM, Entity("unknown", JsonObject(emptyMap()), now - remembered))
    }

    override suspend fun call(call: ServiceCall) {
        calls += call
    }

    override fun entity(entityId: String) = entities[entityId]
}

class HouseLightsTest : DescribeSpec({
    describe("dim") {
        it("remembers every lamp and fades them out") {
            val room = FakeRoom(on = true)
            HouseLights(room).dim(now)
            room.calls.shouldContainExactly(remember, fadeOut)
        }

        it("leaves lights that are off and remembers a low level for afterwards") {
            val room = FakeRoom(on = false)
            HouseLights(room).dim(now)
            room.calls.shouldContainExactly(rememberLow)
        }

        it("does nothing after another device has dimmed them") {
            val room = FakeRoom(on = false, remembered = 1.seconds)
            HouseLights(room).dim(now)
            room.calls.shouldBeEmpty()
        }

        it("keeps what another device remembered a moment ago") {
            val room = FakeRoom(on = true, remembered = 1.seconds)
            HouseLights(room).dim(now)
            room.calls.shouldContainExactly(fadeOut)
        }

        it("replaces what was left over from an earlier film") {
            val room = FakeRoom(on = true, remembered = 20.hours)
            HouseLights(room).dim(now)
            room.calls.shouldContainExactly(remember, fadeOut)
        }
    }

    describe("raise") {
        it("fades back to how they were") {
            val room = FakeRoom(on = false, remembered = 2.hours)
            HouseLights(room).raise()
            room.calls.shouldContainExactly(restore, forget)
        }

        it("leaves lights that someone has turned on since") {
            val room = FakeRoom(on = true, remembered = 2.hours)
            HouseLights(room).raise()
            room.calls.shouldContainExactly(forget)
        }

        it("does nothing when no film dimmed them") {
            val room = FakeRoom(on = false)
            HouseLights(room).raise()
            room.calls.shouldBeEmpty()
        }
    }
})
