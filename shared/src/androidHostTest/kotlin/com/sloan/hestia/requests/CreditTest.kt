package com.sloan.hestia.requests

import com.sloan.hestia.library.About
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate

private fun credit(
    id: Int,
    released: LocalDate,
    popularity: Double = 1.0,
    isSeries: Boolean = false,
    availability: Availability = Availability.Missing,
) = Credit(Wanted(id, isSeries, "Film $id", released.year, "", null, null, availability), "Someone", released, popularity)

private fun List<Credit>.ids() = map { it.wanted.tmdbId }

private fun details(isSeries: Boolean, tmdbScore: Double?) = WantedDetails(
    Wanted(617, isSeries, "Wild Things", 1998, "", null, null, Availability.Missing),
    About(),
    tmdbScore = tmdbScore,
)

class CreditTest : DescribeSpec({
    val release = LocalDate(1997, 12, 12)

    describe("withTmdb") {
        it("adds TMDB's score and the movie's page there") {
            Ratings(imdb = 6.6).withTmdb(details(isSeries = false, tmdbScore = 6.5)) shouldBe
                Ratings(imdb = 6.6, tmdb = 6.5, tmdbUrl = "https://www.themoviedb.org/movie/617")
        }

        it("links a show to its own page") {
            Ratings().withTmdb(details(isSeries = true, tmdbScore = 8.4)).tmdbUrl shouldBe "https://www.themoviedb.org/tv/617"
        }

        it("stays as it is when TMDB has no score") {
            Ratings(imdb = 6.6).withTmdb(details(isSeries = false, tmdbScore = null)) shouldBe Ratings(imdb = 6.6)
        }
    }

    describe("around") {
        it("keeps what came out within a year either way in order") {
            val credits = listOf(
                credit(1, LocalDate(1998, 12, 12)),
                credit(2, LocalDate(1998, 12, 13)),
                credit(3, LocalDate(1996, 12, 12)),
                credit(4, LocalDate(1996, 12, 11)),
            )

            credits.around(release, except = null).ids() shouldBe listOf(3, 1)
        }

        it("leaves out the title itself") {
            listOf(credit(1, release), credit(2, release)).around(release, except = 1).ids() shouldBe listOf(2)
        }

        it("lists a title with two parts once") {
            listOf(credit(1, release), credit(1, release)).around(release, except = null).ids() shouldBe listOf(1)
        }

        it("keeps the best known when there are too many") {
            val credits = (1..13).map { credit(it, release, popularity = it.toDouble()) }

            credits.around(release, except = null).ids().toSet() shouldBe (2..13).toSet()
        }
    }

    describe("moviesToGet") {
        it("puts the best known first") {
            listOf(credit(1, release, popularity = 1.0), credit(2, release, popularity = 2.0)).moviesToGet().ids() shouldBe listOf(2, 1)
        }

        it("leaves out what the library has but not what is on its way") {
            val credits = listOf(credit(1, release, availability = Availability.InLibrary), credit(2, release, availability = Availability.Requested))

            credits.moviesToGet().ids() shouldBe listOf(2)
        }

        it("leaves out shows") {
            listOf(credit(1, release, isSeries = true)).moviesToGet() shouldBe emptyList()
        }
    }
})
