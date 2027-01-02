package com.sloan.hestia

import com.sloan.hestia.library.Title
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.Wanted

/** The household's [score] of a title out of ten. */
data class Verdict(val wanted: Wanted, val score: Double)

/** Writes a score out of ten the short way, such as 7.5 or 8. */
internal fun scoreText(score: Double) = score.toString().removeSuffix(".0")

/** What TMDB calls this title, or null when Jellyfin has no TMDB number for it. */
val Title.tmdb: Stop.Request? get() = tmdbId?.toIntOrNull()?.let { Stop.Request(it, isSeries) }

/** Names a title from the library as TMDB knows it, with its Jellyfin poster, or returns null when TMDB doesn't. */
fun Title.toWanted(posterUrl: String): Wanted? =
    tmdb?.let { Wanted(it.tmdbId, isSeries, name, year, overview, posterUrl, backdropUrl = null, Availability.InLibrary, libraryId = id) }
