package com.sloan.hestia

import com.sloan.hestia.library.NowPlaying
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val gifted = NowPlaying("gifted", "gifted", "Gifted", length = 100.minutes)
private fun bleach(episode: Int) = NowPlaying("e$episode", "bleach", "Bleach", length = 24.minutes)

/** Looks at the screen every three seconds, as the app does. */
private class Evening {
    private val watch = FilmWatch()
    private var now = Instant.fromEpochSeconds(0)

    fun see(film: NowPlaying?, creditsAt: Duration? = null, after: Duration = 3.seconds): Cue? {
        now += after
        return watch.see(film, creditsAt, now)
    }

    /** Returns everything that happens while [film] stays on the screen for [length]. */
    fun hold(film: NowPlaying?, length: Duration) = List((length / 3.seconds).toInt()) { see(film) }.filterNotNull()
}

class FilmWatchTest : DescribeSpec({
    lateinit var evening: Evening

    beforeEach {
        evening = Evening()
        evening.see(null)
    }

    describe("start") {
        it("comes when a film appears") {
            evening.see(gifted) shouldBe Cue.Start
        }

        it("comes once") {
            evening.see(gifted)
            evening.hold(gifted, 1.minutes) shouldBe emptyList()
        }

        it("does not come for a film that was on before the app looked") {
            Evening().see(gifted) shouldBe null
        }

        it("does not come for the next episode after a short gap") {
            evening.see(bleach(1))
            evening.hold(null, 15.seconds)
            evening.see(bleach(2)) shouldBe null
        }

        it("comes when another film replaces the one playing") {
            evening.see(gifted)
            evening.see(bleach(1)) shouldBe Cue.Start
        }

        it("comes again when someone goes back from the credits") {
            evening.see(gifted)
            evening.see(gifted.copy(position = 95.minutes), creditsAt = 94.minutes)
            evening.see(gifted.copy(position = 60.minutes), creditsAt = 94.minutes) shouldBe Cue.Start
        }
    }

    describe("end") {
        it("comes when the credits start") {
            evening.see(gifted)
            val credits = gifted.copy(position = 94.minutes)
            evening.see(credits, creditsAt = 94.minutes) shouldBe Cue.End(credits)
        }

        it("does not come again when the film stops after its credits") {
            evening.see(gifted)
            evening.see(gifted.copy(position = 94.minutes), creditsAt = 94.minutes)
            evening.hold(null, 1.minutes) shouldBe emptyList()
        }

        it("comes when a film stops") {
            evening.see(gifted)
            evening.hold(null, 1.minutes) shouldBe listOf(Cue.End(gifted))
        }

        it("waits longer after an episode in case another follows") {
            evening.see(bleach(1))
            evening.hold(null, 18.seconds) shouldBe emptyList()
            evening.hold(null, 6.seconds) shouldBe listOf(Cue.End(bleach(1)))
        }

        it("does not come when the app was away while the film ended") {
            evening.see(gifted)
            evening.see(null, after = 8.minutes)
            evening.hold(null, 1.minutes) shouldBe emptyList()
        }
    }
})
