package com.sloan.hestia.ui

import com.sloan.hestia.gear.Room
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class RoomPagesTest : DescribeSpec({
    describe("pages") {
        listOf(
            Room.Theater to Page.entries,
            Room.Bedroom to Page.entries - Page.Lights,
            Room.LivingRoom to Page.entries - Page.Lights,
            Room.Office to listOf(Page.Lights),
        ).forEach { (room, pages) ->
            it("are $pages in the $room") { room.pages shouldBe pages }
        }
    }
})
