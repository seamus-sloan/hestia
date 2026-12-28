package com.sloan.hestia.gear

import com.sloan.hestia.Env
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.seconds

class TvTest : DescribeSpec({
    describe("setVolume") {
        listOf(41 to 0.41, 75 to 0.75, 76 to 0.75, 98 to 0.75, -1 to 0.0).forEach { (asked, sent) ->
            it("sends $sent to the theater when asked for $asked") {
                Tv.Theater.setVolume(asked).data shouldBe mapOf("volume_level" to sent)
            }
        }

        it("stops at half in the bedroom") {
            Tv.Bedroom.setVolume(80) shouldBe
                ServiceCall("media_player", "volume_set", Env.BEDROOM_TV, mapOf("volume_level" to 0.5))
        }
    }

    describe("press") {
        listOf(Tv.Theater to "DPAD_CENTER", Tv.Bedroom to "KEY_ENTER", Tv.LivingRoom to "select").forEach { (tv, sent) ->
            it("sends $sent for ok in the $tv") {
                tv.press(Key.Ok) shouldBe ServiceCall("remote", "send_command", tv.remote, mapOf("command" to sent))
            }
        }
    }

    describe("skipOnRoku") {
        listOf(30.seconds to listOf("right", "right", "right", "play"), (-10).seconds to listOf("left", "play")).forEach { (by, keys) ->
            it("presses $keys to skip $by") {
                skipOnRoku(by) shouldBe ServiceCall("remote", "send_command", Env.LIVING_ROOM_TV_REMOTE, mapOf("command" to keys))
            }
        }
    }
})
