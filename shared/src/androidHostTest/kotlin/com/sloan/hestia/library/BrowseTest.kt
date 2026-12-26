package com.sloan.hestia.library

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.minutes

private fun title(name: String, minutes: Int = 100, vararg genres: String) =
    Title(name, name, isSeries = false, length = minutes.minutes, genres = genres.toList())

class BrowseTest : DescribeSpec({
    fun List<Title>.names() = map(Title::name)

    describe("browse") {
        it("finds text anywhere in the name whatever its case") {
            listOf(title("The Amazing Spider-Man"), title("Wicker")).browse("spider").names() shouldBe listOf("The Amazing Spider-Man")
        }

        it("keeps only the genre asked for") {
            val shelf = listOf(title("Annabelle", 100, "Horror"), title("Gifted", 100, "Drama"))
            shelf.browse(genre = "Horror").names() shouldBe listOf("Annabelle")
        }

        it("leaves the newest arrivals first unless told otherwise") {
            listOf(title("Wicker"), title("Annabelle")).browse().names() shouldBe listOf("Wicker", "Annabelle")
        }

        it("sorts by name without the leading article") {
            val shelf = listOf(title("The Watchers"), title("wicker"), title("A Quiet Place"), title("Annabelle"))
            shelf.browse(order = Order.AToZ).names() shouldBe listOf("Annabelle", "A Quiet Place", "The Watchers", "wicker")
        }

        it("puts the shortest first") {
            listOf(title("Long", 180), title("Short", 80)).browse(order = Order.Shortest).names() shouldBe listOf("Short", "Long")
        }
    }

    describe("letter") {
        it("skips the leading article") {
            title("The Watchers").letter shouldBe 'W'
        }

        it("files everything that starts with no letter together") {
            title("28 Years Later").letter shouldBe '#'
        }
    }

    describe("topGenres") {
        it("returns the most common genres first") {
            val shelf = listOf(title("a", 1, "Drama"), title("b", 1, "Horror", "Drama"), title("c", 1, "Comedy", "Horror", "Drama"))
            shelf.topGenres(2) shouldBe listOf("Drama", "Horror")
        }
    }
})
