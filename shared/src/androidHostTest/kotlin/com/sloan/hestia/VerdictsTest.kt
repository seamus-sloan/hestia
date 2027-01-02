package com.sloan.hestia

import com.sloan.hestia.library.Title
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.Wanted
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class VerdictsTest : DescribeSpec({
    describe("toWanted") {
        it("names a movie the way TMDB knows it") {
            val movie = Title("jf-1", "Dune", isSeries = false, year = 2021, overview = "Sand.", tmdbId = "438631")

            movie.toWanted("http://jellyfin/poster") shouldBe
                Wanted(438631, false, "Dune", 2021, "Sand.", "http://jellyfin/poster", null, Availability.InLibrary, libraryId = "jf-1")
        }

        it("has nothing to score without a TMDB number") {
            Title("jf-1", "Home video", isSeries = false).toWanted("http://jellyfin/poster") shouldBe null
        }
    }

    describe("scoreText") {
        listOf(7.5 to "7.5", 8.0 to "8", 10.0 to "10").forEach { (score, text) ->
            it("writes $score as $text") {
                scoreText(score) shouldBe text
            }
        }
    }
})
