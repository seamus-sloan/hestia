package com.sloan.hestia

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

class SignInTest : DescribeSpec({
    lateinit var server: MockWebServer

    beforeEach { server = MockWebServer().apply { start() } }
    afterEach { server.close() }

    fun answer(body: String, vararg headers: Pair<String, String>) = server.enqueue(
        MockResponse.Builder().body(body).apply { headers.forEach { (name, value) -> addHeader(name, value) } }.build(),
    )

    fun address() = server.url("/").toString()

    describe("JellyfinSignIn") {
        it("returns a token once the code is approved") {
            val signIn = JellyfinSignIn(theaterHttp(), address(), checkEvery = Duration.ZERO)
            answer("""{"Code":"123456","Secret":"s3"}""")
            answer("""{"Authenticated":false}""")
            answer("""{"Authenticated":true}""")
            answer("""{"AccessToken":"token"}""")

            val code = signIn.begin()

            code.digits shouldBe "123456"
            signIn.finish(code) shouldBe "token"
        }
    }

    describe("SeerrSignIn") {
        it("returns the session cookie once the code is approved") {
            val signIn = SeerrSignIn(theaterHttp(), address(), checkEvery = Duration.ZERO)
            answer("""{"code":"123456","secret":"s3"}""")
            answer("""{"authenticated":true}""")
            answer("{}", "Set-Cookie" to "connect.sid=s%3Aabc.def; Path=/; HttpOnly")

            signIn.finish(signIn.begin()) shouldBe "connect.sid=s%3Aabc.def"
        }
    }
})
