package com.sloan.hestia.library

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate

class AboutTest : DescribeSpec({
    val release = LocalDate(1997, 12, 12)

    describe("ageOn") {
        it("counts the birthday itself") {
            LocalDate(1973, 12, 12).ageOn(release) shouldBe 24
        }

        it("counts only whole years") {
            LocalDate(1973, 12, 13).ageOn(release) shouldBe 23
        }

        it("doesn't believe a birthday centuries ago") {
            LocalDate(998, 5, 15).ageOn(release) shouldBe null
        }

        it("doesn't believe a birthday after the release") {
            LocalDate(1998, 12, 13).ageOn(release) shouldBe null
        }
    }

    describe("ages") {
        val neve = Actor("Neve Campbell", born = LocalDate(1973, 10, 3))
        val today = LocalDate(2026, 12, 28)

        it("puts filming a year before the release") {
            neve.ages(today, release) shouldBe "53 years old | About 23 when filming"
        }

        it("tells only the age today when the release isn't known") {
            neve.ages(today, released = null) shouldBe "53 years old"
        }

        it("gives nobody who has died an age today") {
            neve.copy(died = LocalDate(2020, 1, 1)).ages(today, release) shouldBe "About 23 when filming"
        }

        it("tells nothing without a birthday") {
            neve.copy(born = null).ages(today, release) shouldBe null
        }
    }
})
