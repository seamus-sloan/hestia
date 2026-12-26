package com.sloan.hestia.library

/** How a shelf is laid out. */
enum class Order { Newest, AToZ, Shortest }

private val LEADING_ARTICLE = Regex("^(the|a|an) ", RegexOption.IGNORE_CASE)

private val Title.sortName get() = name.replace(LEADING_ARTICLE, "").lowercase()

/** The letter this is filed under, or `#` when its name starts with something else. */
val Title.letter: Char get() = sortName.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'

/** Narrows a shelf, which arrives newest first, to what matches [text] and [genre] and puts it in [order]. */
fun List<Title>.browse(text: String = "", genre: String? = null, order: Order = Order.Newest): List<Title> {
    val found = filter { it.name.contains(text.trim(), ignoreCase = true) && (genre == null || genre in it.genres) }
    return when (order) {
        Order.Newest -> found
        Order.AToZ -> found.sortedBy(Title::sortName)
        Order.Shortest -> found.sortedBy(Title::length)
    }
}

/** Returns the [limit] genres most titles share, most common first. */
fun List<Title>.topGenres(limit: Int): List<String> =
    flatMap(Title::genres).groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(limit).map { it.key }
