package com.sloan.hestia

import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.PROJECTOR_CAST
import com.sloan.hestia.gear.Brightness
import com.sloan.hestia.gear.Picture
import com.sloan.hestia.gear.PictureMode
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.library.Player
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.library.Title
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.Wanted
import com.sloan.hestia.requests.stop
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonArray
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

    describe("film") {
        fun livingRoom(app: String) = TheaterState(
            entities = mapOf(Env.LIVING_ROOM_TV to Entity("on", JsonObject(mapOf("app_name" to JsonPrimitive(app))))),
            local = LocalState(player = Player("roku", NowPlaying("m1", "m1", "Gifted"))),
            tv = Tv.LivingRoom,
        )

        it("is what Jellyfin plays in the living room") { livingRoom("Jellyfin").film?.title shouldBe "Gifted" }

        it("is nothing once the living room's TV left Jellyfin") { livingRoom("YouTube").film shouldBe null }
    }

    describe("youTube") {
        it("says nothing in the bedroom about the projector's video") {
            TheaterState(entities = youTube("Me at the zoo"), tv = Tv.Bedroom).playing shouldBe null
        }
    }

    describe("picture") {
        val modes = listOf("Standard", "FILMMAKER MODE")
        fun projector(state: String, options: List<String>) =
            mapOf(Env.PROJECTOR_PICTURE to Entity(state, JsonObject(mapOf("options" to JsonArray(options.map(::JsonPrimitive))))))

        it("follows what the projector offers") {
            TheaterState(entities = projector("Standard", modes)).picture shouldBe Picture("Standard", modes)
        }

        it("is unknown while the projector is off") {
            TheaterState(entities = projector("unavailable", emptyList())).picture shouldBe null
        }

        it("follows the bedroom's own TV") {
            val state = TheaterState(entities = projector("Standard", modes), local = LocalState(picture = PictureMode.Movie), tv = Tv.Bedroom)
            state.picture shouldBe Picture("Movie", listOf("Filmmaker", "Movie", "Standard", "Dynamic"))
        }
    }

    describe("rated") {
        fun verdict(tmdbId: Int, score: Double) =
            Verdict(Wanted(tmdbId, false, "Movie $tmdbId", null, "", null, null, Availability.Missing), score)
        fun scored(vararg verdicts: Verdict) = verdicts.associateBy { it.wanted.stop }

        it("lists the best first") {
            LocalState(verdicts = scored(verdict(1, 6.0), verdict(2, 9.5))).rated.map { it.wanted.tmdbId } shouldBe listOf(2, 1)
        }

        it("points at the library's own copy") {
            val owned = Title("jf-1", "Movie 1", isSeries = false, tmdbId = "1")
            val local = LocalState(shelves = mapOf(Shelf.Movies to listOf(owned)), verdicts = scored(verdict(1, 6.0)))

            local.rated.single().wanted.libraryId shouldBe "jf-1"
        }
    }

    describe("brightness") {
        fun laser(state: String) = mapOf(Env.PROJECTOR_BRIGHTNESS to Entity(state, JsonObject(mapOf("max" to JsonPrimitive(10)))))

        it("follows the projector's laser") {
            TheaterState(entities = laser("8.0")).brightness shouldBe Brightness(8, 10)
        }

        it("is unknown while the projector is off") {
            TheaterState(entities = laser("unavailable")).brightness shouldBe null
        }

        it("is unknown away from the theater") {
            TheaterState(entities = laser("8.0"), tv = Tv.Bedroom).brightness shouldBe null
        }
    }
})
