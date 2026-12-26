package com.sloan.hestia.youtube

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class VideoTest : DescribeSpec({
    describe("age") {
        val now = Instant.parse("2026-12-25T21:00:00Z")
        listOf(
            59.minutes to "Just now",
            1.hours to "1 hour ago",
            23.hours to "23 hours ago",
            1.days to "1 day ago",
            7.days to "1 week ago",
            30.days to "1 month ago",
            800.days to "2 years ago",
        ).forEach { (passed, label) ->
            it("says $label after $passed") { age(now - passed, now) shouldBe label }
        }
    }
})
