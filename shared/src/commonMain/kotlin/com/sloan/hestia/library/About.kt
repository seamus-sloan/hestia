package com.sloan.hestia.library

import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearsUntil

/** What Jellyfin knows about a title or an episode beyond what the wall of posters needs. */
data class About(
    val tagline: String? = null,
    /** Who may watch it, such as PG-13. */
    val certificate: String? = null,
    val released: LocalDate? = null,
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    val cast: List<CastMember> = emptyList(),
    /** Ids of titles like it, closest first. */
    val similar: List<String> = emptyList(),
)

/** Someone in the cast, with their [age] when it came out where their birthday is known. */
data class CastMember(val id: String, val name: String, val role: String, val age: Int?)

data class Actor(
    val id: String,
    val name: String,
    val born: LocalDate? = null,
    val died: LocalDate? = null,
    val birthplace: String? = null,
    val story: String = "",
    val imdbId: String? = null,
    val tmdbId: Int? = null,
    /** Ids of everything in the library with them in it. */
    val titles: List<String> = emptyList(),
)

/** Returns the age on [day] of someone born on this one, or null when the birthday must be wrong, as a few in Jellyfin are. */
fun LocalDate.ageOn(day: LocalDate): Int? = yearsUntil(day).takeIf { it in 0..100 }
