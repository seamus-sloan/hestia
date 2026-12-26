package com.sloan.hestia.gear

import com.sloan.hestia.Env
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class TheaterGearTest : DescribeSpec({
    describe("callsFor") {
        it("plays the projector's own sound through the receiver for a movie") {
            callsFor(Mode.Movie) shouldBe listOf(
                ServiceCall("media_player", "turn_on", RECEIVER),
                ServiceCall("media_player", "select_source", RECEIVER, mapOf("source" to "TV Audio")),
                ServiceCall("media_player", "select_source", PROJECTOR, mapOf("source" to "Home")),
            )
        }

        it("sends picture and sound through the receiver for PlayStation") {
            callsFor(Mode.PlayStation) shouldBe listOf(
                ServiceCall("media_player", "turn_on", RECEIVER),
                ServiceCall("media_player", "select_source", RECEIVER, mapOf("source" to "PlayStation 5")),
                ServiceCall("media_player", "select_source", PROJECTOR, mapOf("source" to "HDMI 3")),
            )
        }

        it("turns off picture sound and lights") {
            callsFor(Mode.Off) shouldBe listOf(
                ServiceCall("media_player", "turn_off", PROJECTOR),
                ServiceCall("media_player", "turn_off", RECEIVER),
                ServiceCall("light", "turn_off", THEATER_LIGHTS),
                ServiceCall("light", "turn_off", Env.BAR_LIGHTS),
            )
        }
    }

    describe("setVolume") {
        listOf(41 to 0.41, 75 to 0.75, 76 to 0.75, 98 to 0.75, -1 to 0.0).forEach { (asked, sent) ->
            it("sends $sent when asked for $asked") {
                setVolume(asked).data shouldBe mapOf("volume_level" to sent)
            }
        }
    }
})
