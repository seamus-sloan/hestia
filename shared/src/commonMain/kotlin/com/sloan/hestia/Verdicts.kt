package com.sloan.hestia

import com.sloan.hestia.gear.HomeAssistantClient
import com.sloan.hestia.library.Title
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement

private const val KEY = "hestia_ratings"

/** Writes a score out of ten the short way, such as 7.5 or 8. */
internal fun scoreText(score: Double) = score.toString().removeSuffix(".0")

/** Names a movie for its score. TMDB's id outlives the file, which Jellyfin's id doesn't. */
val Title.verdictKey get() = tmdbId?.let { "tmdb-$it" } ?: id

/** The household's scores out of ten by [verdictKey]. Home Assistant keeps them, because every device talks to it. */
class Verdicts(private val home: HomeAssistantClient) {
    /** Returns every score. Whatever was kept that isn't a number is left out. */
    suspend fun all(): Map<String, Double> = (home.load(KEY) as? JsonObject).orEmpty()
        .mapNotNull { (key, kept) -> (kept as? JsonPrimitive)?.doubleOrNull?.let { key to it } }.toMap()

    /** Adds or replaces one [score] and returns them all. */
    suspend fun keep(key: String, score: Double): Map<String, Double> =
        (all() + (key to score)).also { home.save(KEY, Json.encodeToJsonElement(it)) }
}
