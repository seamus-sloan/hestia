package com.sloan.hestia

import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.SmartTv
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.library.Player
import com.sloan.hestia.library.ProjectorPlayer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest

/**
 * A TV that is on after [wakesNeeded] packets, then refuses apps [refusals] times. Jellyfin is listed even while another
 * app covers it, as on the real one, but loses what it is told until it is in front, and forgets the first
 * [forgottenSessions] sessions.
 */
private class FakeBedroom(
    private var wakesNeeded: Int = 0,
    private var refusals: Int = 0,
    private var forgottenSessions: Int = 0,
    private var showing: App? = null,
) : Gear, SmartTv, ProjectorPlayer {
    val calls = mutableListOf<ServiceCall>()
    var playing: String? = null
        private set
    var startedAt = Duration.ZERO
        private set
    var video: String? = null
        private set

    override fun entity(entityId: String): Entity? = null

    override suspend fun call(call: ServiceCall) {
        calls += call
        if (call.service == "press") wakesNeeded--
    }

    override suspend fun isOn() = wakesNeeded <= 0

    override suspend fun isShowing(app: App) = showing == app

    override suspend fun open(app: App) {
        if (refusals-- > 0) throw StatusException("TV", 503)
        showing = app
    }

    override suspend fun openVideo(id: String) {
        open(App.YouTube)
        video = id
    }

    override suspend fun projector() = Player("tv", playing?.let { NowPlaying(it, it, "Title of $it") })

    override suspend fun play(player: Player, itemId: String, from: Duration) {
        if (forgottenSessions-- > 0) throw StatusException("Jellyfin", 404)
        if (showing != App.Jellyfin) return
        playing = itemId
        startedAt = from
    }

    override suspend fun seek(player: Player, position: Duration) = error("The bedroom never jumps")

    override suspend fun pause(player: Player) = error("The bedroom never pauses")
}

private fun bedroom(fake: FakeBedroom) = Bedroom(gear = fake, tv = fake, jellyfin = fake)

class BedroomTest : DescribeSpec({
    describe("play") {
        mapOf(
            "from another app" to FakeBedroom(showing = App.YouTube),
            "on a sleeping TV" to FakeBedroom(wakesNeeded = 3),
            "on a TV that refuses apps after waking" to FakeBedroom(wakesNeeded = 1, refusals = 2),
            "when Jellyfin forgot its session" to FakeBedroom(forgottenSessions = 1),
        ).forEach { (what, fake) ->
            it("starts the movie $what") {
                runTest {
                    bedroom(fake).play("m1", 5.minutes)
                    fake.playing shouldBe "m1"
                    fake.startedAt shouldBe 5.minutes
                }
            }
        }

        it("gives up when the TV never opens Jellyfin") {
            runTest {
                val fake = FakeBedroom(refusals = Int.MAX_VALUE)
                shouldThrow<GearException> { bedroom(fake).play("m1") }
                fake.playing shouldBe null
            }
        }
    }

    describe("watch") {
        listOf("https://www.youtube.com/watch?v=abc&t=5", "https://youtu.be/abc").forEach { address ->
            it("opens the video at $address") {
                runTest {
                    val fake = FakeBedroom(showing = App.Jellyfin)
                    bedroom(fake).watch(address)
                    fake.video shouldBe "abc"
                }
            }
        }
    }

    describe("switchTo") {
        it("turns off a TV that is on") {
            runTest {
                val fake = FakeBedroom()
                bedroom(fake).switchTo(Mode.Off)
                fake.calls shouldBe listOf(ServiceCall("media_player", "turn_off", Env.BEDROOM_TV))
            }
        }

        it("leaves a sleeping TV alone when turning it off") {
            runTest {
                val fake = FakeBedroom(wakesNeeded = 1)
                bedroom(fake).switchTo(Mode.Off)
                fake.calls.shouldBeEmpty()
            }
        }
    }
})
