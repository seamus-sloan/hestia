package com.sloan.hestia.gear

import com.sloan.hestia.theaterHttp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

class TvPictureTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var picture: TvPicture

    beforeEach {
        server = MockWebServer().apply { start() }
        picture = TvPicture(theaterHttp(), server.url("/").toString(), "secret")
    }
    afterEach { server.close() }

    fun answer(body: String) = server.enqueue(MockResponse(body = body))

    describe("mode") {
        it("reads the mode with the only headers the TV takes") {
            answer("""{"jsonrpc":"2.0","id":"1","result":{"pictureMode":"FilmmakerMode"}}""")
            picture.mode() shouldBe PictureMode.Filmmaker

            val request = server.takeRequest()
            request.headers["Accept"] shouldBe "application/json"
            request.headers["Content-Type"] shouldBe "application/json"
            Json.parseToJsonElement(request.body!!.utf8()) shouldBe Json.parseToJsonElement(
                """{"jsonrpc":"2.0","id":1,"method":"pictureModeControl","params":{"AccessToken":"secret"}}""",
            )
        }

        it("is unknown when the TV is off") {
            server.close()
            picture.mode() shouldBe null
        }

        it("is unknown when the TV no longer takes the token") {
            answer("""{"code": -32700, "message": "Parse error"}""")
            picture.mode() shouldBe null
        }
    }

    describe("switchTo") {
        it("asks for the mode by Samsung's name") {
            answer("""{"jsonrpc":"2.0","id":"1","result":{"pictureMode":"FilmmakerMode"}}""")
            picture.switchTo(PictureMode.Filmmaker)
            Json.parseToJsonElement(server.takeRequest().body!!.utf8()) shouldBe Json.parseToJsonElement(
                """{"jsonrpc":"2.0","id":1,"method":"pictureModeControl",
                    "params":{"AccessToken":"secret","pictureMode":"FilmmakerMode"}}""",
            )
        }

        it("fails when the TV refuses") {
            answer("""{"jsonrpc":"2.0","id":"1","error":{"code":-32002,"message":"Server error","data":"Failed"}}""")
            shouldThrow<GearException> { picture.switchTo(PictureMode.Dynamic) }
        }
    }
})
