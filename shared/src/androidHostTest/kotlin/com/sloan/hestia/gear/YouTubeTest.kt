package com.sloan.hestia.gear

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private fun cast(state: String, app: String, title: String = "Me at the zoo") = Entity(
    state,
    JsonObject(
        mapOf(
            "app_name" to JsonPrimitive(app),
            "media_title" to JsonPrimitive(title),
            "media_artist" to JsonPrimitive("jawed"),
        ),
    ),
)

class YouTubeTest : DescribeSpec({
    describe("toYouTube") {
        it("reports the video on screen") {
            cast("playing", "YouTube").toYouTube() shouldBe YouTube.Video("Me at the zoo", "jawed", paused = false)
        }

        it("reports a paused video") {
            cast("paused", "YouTube").toYouTube() shouldBe YouTube.Video("Me at the zoo", "jawed", paused = true)
        }

        it("reports the question it asks before the first video") {
            cast("paused", "YouTube", title = "").toYouTube() shouldBe YouTube.WhoIsWatching
        }

        it("ignores other apps") {
            cast("playing", "Netflix").toYouTube() shouldBe null
        }

        it("ignores YouTube with nothing playing") {
            cast("off", "YouTube").toYouTube() shouldBe null
        }
    }
})
