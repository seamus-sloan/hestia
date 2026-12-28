package com.sloan.hestia

import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.Gear
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Key
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.library.Player
import com.sloan.hestia.library.ProjectorPlayer
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val OK = Tv.LivingRoom.press(Key.Ok)

/**
 * A Roku TV whose Jellyfin says what it plays only after [checksUntilPlaying] questions, and whose YouTube plays once
 * OK was pressed [oksNeeded] times, as it asks who's watching and misses keys while it loads.
 */
private class FakeRoku(private var checksUntilPlaying: Int = 0, private val oksNeeded: Int = 0) : Gear, ProjectorPlayer {
    val calls = mutableListOf<ServiceCall>()

    override fun entity(entityId: String) =
        Entity(if (calls.count { it == OK } >= oksNeeded) "playing" else "on", JsonObject(mapOf("app_name" to JsonPrimitive("YouTube"))))

    override suspend fun call(call: ServiceCall) {
        calls += call
    }

    override suspend fun projector() = Player("roku", if (checksUntilPlaying-- > 0) null else NowPlaying("m1", "m1", "Gifted"))

    override suspend fun play(player: Player, itemId: String, from: Duration) = error("Jellyfin on Roku can't be told to play")

    override suspend fun seek(player: Player, position: Duration) = error("Jellyfin on Roku can't be told to jump")

    override suspend fun pause(player: Player) = error("Jellyfin on Roku can't be told to pause")
}

private fun launch(app: String, vararg extra: Pair<String, String>) = ServiceCall(
    "media_player", "play_media", Env.LIVING_ROOM_TV,
    mapOf("media_content_type" to "app", "media_content_id" to app, "extra" to mapOf(*extra)),
)

class LivingRoomTest : DescribeSpec({
    describe("play") {
        it("opens Jellyfin on the movie and waits until it plays") {
            runTest {
                val fake = FakeRoku(checksUntilPlaying = 3)
                LivingRoom(fake, fake).play("m1", 5.minutes)
                fake.calls shouldBe listOf(launch("592369", "content_id" to "m1", "media_type" to "video"))
            }
        }

        it("gives up when the movie never starts") {
            runTest {
                val fake = FakeRoku(checksUntilPlaying = Int.MAX_VALUE)
                shouldThrow<GearException> { LivingRoom(fake, fake).play("m1") }
            }
        }
    }

    describe("watch") {
        it("opens YouTube on the video") {
            runTest {
                val fake = FakeRoku()
                LivingRoom(fake, fake).watch("https://www.youtube.com/watch?v=abc")
                fake.calls.first() shouldBe launch("837", "content_id" to "abc", "media_type" to "video")
            }
        }

        (0..2).forEach { needed ->
            it("presses ok $needed times when the video needs that to start") {
                runTest {
                    val fake = FakeRoku(oksNeeded = needed)
                    LivingRoom(fake, fake).watch("https://youtu.be/abc")
                    fake.calls.count { it == OK } shouldBe needed
                }
            }
        }

        it("gives up when the video never starts") {
            runTest {
                val fake = FakeRoku(oksNeeded = Int.MAX_VALUE)
                shouldThrow<GearException> { LivingRoom(fake, fake).watch("https://youtu.be/abc") }
            }
        }
    }

    describe("open") {
        it("opens the app by itself") {
            runTest {
                val fake = FakeRoku()
                LivingRoom(fake, fake).open(App.Jellyfin)
                fake.calls shouldBe listOf(launch("592369"))
            }
        }
    }

    describe("switchTo") {
        listOf(Mode.Movie to "turn_on", Mode.Off to "turn_off").forEach { (mode, service) ->
            it("sends $service for $mode") {
                runTest {
                    val fake = FakeRoku()
                    LivingRoom(fake, fake).switchTo(mode)
                    fake.calls shouldBe listOf(ServiceCall("media_player", service, Env.LIVING_ROOM_TV))
                }
            }
        }
    }
})
