package com.sloan.hestia.requests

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

class CreditTest : DescribeSpec({
    val release = LocalDate(1997, 12, 12)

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
