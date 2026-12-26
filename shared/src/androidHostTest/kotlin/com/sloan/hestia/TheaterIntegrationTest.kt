package com.sloan.hestia

import com.sloan.hestia.gear.HomeAssistantClient
import com.sloan.hestia.gear.Link
import com.sloan.hestia.library.JellyfinClient
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

class TheaterIntegrationTest : DescribeSpec({
    lateinit var servers: FakeServers
    lateinit var scope: CoroutineScope

    beforeEach {
        servers = FakeServers()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
    afterEach {
        scope.cancel()
        servers.close()
    }

    suspend fun connectedTheater(): Theater {
        val http = theaterHttp()
        val home = HomeAssistantClient(http, servers.homeAssistant, "good-token").also { it.start(scope) }
        withTimeout(5.seconds) { home.link.first { it == Link.Connected } }
        return Theater(home, JellyfinClient(http, servers.jellyfin, "jellyfin-token"))
    }

    describe("play") {
        it("opens Jellyfin through Home Assistant") {
            connectedTheater().play("m1")

            servers.home.calls.map { it["service_data"] } shouldContain
                Json.parseToJsonElement("""{"activity":"theater://jellyfin"}""")
        }

        it("starts the item on the projector") {
            connectedTheater().play("m1")

            servers.playing shouldBe "m1"
        }
    }
})
