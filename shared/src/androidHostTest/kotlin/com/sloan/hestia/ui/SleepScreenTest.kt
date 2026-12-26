package com.sloan.hestia.ui

import com.sloan.hestia.library.NowPlaying
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class SleepScreenTest : DescribeSpec({
    describe("ending") {
        val film = NowPlaying("cat", "cat", "The Cat Returns", position = 31.minutes, length = 75.minutes)
        val now = Instant.parse("2026-12-26T21:05:00Z")

        it("says when a playing film ends") {
            ending(film, now, TimeZone.UTC) shouldBe "44 min left, ends at 9:49 PM"
        }

        it("promises no time while paused") {
            ending(film.copy(paused = true), now, TimeZone.UTC) shouldBe "Paused, 44 min left"
        }
    }
})
