package com.sloan.hestia.youtube

import com.sloan.hestia.theaterHttp
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest

private fun video(id: String, length: String = "PT12M") =
    """{"id":"$id","contentDetails":{"duration":"$length"},"snippet":{"title":"Video $id","channelTitle":"Channel",
        "publishedAt":"2026-12-20T10:00:00Z","thumbnails":{"medium":{"url":"m-$id"},"high":{"url":"h-$id"}}}}"""

private fun upload(id: String, day: Int) =
    """{"contentDetails":{"videoId":"$id","videoPublishedAt":"2026-12-${day}T10:00:00Z"}}"""

/** Two subscriptions with a few uploads each, and one that has none. */
private class FakeYouTube : Dispatcher() {
    val requests = CopyOnWriteArrayList<RecordedRequest>()

    override fun dispatch(request: RecordedRequest): MockResponse {
        requests += request
        val query = { name: String -> request.url.queryParameter(name) }
        return when (request.url.pathSegments.last()) {
            "token" -> answer("""{"access_token":"access"}""")
            "channels" -> answer("""{"items":[{"snippet":{"title":"Sam","thumbnails":{"default":{"url":"me"}}}}]}""")
            "subscriptions" -> if (query("pageToken") == null) {
                answer("""{"nextPageToken":"p2","items":[${channel("UCaaa")},${channel("UCempty")}]}""")
            } else {
                answer("""{"items":[${channel("UCbbb")}]}""")
            }
            "playlistItems" -> when (query("playlistId")) {
                "UULFaaa" -> answer("""{"items":[${upload("a2", 22)},${upload("a1", 10)}]}""")
                "UULFbbb" -> answer("""{"items":[${upload("b1", 15)}]}""")
                else -> MockResponse.Builder().code(404).build()
            }
            "search" -> answer("""{"items":[{"id":{"videoId":"s2"}},{"id":{"videoId":"s1"}}]}""")
            "videos" -> answer("""{"items":[${query("id")!!.split(",").sorted().joinToString { video(it, lengthOf(it)) }}]}""")
            else -> MockResponse.Builder().code(500).build()
        }
    }

    private fun lengthOf(id: String) = if (id == "a1") "P0D" else "PT1H2M"
    private fun channel(id: String) = """{"snippet":{"resourceId":{"channelId":"$id"}}}"""
    private fun answer(body: String) = MockResponse.Builder().body(body).build()
}

class YouTubeClientTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var google: FakeYouTube
    lateinit var youTube: YouTubeClient

    beforeEach {
        google = FakeYouTube()
        server = MockWebServer().apply {
            dispatcher = google
            start()
        }
        val http = theaterHttp()
        val address = server.url("/").toString()
        youTube = YouTubeClient(http, GoogleSignIn(http, GoogleClient("id", "secret"), address), "refresh", address)
    }
    afterEach { server.close() }

    describe("latest") {
        it("returns every subscription's uploads newest first without live streams") {
            youTube.latest().map(Video::id) shouldBe listOf("a2", "b1")
        }

        it("asks for full videos rather than Shorts") {
            youTube.latest()
            google.requests.mapNotNull { it.url.queryParameter("playlistId") } shouldContainExactlyInAnyOrder
                listOf("UULFaaa", "UULFempty", "UULFbbb")
        }

        it("signs in once for all its requests") {
            youTube.latest()
            google.requests.count { it.url.pathSegments.last() == "token" } shouldBe 1
        }
    }

    describe("search") {
        it("keeps the order YouTube ranked them in") {
            youTube.search("cats").map(Video::id) shouldBe listOf("s2", "s1")
        }

        it("returns the details of each video") {
            youTube.search("cats").last() shouldBe Video(
                id = "s1",
                title = "Video s1",
                channel = "Channel",
                published = Instant.parse("2026-12-20T10:00:00Z"),
                length = 1.hours + 2.minutes,
                thumbnailUrl = "m-s1",
                artUrl = "h-s1",
            )
        }
    }

    describe("me") {
        it("returns the name and picture of whoever signed in") {
            youTube.me() shouldBe Profile("Sam", "me")
        }
    }
})
