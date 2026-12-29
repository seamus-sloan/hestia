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

private val gifted = mapOf("Ana" to 8.5, "Ben" to 8.0)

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

        suspend fun device(): Verdicts {
            val home = HomeAssistantClient(theaterHttp(), servers.homeAssistant, "good-token").also { it.start(scope) }
            withTimeout(5.seconds) { home.link.first { it == Link.Connected } }
            return Verdicts(home)
        }

        it("starts with none") {
            device().all() shouldBe emptyMap()
        }

        it("shows another device what was kept") {
            device().keep("tmdb-1", gifted)
            device().all() shouldBe mapOf("tmdb-1" to gifted)
        }

        it("keeps the other movies when one is judged again") {
            val verdicts = device()
            verdicts.keep("tmdb-1", gifted)
            verdicts.keep("tmdb-2", mapOf("Ana" to 3.0))
            verdicts.keep("tmdb-2", mapOf("Ana" to 4.0))
            verdicts.all() shouldBe mapOf("tmdb-1" to gifted, "tmdb-2" to mapOf("Ana" to 4.0))
        }
    }

    describe("score") {
        listOf(
            gifted to "8.25",
            mapOf("Ana" to 8.0, "Ben" to 9.0) to "8.5",
            mapOf("Ana" to 7.0) to "7",
            mapOf("Ana" to 7.0, "Ben" to 7.0, "Cy" to 8.0) to "7.33",
        ).forEach { (verdict, expected) ->
            it("averages ${verdict.values.joinToString(" ")} to $expected") {
                verdict.score shouldBe expected
            }
        }
    }
})
