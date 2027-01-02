package com.sloan.hestia.requests

import com.sloan.hestia.Stop
import com.sloan.hestia.Verdict
import com.sloan.hestia.theaterHttp
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

class TmdbClientTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var tmdb: TmdbClient

    beforeEach {
        server = MockWebServer().apply { start() }
        tmdb = TmdbClient(theaterHttp(), server.url("/").toString(), token = "read-token", session = "the-session")
    }
    afterEach { server.close() }

    fun answer(body: String) = server.enqueue(MockResponse.Builder().body(body).build())

    describe("verdicts") {
        it("returns the scores of movies and shows from every page") {
            answer(
                """{"page":1,"total_pages":2,"results":[{"id":1,"title":"Dune","release_date":"2021-09-15","overview":"Sand.",
                    "poster_path":"/d.jpg","backdrop_path":"/wide.jpg","rating":8.5}]}""",
            )
            answer("""{"page":2,"total_pages":2,"results":[{"id":2,"title":"Heat","release_date":"","rating":9}]}""")
            answer("""{"page":1,"total_pages":1,"results":[{"id":1,"name":"Severance","first_air_date":"2022-02-18","rating":10}]}""")

            tmdb.verdicts() shouldBe listOf(
                Verdict(
                    Wanted(
                        tmdbId = 1,
                        isSeries = false,
                        name = "Dune",
                        year = 2021,
                        overview = "Sand.",
                        posterUrl = "https://image.tmdb.org/t/p/w342/d.jpg",
                        backdropUrl = "https://image.tmdb.org/t/p/w1280/wide.jpg",
                        availability = Availability.Missing,
                    ),
                    8.5,
                ),
                Verdict(Wanted(2, false, "Heat", null, "", null, null, Availability.Missing), 9.0),
                Verdict(Wanted(1, true, "Severance", 2022, "", null, null, Availability.Missing), 10.0),
            )
        }

        it("asks for each page of each kind") {
            answer("""{"page":1,"total_pages":2,"results":[]}""")
            answer("""{"page":2,"total_pages":2,"results":[]}""")
            answer("""{"page":1,"total_pages":1,"results":[]}""")

            tmdb.verdicts()

            List(3) { server.takeRequest().url.run { "$encodedPath?$encodedQuery" } } shouldBe listOf(
                "/3/account/0/rated/movies?session_id=the-session&page=1",
                "/3/account/0/rated/movies?session_id=the-session&page=2",
                "/3/account/0/rated/tv?session_id=the-session&page=1",
            )
        }

        it("asks with the app's token") {
            answer("""{"page":1,"total_pages":1,"results":[]}""")
            answer("""{"page":1,"total_pages":1,"results":[]}""")

            tmdb.verdicts()

            server.takeRequest().headers["Authorization"] shouldBe "Bearer read-token"
        }
    }

    describe("keep") {
        it("sends a movie's score to the account") {
            answer("""{"success":true}""")

            tmdb.keep(Stop.Request(7, isSeries = false), 7.5)

            val sent = server.takeRequest()
            "${sent.method} ${sent.url.encodedPath}?${sent.url.encodedQuery}" shouldBe "POST /3/movie/7/rating?session_id=the-session"
            Json.parseToJsonElement(sent.body!!.utf8()) shouldBe Json.parseToJsonElement("""{"value":7.5}""")
        }

        it("sends a show's score to the show") {
            answer("""{"success":true}""")

            tmdb.keep(Stop.Request(7, isSeries = true), 9.0)

            server.takeRequest().url.encodedPath shouldBe "/3/tv/7/rating"
        }
    }
})
