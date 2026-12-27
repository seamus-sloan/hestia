package com.sloan.hestia.gear

import com.sloan.hestia.StatusException
import com.sloan.hestia.theaterHttp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

class SamsungTvTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var tv: SamsungTv

    beforeEach {
        server = MockWebServer().apply { start() }
        tv = SamsungTv(theaterHttp(), apps = server.url("/").toString(), casting = server.url("/").toString())
    }
    afterEach { server.close() }

    fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse(code = code, body = body))

    describe("isOn") {
        listOf("on" to true, "standby" to false).forEach { (power, on) ->
            it("is $on in $power") {
                answer("""{"device":{"PowerState":"$power"}}""")
                tv.isOn() shouldBe on
                server.takeRequest().url.encodedPath shouldBe "/api/v2/"
            }
        }

        it("is false when nothing answers") {
            server.close()
            tv.isOn() shouldBe false
        }
    }

    describe("isShowing") {
        it("is false for an app that another one covers") {
            answer("""{"name":"Jellyfin","running":true,"visible":false}""")
            tv.isShowing(App.Jellyfin) shouldBe false
            server.takeRequest().url.encodedPath shouldBe "/api/v2/applications/AprZAARz4r.Jellyfin"
        }

        it("is true for the app in front") {
            answer("""{"name":"YouTube","running":true,"visible":true}""")
            tv.isShowing(App.YouTube) shouldBe true
        }
    }

    describe("open") {
        it("asks the TV to start the app") {
            answer("true")
            tv.open(App.Jellyfin)

            val request = server.takeRequest()
            request.method shouldBe "POST"
            request.url.encodedPath shouldBe "/api/v2/applications/AprZAARz4r.Jellyfin"
        }

        it("fails when the TV refuses") {
            answer("", code = 503)
            shouldThrow<StatusException> { tv.open(App.Jellyfin) }.status shouldBe 503
        }
    }

    describe("openVideo") {
        it("names the video and the app that asks") {
            answer("", code = 201)
            tv.openVideo("abc")

            val request = server.takeRequest()
            request.method shouldBe "POST"
            request.url.encodedPath shouldBe "/ws/apps/YouTube"
            request.headers["Origin"] shouldBe "package:com.sloan.hestia"
            request.body!!.utf8() shouldBe "v=abc"
        }
    }
})
