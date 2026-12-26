package com.sloan.hestia.ui

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalTime

class BarsTest : DescribeSpec({
    describe("clockText") {
        listOf(
            LocalTime(0, 5) to "12:05 AM",
            LocalTime(9, 30) to "9:30 AM",
            LocalTime(12, 0) to "12:00 PM",
            LocalTime(23, 59) to "11:59 PM",
        ).forEach { (time, text) ->
            it("reads $time as $text") { clockText(time) shouldBe text }
        }
    }
})
