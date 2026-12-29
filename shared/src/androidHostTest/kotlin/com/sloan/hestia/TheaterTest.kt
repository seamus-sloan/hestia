package com.sloan.hestia

import com.sloan.hestia.gear.BEFORE_FILM
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.FORGET_LIGHTS
import com.sloan.hestia.gear.GOOGLE_TV_REMOTE
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.PROJECTOR
import com.sloan.hestia.gear.PROJECTOR_CAST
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val openJellyfin = openLink("theater://jellyfin")
private const val VIDEO = "https://www.youtube.com/watch?v=abc"

private fun youTube(state: String, title: String = "") =
    Entity(state, JsonObject(mapOf("app_name" to JsonPrimitive("YouTube"), "media_title" to JsonPrimitive(title))))

private fun on(source: String) = Entity("on", JsonObject(mapOf("source" to JsonPrimitive(source))))

private val offScreen = Entity("off", JsonObject(emptyMap()))
private val unheard = Entity("unavailable", JsonObject(emptyMap()))
private val zoo = youTube("playing", "Me at the zoo")

/**
 * A theater whose projector wakes after [wakesNeeded] packets. Its Jellyfin app opens on request, and the server lists
 * it from the start when [listedWhileClosed], as a real one does after the projector sleeps. Plays sent before the app
 * has been opened [opensNeeded] times are lost. Each opening of a video goes through the next list in [videoOpenings],
 * and stays at the last thing it says.
 */
private class FakeTheater(
    private var wakesNeeded: Int = 0,
    private val opensNeeded: Int = 1,
    private val listedWhileClosed: Boolean = false,
    private var playing: NowPlaying? = null,
    private val failOn: ServiceCall? = null,
    private val videoOpenings: List<List<Entity>> = listOf(listOf(zoo)),
    private var cast: List<Entity> = listOf(offScreen),
    private val inputs: Map<String, Entity> = emptyMap(),
) : Gear, ProjectorPlayer {
    val calls = mutableListOf<ServiceCall>()
    var wakes = 0
        private set
    var receiverSource = ""
    private val isOpen get() = playing != null || calls.count { it == openJellyfin } >= opensNeeded

    override fun entity(entityId: String) = when (entityId) {
        GOOGLE_TV_REMOTE -> Entity(if (wakesNeeded <= 0) "on" else "off", JsonObject(emptyMap()))
        PROJECTOR_CAST -> cast.first().also { cast = cast.drop(1).ifEmpty { cast } }
        else -> inputs[entityId]
    }

    override suspend fun call(call: ServiceCall) {
        if (call == failOn) throw GearException("projector_asleep")
        if (call == WAKE_PROJECTOR) {
            wakes++
            wakesNeeded--
            return
        }
        calls += call
        if (call == openLink(VIDEO)) cast = videoOpenings[calls.count { it == call } - 1]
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
                theater(fake).watch(VIDEO)
                fake.calls.take(4) shouldBe callsFor(Mode.Movie) + openLink(VIDEO)
            }
        }

        mapOf(
            "YouTube asks who's watching" to listOf(youTube("idle"), zoo, youTube("paused")),
            "the home screen covers the video" to listOf(youTube("idle"), offScreen),
        ).forEach { (what, says) ->
            it("opens the video again when $what") {
                runTest {
                    val fake = FakeTheater(videoOpenings = listOf(says, listOf(zoo)))
                    theater(fake).watch(VIDEO)
                    fake.calls.count { it == openLink(VIDEO) } shouldBe 2
                }
            }
        }

        mapOf(
            "is slow to load" to listOf(youTube("idle"), youTube("idle"), youTube("playing"), zoo),
            "can't be seen for a minute after waking" to List(60) { unheard } + zoo,
        ).forEach { (what, says) ->
            it("opens a video once when it $what") {
                runTest {
                    val fake = FakeTheater(videoOpenings = listOf(says))
                    theater(fake).watch(VIDEO)
                    fake.calls.count { it == openLink(VIDEO) } shouldBe 1
                }
            }
        }

        it("opens a video straight away when the projector and receiver are already set") {
            runTest {
                val fake = FakeTheater(inputs = mapOf(PROJECTOR to on("Home"), RECEIVER to on("TV Audio")))
                theater(fake).watch(VIDEO)
                fake.calls.filter { it.entityId == PROJECTOR }.shouldBeEmpty()
            }
        }

        mapOf(
            "the projector shows the PlayStation" to mapOf(PROJECTOR to on("HDMI 3"), RECEIVER to on("TV Audio")),
            "the receiver plays the PlayStation" to mapOf(PROJECTOR to on("Home"), RECEIVER to on("PlayStation 5")),
        ).forEach { (what, inputs) ->
            it("sets every input first when $what") {
                runTest {
                    val fake = FakeTheater(inputs = inputs)
                    theater(fake).watch(VIDEO)
                    fake.calls shouldBe callsFor(Mode.Movie) + openLink(VIDEO)
                }
            }
        }

        it("opens a video once when it was already playing") {
            runTest {
                val fake = FakeTheater(cast = listOf(zoo))
                theater(fake).watch(VIDEO)
                fake.calls.count { it == openLink(VIDEO) } shouldBe 1
            }
        }

        it("gives up on a video that never plays") {
            runTest {
                val fake = FakeTheater(videoOpenings = List(20) { listOf(offScreen) })
                shouldThrow<GearException> { theater(fake).watch(VIDEO) }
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

        it("leaves the lights alone when only the screen turns off") {
            runTest {
                val fake = FakeTheater()
                theater(fake).turnScreenOff()
                fake.calls shouldBe listOf(
                    ServiceCall("media_player", "turn_off", PROJECTOR),
                    ServiceCall("media_player", "turn_off", RECEIVER),
                )
            }
        }

        it("keeps the lights off after a film that was turned off with everything else") {
            runTest {
                val fake = FakeTheater(inputs = mapOf(BEFORE_FILM to Entity("unknown", JsonObject(emptyMap()))))
                theater(fake).switchTo(Mode.Off)
                fake.calls shouldBe callsFor(Mode.Off) + FORGET_LIGHTS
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
                val calls = callsFor(Mode.Off)
                val fake = FakeTheater(failOn = calls.first())
                shouldThrow<GearException> { theater(fake).switchTo(Mode.Off) }
                fake.calls shouldBe calls.drop(1)
            }
        }
    }
})
