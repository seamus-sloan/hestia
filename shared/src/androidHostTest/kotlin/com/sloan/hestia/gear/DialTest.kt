package com.sloan.hestia.gear

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class DialTest : DescribeSpec({
    /** Turns a dial to each of [turns], 100 ms apart, and returns what was sent and when. */
    fun sent(vararg turns: ServiceCall): List<Pair<Duration, ServiceCall>> {
        val sent = mutableListOf<Pair<Duration, ServiceCall>>()
        runTest {
            val dial = Channel<ServiceCall>(Channel.CONFLATED)
            launch { followDial(dial, turns.first().gap) { sent += currentTime.milliseconds to it } }
            turns.forEach {
                dial.send(it)
                delay(100.milliseconds)
            }
            dial.close()
        }
        return sent
    }

    describe("followDial") {
        it("gives lights time between values, skipping to the newest") {
            val (dim, dimmer, off) = listOf(20, 10, 0).map { setBrightness(THEATER_LIGHTS, it) }

            sent(dim, dimmer, off) shouldBe listOf(Duration.ZERO to dim, 300.milliseconds to off)
        }

        it("sends every volume at once") {
            val (quiet, louder) = listOf(Tv.Theater.setVolume(20), Tv.Theater.setVolume(30))

            sent(quiet, louder) shouldBe listOf(Duration.ZERO to quiet, 100.milliseconds to louder)
        }
    }
})
