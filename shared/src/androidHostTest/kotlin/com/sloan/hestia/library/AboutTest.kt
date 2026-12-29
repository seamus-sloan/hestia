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
})
