package com.sloan.hestia.library

import com.sloan.hestia.Stop
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.yearsUntil

/** What there is to know about a title or an episode beyond what the wall of posters needs. */
data class About(
    val tagline: String? = null,
    /** Who may watch it, such as PG-13. */
    val certificate: String? = null,
    val released: LocalDate? = null,
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    val cast: List<CastMember> = emptyList(),
    /** Jellyfin ids of titles like it, closest first. */
    val similar: List<String> = emptyList(),
)

/** Someone in the cast, with their [age] when it came out where their birthday is known already. */
data class CastMember(val stop: Stop, val name: String, val role: String, val photoUrl: String? = null, val age: Int? = null)

data class Actor(
    val name: String,
    val photoUrl: String? = null,
    val born: LocalDate? = null,
    val died: LocalDate? = null,
    val birthplace: String? = null,
    val story: String = "",
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    /** Jellyfin ids of titles with them in it. */
    val titles: List<String> = emptyList(),
)

/** Tells how old they are, and were for something [released] then. Nobody publishes filming dates, so it counts on a year before. */
fun Actor.ages(today: LocalDate, released: LocalDate?): String? {
    val now = born?.takeIf { died == null }?.ageOn(today)?.let { "$it years old" }
    val then = released?.let { born?.ageOn(it.minus(1, DateTimeUnit.YEAR)) }?.let { "About $it when filming" }
    return listOfNotNull(now, then).joinToString(" | ").ifEmpty { null }
}

/** Returns the age on [day] of someone born on this one, or null when the birthday must be wrong, as a few in Jellyfin are. */
fun LocalDate.ageOn(day: LocalDate): Int? = yearsUntil(day).takeIf { it in 0..100 }
