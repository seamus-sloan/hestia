package com.sloan.hestia.requests

import com.sloan.hestia.StatusException
import com.sloan.hestia.theaterHttp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

private fun wanted(isSeries: Boolean) = Wanted(7, isSeries, "Dune", null, "", null, null, Availability.Missing)

class SeerrClientTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var seerr: SeerrClient

    fun client(cookie: String?) = SeerrClient(theaterHttp(), server.url("/").toString(), cookie) { "connect.sid=new" }

    beforeEach {
        server = MockWebServer().apply { start() }
        seerr = client("connect.sid=abc")
    }
    afterEach { server.close() }

    fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse.Builder().code(code).body(body).build())

    describe("search") {
        it("returns movies and shows but not people") {
            answer(
                """{"results":[
                    {"id":1,"mediaType":"movie","title":"Dune","releaseDate":"2021-09-15","overview":"Sand.","posterPath":"/d.jpg","backdropPath":"/wide.jpg",
                     "mediaInfo":{"status":5}},
                    {"id":2,"mediaType":"tv","name":"Severance","firstAirDate":"","mediaInfo":{"status":3}},
                    {"id":3,"mediaType":"person","name":"Zendaya"}]}""",
            )

            seerr.search("dune") shouldBe listOf(
                Wanted(
                    tmdbId = 1,
                    isSeries = false,
                    name = "Dune",
                    year = 2021,
                    overview = "Sand.",
                    posterUrl = "https://image.tmdb.org/t/p/w342/d.jpg",
                    backdropUrl = "https://image.tmdb.org/t/p/w1280/wide.jpg",
                    availability = Availability.InLibrary,
                ),
                Wanted(2, true, "Severance", null, "", null, null, Availability.Requested),
            )
        }

        it("escapes spaces the way Seerr accepts") {
            answer("""{"results":[]}""")
            seerr.search("dune part two")
            server.takeRequest().url.encodedQuery shouldBe "query=dune%20part%20two"
        }

        it("sends the session cookie") {
            answer("""{"results":[]}""")
            seerr.search("dune")
            server.takeRequest().headers["Cookie"] shouldBe "connect.sid=abc"
        }
    }

    describe("its session") {
        it("signs in by itself the first time") {
            answer("""{"results":[]}""")
            client(cookie = null).trending()
            server.takeRequest().headers["Cookie"] shouldBe "connect.sid=new"
        }

        listOf(401, 403).forEach { status ->
            it("signs in again and repeats the call after a $status") {
                answer("{}", status)
                answer("""{"results":[]}""")

                seerr.trending() shouldBe emptyList()

                server.takeRequest().headers["Cookie"] shouldBe "connect.sid=abc"
                server.takeRequest().headers["Cookie"] shouldBe "connect.sid=new"
            }
        }

        it("gives up when the new session is turned down too") {
            answer("{}", 403)
            answer("{}", 403)
            shouldThrow<StatusException> { seerr.trending() }
            server.requestCount shouldBe 2
        }
    }

    describe("request") {
        listOf(
            false to """{"mediaType":"movie","mediaId":7}""",
            true to """{"mediaType":"tv","mediaId":7,"seasons":"all"}""",
        ).forEach { (isSeries, body) ->
            it("asks for ${if (isSeries) "every season of a show" else "a movie"}") {
                answer("{}")
                seerr.request(wanted(isSeries))
                Json.parseToJsonElement(server.takeRequest().body!!.utf8()) shouldBe Json.parseToJsonElement(body)
            }
        }
    }
})
