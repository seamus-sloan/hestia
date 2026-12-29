package com.sloan.hestia.requests

import com.sloan.hestia.StatusException
import com.sloan.hestia.theaterHttp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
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

    describe("ratings") {
        it("returns a movie's scores from IMDb and Rotten Tomatoes") {
            answer(
                """{"rt":{"url":"https://www.rottentomatoes.com/m/scream_2","criticsScore":83,"audienceScore":59},
                    "imdb":{"criticsScore":6.4}}""",
            )

            seerr.ratings(4233, isSeries = false) shouldBe Ratings(6.4, 83, 59, "https://www.rottentomatoes.com/m/scream_2")
            server.takeRequest().url.encodedPath shouldBe "/api/v1/movie/4233/ratingscombined"
        }

        it("returns a show's scores, which only Rotten Tomatoes has") {
            answer("""{"url":"https://www.rottentomatoes.com/tv/bleach","audienceScore":81}""")

            seerr.ratings(30984, isSeries = true) shouldBe Ratings(null, null, 81, "https://www.rottentomatoes.com/tv/bleach")
            server.takeRequest().url.encodedPath shouldBe "/api/v1/tv/30984/ratings"
        }
    }

    describe("makers") {
        it("returns who directed a movie") {
            answer("""{"credits":{"crew":[{"name":"Cathy Konrad","job":"Producer"},{"name":"Wes Craven","job":"Director"}]}}""")
            seerr.makers(4233, isSeries = false) shouldBe listOf("Wes Craven")
        }

        it("returns who created a show") {
            answer("""{"createdBy":[{"name":"Dan Erickson"}],"credits":{"crew":[{"name":"Someone","job":"Director"}]}}""")
            seerr.makers(95396, isSeries = true) shouldBe listOf("Dan Erickson")
        }
    }

    describe("credits") {
        it("returns parts with a date") {
            answer(
                """{"cast":[
                    {"id":617,"mediaType":"movie","title":"Wild Things","releaseDate":"1998-03-20","character":"Suzie Toller","popularity":11.7,
                     "mediaInfo":{"status":5,"jellyfinMediaId":"m9"}},
                    {"id":618,"mediaType":"movie","title":"Unreleased","releaseDate":"","character":"Someone"}]}""",
            )

            seerr.credits(9206) shouldBe listOf(
                Credit(
                    Wanted(617, false, "Wild Things", 1998, "", null, null, Availability.InLibrary, libraryId = "m9"),
                    role = "Suzie Toller",
                    released = LocalDate(1998, 3, 20),
                    popularity = 11.7,
                ),
            )
        }

        it("leaves out appearances as themselves") {
            answer(
                """{"cast":[
                    {"id":1,"mediaType":"tv","name":"The View","firstAirDate":"1997-08-11","character":"Self"},
                    {"id":2,"mediaType":"tv","name":"Tonight","firstAirDate":"1997-08-11","character":"","genreIds":[10767]}]}""",
            )

            seerr.credits(9206) shouldBe emptyList()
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
