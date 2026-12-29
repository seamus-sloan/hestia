package com.sloan.hestia.library

import com.sloan.hestia.theaterHttp
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

class FilmingPlacesTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var places: FilmingPlaces

    beforeEach {
        server = MockWebServer().apply { start() }
        places = FilmingPlaces(theaterHttp(), server.url("/").toString())
    }
    afterEach { server.close() }

    describe("of") {
        it("returns the places that have a name") {
            server.enqueue(
                MockResponse(
                    body = """{"results":{"bindings":[{"placeLabel":{"value":"Wadi Rum"}},{"placeLabel":{"value":"Q12345"}},{"placeLabel":{"value":"Stad"}}]}}""",
                ),
            )

            places.of("tt1160419") shouldBe listOf("Wadi Rum", "Stad")
            server.takeRequest().url.queryParameter("query").orEmpty() shouldContain "\"tt1160419\""
        }

        it("asks nothing for an id that isn't IMDb's") {
            places.of("\" } DROP") shouldBe emptyList()
            server.requestCount shouldBe 0
        }
    }
})
