package com.sloan.hestia

import com.sloan.hestia.gear.HomeAssistantClient
import com.sloan.hestia.gear.Link
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.appendPathSegments
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest

class HttpTest : DescribeSpec({
    lateinit var home: MockWebServer
    lateinit var external: MockWebServer

    fun serverAnswering(name: String, port: Int = 0) = MockWebServer().apply {
        dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                if (request.method == "HEAD") MockResponse() else MockResponse(body = "$name ${request.url.encodedPath}")
        }
        start(port)
    }

    fun MockWebServer.address() = "http://$hostName:$port"

    suspend fun HttpClient.askHome() = send(home.address()) { url.appendPathSegments("Items") }.bodyAsText()

    beforeEach {
        home = serverAnswering("home")
        external = serverAnswering("external")
    }
    afterEach {
        home.close()
        external.close()
    }

    describe("theaterHttp") {
        it("uses the home address when the external one doesn't answer") {
            val http = theaterHttp(mapOf(home.address() to external.address()))
            external.close()

            http.askHome() shouldBe "home /Items"
        }

        it("uses the external address when the home one doesn't answer") {
            val http = theaterHttp(mapOf(home.address() to external.address()))
            home.close()

            http.askHome() shouldBe "external /Items"
        }

        it("looks again after the address in use fails") {
            val http = theaterHttp(mapOf(home.address() to external.address()))
            external.close()
            http.askHome()
            home.close()
            shouldThrow<IOException> { http.askHome() }
            external = serverAnswering("external", external.port)

            http.askHome() shouldBe "external /Items"
        }

        it("opens a WebSocket at the external address") {
            val homeAddress = home.address()
            home.close()
            val scope = CoroutineScope(Dispatchers.IO)
            FakeServers().use { servers ->
                val http = theaterHttp(mapOf(homeAddress to servers.homeAssistant.removeSuffix("/home")))
                val client = HomeAssistantClient(http, "$homeAddress/home", "good-token").also { it.start(scope) }

                withTimeout(5.seconds) { client.link.first { it == Link.Connected } } shouldBe Link.Connected
            }
            scope.cancel()
        }
    }
})
