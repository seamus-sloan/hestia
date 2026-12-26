package com.sloan.hestia.library

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.minutes

private fun episode(season: Int, number: Int, watched: Boolean) =
    Episode("s${season}e$number", season, number, "Episode $number", watched = watched)

class LibraryTest : DescribeSpec({
    describe("next") {
        it("returns the first unwatched episode") {
            listOf(episode(1, 1, true), episode(1, 2, false), episode(1, 3, false)).next()?.id shouldBe "s1e2"
        }

        it("starts over when everything is watched") {
            listOf(episode(1, 1, true), episode(1, 2, true)).next()?.id shouldBe "s1e1"
        }

        it("skips specials") {
            listOf(episode(0, 1, false), episode(1, 1, false)).next()?.id shouldBe "s1e1"
        }
    }

    describe("left") {
        it("works out the time left from how much has been watched") {
            UpNext("m1", "m1", "Dear You", resumeAt = 30.minutes, progress = 0.25f).left shouldBe 90.minutes
        }

        it("says nothing about something not started") {
            UpNext("e1", "s1", "Bleach").left shouldBe null
        }
    }
})
