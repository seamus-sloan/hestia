package com.sloan.hestia

import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.PROJECTOR_CAST
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.library.Player
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private fun youTube(title: String) = mapOf(
    PROJECTOR_CAST to Entity("paused", JsonObject(mapOf("app_name" to JsonPrimitive("YouTube"), "media_title" to JsonPrimitive(title)))),
)

class TheaterStateTest : DescribeSpec({
    describe("playing") {
        it("names a paused film") {
            val player = Player("projector", NowPlaying("m1", "m1", "Gifted", paused = true))
            TheaterState(local = LocalState(player = player)).playing shouldBe "Gifted"
        }

        it("names a video") { TheaterState(entities = youTube("Me at the zoo")).playing shouldBe "Me at the zoo" }

        it("is nothing while YouTube asks who's watching") { TheaterState(entities = youTube("")).playing shouldBe null }

        it("is nothing while Jellyfin is only open") {
            TheaterState(local = LocalState(player = Player("projector", null))).playing shouldBe null
        }
    }

    describe("youTube") {
        it("says nothing in the bedroom about the projector's video") {
            TheaterState(entities = youTube("Me at the zoo"), tv = Tv.Bedroom).playing shouldBe null
        }
    }
})
