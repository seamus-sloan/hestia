package com.sloan.hestia.youtube

import com.sloan.hestia.theaterHttp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlinx.io.IOException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

class GoogleSignInTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var signIn: GoogleSignIn

    beforeEach {
        server = MockWebServer().apply { start() }
        signIn = GoogleSignIn(theaterHttp(), GoogleClient("id", "secret"), server.url("/").toString(), checkEvery = Duration.ZERO)
        server.enqueue(MockResponse.Builder().body("""{"device_code":"device","user_code":"ABCD-EFGH"}""").build())
    }
    afterEach { server.close() }

    fun answer(status: Int, body: String) = server.enqueue(MockResponse.Builder().code(status).body(body).build())

    describe("GoogleSignIn") {
        it("returns a refresh token once the code is approved") {
            answer(428, """{"error":"authorization_pending"}""")
            answer(200, """{"access_token":"access","refresh_token":"refresh"}""")

            val code = signIn.begin()

            code.digits shouldBe "ABCD-EFGH"
            signIn.finish(code) shouldBe "refresh"
        }

        it("asks only to read YouTube") {
            signIn.begin()
            server.takeRequest().body!!.utf8() shouldBe
                "client_id=id&scope=https%3A%2F%2Fwww.googleapis.com%2Fauth%2Fyoutube.readonly"
        }

        it("stops waiting when the code is refused") {
            answer(403, """{"error":"access_denied"}""")
            shouldThrow<IOException> { signIn.finish(signIn.begin()) }
        }
    }
})
