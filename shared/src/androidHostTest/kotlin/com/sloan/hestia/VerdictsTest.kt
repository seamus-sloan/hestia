package com.sloan.hestia

import com.sloan.hestia.gear.HomeAssistantClient
import com.sloan.hestia.gear.Link
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

class VerdictsTest : DescribeSpec({
    describe("Verdicts") {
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

        suspend fun home(): HomeAssistantClient {
            val home = HomeAssistantClient(theaterHttp(), servers.homeAssistant, "good-token").also { it.start(scope) }
            withTimeout(5.seconds) { home.link.first { it == Link.Connected } }
            return home
        }

        it("starts with none") {
            Verdicts(home()).all() shouldBe emptyMap()
        }

        it("shows another device what was kept") {
            Verdicts(home()).keep("tmdb-1", 7.5)
            Verdicts(home()).all() shouldBe mapOf("tmdb-1" to 7.5)
        }

        it("keeps the other movies when one is scored again") {
            val verdicts = Verdicts(home())
            verdicts.keep("tmdb-1", 7.5)
            verdicts.keep("tmdb-2", 3.0)
            verdicts.keep("tmdb-2", 4.0)
            verdicts.all() shouldBe mapOf("tmdb-1" to 7.5, "tmdb-2" to 4.0)
        }

        it("leaves out what is not a score") {
            val home = home()
            home.save("hestia_ratings", Json.parseToJsonElement("""{"tmdb-1":{"Ana":8},"tmdb-2":9}"""))
            Verdicts(home).all() shouldBe mapOf("tmdb-2" to 9.0)
        }
    }

    describe("scoreText") {
        listOf(7.5 to "7.5", 8.0 to "8", 10.0 to "10").forEach { (score, text) ->
            it("writes $score as $text") {
                scoreText(score) shouldBe text
            }
        }
    }
})
