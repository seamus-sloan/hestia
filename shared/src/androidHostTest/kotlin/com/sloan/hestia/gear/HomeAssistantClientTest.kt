package com.sloan.hestia.gear

import com.sloan.hestia.theaterHttp
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

class HomeAssistantClientTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var scope: CoroutineScope

    beforeEach {
        server = MockWebServer().apply { start() }
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
    afterEach {
        scope.cancel()
        server.close()
    }

    fun serve(home: FakeHomeAssistant) =
        server.enqueue(MockResponse.Builder().webSocketUpgrade(home).build())

    fun client(token: String = "good-token") =
        HomeAssistantClient(theaterHttp(), server.url("/").toString(), token, retryDelay = 50.milliseconds)
            .also { it.start(scope) }

    suspend fun HomeAssistantClient.awaitReceiver(state: String) =
        withTimeout(5.seconds) { entities.first { it[RECEIVER]?.state == state } }

    describe("HomeAssistantClient") {
        it("publishes entities after signing in") {
            serve(FakeHomeAssistant("on"))
            client().awaitReceiver("on").getValue(RECEIVER).number("volume_level") shouldBe 0.41
        }

        it("remembers when an entity last changed") {
            serve(FakeHomeAssistant("on"))
            client().awaitReceiver("on").getValue(PROJECTOR).changedAt shouldBe Instant.parse("2026-12-25T21:00:00Z")
        }

        it("updates an entity when it changes") {
            val home = FakeHomeAssistant("on").also(::serve)
            val client = client()
            client.awaitReceiver("on")

            home.reportReceiver("off")

            client.awaitReceiver("off").getValue(RECEIVER).state shouldBe "off"
        }

        it("sends a call to its entity") {
            val home = FakeHomeAssistant("on").also(::serve)
            val client = client()
            client.awaitReceiver("on")

            client.call(ServiceCall("media_player", "select_source", RECEIVER, mapOf("source" to "PlayStation 5")))

            val sent = home.calls.single()
            sent["domain"] shouldBe Json.parseToJsonElement("\"media_player\"")
            sent["service"] shouldBe Json.parseToJsonElement("\"select_source\"")
            sent["target"] shouldBe Json.parseToJsonElement("""{"entity_id":"$RECEIVER"}""")
            sent["service_data"] shouldBe Json.parseToJsonElement("""{"source":"PlayStation 5"}""")
        }

        it("sends lists and nested values as they are") {
            val home = FakeHomeAssistant("on").also(::serve)
            val client = client()
            client.awaitReceiver("on")

            client.call(ServiceCall("remote", "send_command", PROJECTOR, mapOf("command" to listOf("left", "play"), "extra" to mapOf("id" to 7))))

            home.calls.single()["service_data"] shouldBe Json.parseToJsonElement("""{"command":["left","play"],"extra":{"id":7}}""")
        }

        listOf(
            "the receiver is already on" to ServiceCall("media_player", "turn_on", RECEIVER),
            "the receiver is already on that input" to
                ServiceCall("media_player", "select_source", RECEIVER, mapOf("source" to "TV Audio")),
            "the receiver is already at that volume" to Tv.Theater.setVolume(41),
        ).forEach { (condition, call) ->
            it("sends nothing when $condition") {
                val home = FakeHomeAssistant("on").also(::serve)
                val client = client()
                client.awaitReceiver("on")

                client.call(call)

                home.calls.shouldBeEmpty()
            }
        }

        it("reselects the projector input because its reported input lags") {
            val home = FakeHomeAssistant("on").also(::serve)
            val client = client()
            client.awaitReceiver("on")

            client.call(ServiceCall("media_player", "select_source", PROJECTOR, mapOf("source" to "Home")))

            home.calls.size shouldBe 1
        }

        it("fails a call Home Assistant refuses") {
            serve(FakeHomeAssistant("on"))
            val client = client()
            client.awaitReceiver("on")

            shouldThrow<GearException> { client.call(ServiceCall("media_player", "turn_off", RECEIVER)) }
        }

        it("reconnects after Home Assistant restarts") {
            val beforeRestart = FakeHomeAssistant("on").also(::serve)
            serve(FakeHomeAssistant("off"))
            val client = client()
            client.awaitReceiver("on")

            beforeRestart.socket.close(1001, "restarting")

            client.awaitReceiver("off").getValue(RECEIVER).state shouldBe "off"
        }

        it("reports a rejected token") {
            serve(FakeHomeAssistant("on"))
            val client = client(token = "revoked")

            withTimeout(5.seconds) { client.link.first { it == Link.TokenRejected } } shouldBe Link.TokenRejected
        }
    }
})
