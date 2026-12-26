package com.sloan.hestia

import com.sloan.hestia.gear.GOOGLE_TV_REMOTE
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.RECEIVER
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.WAKE_PROJECTOR
import com.sloan.hestia.gear.callsFor
import com.sloan.hestia.gear.openLink
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.library.Player
import com.sloan.hestia.library.ProjectorPlayer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

private val openJellyfin = openLink("theater://jellyfin")

/**
 * A theater whose projector wakes after [wakesNeeded] packets. Its Jellyfin app opens on request, and the server lists
 * it from the start when [listedWhileClosed], as a real one does after the projector sleeps. Plays sent before the app
 * has been opened [opensNeeded] times are lost.
 */
private class FakeTheater(
    private var wakesNeeded: Int = 0,
    private val opensNeeded: Int = 1,
    private val listedWhileClosed: Boolean = false,
    private var playing: NowPlaying? = null,
    private val failOn: ServiceCall? = null,
) : Gear, ProjectorPlayer {
    val calls = mutableListOf<ServiceCall>()
    var wakes = 0
        private set
    var receiverSource = ""
    private val isOpen get() = playing != null || calls.count { it == openJellyfin } >= opensNeeded

    override fun isOn(entityId: String) = entityId == GOOGLE_TV_REMOTE && wakesNeeded <= 0

    override suspend fun call(call: ServiceCall) {
        if (call == failOn) throw GearException("projector_asleep")
        if (call == WAKE_PROJECTOR) {
            wakes++
            wakesNeeded--
            return
        }
        calls += call
        if (call.entityId == RECEIVER) (call.data["source"] as? String)?.let { receiverSource = it }
    }

    override suspend fun projector() = if (isOpen || listedWhileClosed) Player("projector", playing) else null

    override suspend fun play(player: Player, itemId: String, from: Duration) {
        if (isOpen) playing = showing(itemId)
    }

    override suspend fun seek(player: Player, position: Duration) = error("The theater never jumps")

    override suspend fun pause(player: Player) = error("The theater never pauses")

    fun nowPlaying() = playing?.itemId
}

private fun showing(itemId: String) = NowPlaying(itemId, artId = itemId, title = "Title of $itemId")

private fun theater(fake: FakeTheater) = Theater(gear = fake, jellyfin = fake)

class TheaterTest : DescribeSpec({
    describe("play") {
        it("sets up the theater before opening Jellyfin") {
            runTest {
                val fake = FakeTheater()
                theater(fake).play("m1")
                fake.calls shouldBe callsFor(Mode.Movie) + openJellyfin
            }
        }

        it("starts the movie when the server still lists a closed Jellyfin") {
            runTest {
                val fake = FakeTheater(opensNeeded = 2, listedWhileClosed = true)
                theater(fake).play("m1")
                fake.nowPlaying() shouldBe "m1"
            }
        }

        it("replaces a movie that is already playing without reopening Jellyfin") {
            runTest {
                val fake = FakeTheater(playing = showing("m0"))
                theater(fake).play("m1")
                fake.nowPlaying() shouldBe "m1"
                fake.calls shouldBe callsFor(Mode.Movie)
            }
        }

        it("gives up when Jellyfin never opens") {
            runTest {
                val fake = FakeTheater(opensNeeded = Int.MAX_VALUE)
                shouldThrow<GearException> { theater(fake).play("m1") }
                fake.nowPlaying() shouldBe null
            }
        }
    }

    describe("watch") {
        it("opens the address once the theater is ready") {
            runTest {
                val fake = FakeTheater(wakesNeeded = 1)
                theater(fake).watch("https://www.youtube.com/watch?v=abc")
                fake.calls.take(4) shouldBe callsFor(Mode.Movie) + openLink("https://www.youtube.com/watch?v=abc")
            }
        }
    }

    describe("switchTo") {
        it("wakes a sleeping projector until it is on") {
            runTest {
                val fake = FakeTheater(wakesNeeded = 3)
                theater(fake).switchTo(Mode.Movie)
                fake.wakes shouldBe 3
            }
        }

        it("restores the sound when the receiver changes input while waking") {
            runTest {
                val fake = FakeTheater(wakesNeeded = 1)
                val handshake = launch {
                    delay(6.seconds)
                    fake.receiverSource = "CBL/SAT"
                }
                theater(fake).switchTo(Mode.Movie)
                handshake.join()
                fake.receiverSource shouldBe "TV Audio"
            }
        }

        it("sends nothing else when the projector stays asleep") {
            runTest {
                val fake = FakeTheater(wakesNeeded = Int.MAX_VALUE)
                shouldThrow<GearException> { theater(fake).switchTo(Mode.Movie) }
                fake.calls.shouldBeEmpty()
            }
        }

        it("lets a sleeping projector sleep when turning everything off") {
            runTest {
                val fake = FakeTheater(wakesNeeded = 1)
                theater(fake).switchTo(Mode.Off)
                fake.wakes shouldBe 0
            }
        }

        it("turns off the rest when one device fails") {
            runTest {
                val (projectorOff, receiverOff, lightsOff) = callsFor(Mode.Off)
                val fake = FakeTheater(failOn = projectorOff)
                shouldThrow<GearException> { theater(fake).switchTo(Mode.Off) }
                fake.calls shouldBe listOf(receiverOff, lightsOff)
            }
        }
    }
})
