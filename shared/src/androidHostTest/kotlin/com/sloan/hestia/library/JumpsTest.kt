package com.sloan.hestia.library

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource

/** Behaves like Jellyfin on the projector: a jump starts a paused film, and nothing else is heard for a second. */
private class FakeProjector(private val clock: TimeSource, var paused: Boolean) : ProjectorPlayer {
    var position = 60.seconds
        private set
    private var jumped: TimeMark? = null
    private val busy get() = jumped?.let { it.elapsedNow() < 1.seconds } == true

    override suspend fun projector() =
        Player("projector", NowPlaying("cat", "cat", "The Cat Returns", paused = paused, position = position))

    override suspend fun play(player: Player, itemId: String, from: Duration) = error("Not asked for")

    override suspend fun seek(player: Player, position: Duration) {
        if (busy) return
        jumped = clock.markNow()
        this.position = position
        paused = false
    }

    override suspend fun pause(player: Player) {
        if (!busy) paused = true
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class JumpsTest : DescribeSpec({
    /** Runs [presses] on a film that starts [paused] and returns the projector once everything has settled. */
    fun after(paused: Boolean, presses: suspend TestScope.(Jumps) -> Unit): FakeProjector {
        lateinit var projector: FakeProjector
        runTest {
            projector = FakeProjector(testTimeSource, paused)
            val jumps = Jumps(projector)
            val following = launch { jumps.follow { it() } }
            presses(jumps)
            advanceUntilIdle()
            following.cancel()
        }
        return projector
    }

    describe("jumpTo") {
        listOf(true, false).forEach { paused ->
            it("leaves a film ${if (paused) "paused" else "playing"} as it was") {
                after(paused) { it.jumpTo(50.seconds) }.paused shouldBe paused
            }
        }

        it("reaches the last place asked for during a jump") {
            val projector = after(paused = true) { jumps ->
                listOf(50, 40, 30).forEach {
                    jumps.jumpTo(it.seconds)
                    delay(300.milliseconds)
                }
            }

            projector.position shouldBe 30.seconds
            projector.paused shouldBe true
        }
    }

    describe("togglePause") {
        it("plays a paused film on after the jump under way") {
            val projector = after(paused = true) {
                it.jumpTo(50.seconds)
                runCurrent()
                it.togglePause() shouldBe true
            }

            projector.paused shouldBe false
        }

        it("does nothing between jumps") {
            after(paused = true) { it.togglePause() shouldBe false }
        }
    }
})
