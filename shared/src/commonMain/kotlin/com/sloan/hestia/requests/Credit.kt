package com.sloan.hestia.requests

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private const val MOST = 12

/** What the critics and the audience made of a title. IMDb's and TMDB's scores are out of 10, the others are percentages. */
data class Ratings(
    val imdb: Double? = null,
    val critics: Int? = null,
    val audience: Int? = null,
    val tomatoesUrl: String? = null,
    val tmdb: Double? = null,
    val tmdbUrl: String? = null,
)

/** Adds the score TMDB's own visitors gave, which comes with a title's [details]. */
fun Ratings.withTmdb(details: WantedDetails?): Ratings {
    val score = details?.tmdbScore ?: return this
    val kind = if (details.wanted.isSeries) "tv" else "movie"
    return copy(tmdb = score, tmdbUrl = "https://www.themoviedb.org/$kind/${details.wanted.tmdbId}")
}

/** An actor's part in something, whether or not the library has it. */
data class Credit(val wanted: Wanted, val role: String, val released: LocalDate, val popularity: Double)

/** Returns the movies among these that the library doesn't have, the best known first. */
fun List<Credit>.moviesToGet(): List<Credit> = filter { !it.wanted.isSeries && it.wanted.availability != Availability.InLibrary }
    .distinctBy { it.wanted.tmdbId }
    .sortedByDescending(Credit::popularity)

/** Returns the best known of these that came out within a year of [date], in order, without the movie [except] itself. */
fun List<Credit>.around(date: LocalDate, except: Int?): List<Credit> {
    val year = date.minus(1, DateTimeUnit.YEAR)..date.plus(1, DateTimeUnit.YEAR)
    return filter { it.released in year && it.wanted.tmdbId != except }
        .distinctBy { it.wanted.isSeries to it.wanted.tmdbId }
        .sortedByDescending(Credit::popularity)
        .take(MOST)
        .sortedBy(Credit::released)
}
