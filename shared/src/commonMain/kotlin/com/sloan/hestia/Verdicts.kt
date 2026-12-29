package com.sloan.hestia

import com.sloan.hestia.gear.HomeAssistantClient
import com.sloan.hestia.library.Title
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

private const val KEY = "hestia_ratings"

/** What each person gave a movie out of ten, by their name. */
typealias Verdict = Map<String, Double>

/** The average, with as many decimals as it needs up to two. */
val Verdict.score: String get() = scoreText(values.average())

internal fun scoreText(score: Double) = ((score * 100).roundToInt() / 100.0).toString().removeSuffix(".0")

/** Names a movie for its verdict. TMDB's id outlives the file, which Jellyfin's id doesn't. */
val Title.verdictKey get() = tmdbId?.let { "tmdb-$it" } ?: id

/** The household's verdicts by [verdictKey]. Home Assistant keeps them, because every device talks to it. */
class Verdicts(private val home: HomeAssistantClient) {
    suspend fun all(): Map<String, Verdict> = home.load(KEY)?.let { Json.decodeFromJsonElement(it) } ?: emptyMap()

    /** Adds or replaces one [verdict] and returns them all. */
    suspend fun keep(key: String, verdict: Verdict): Map<String, Verdict> =
        (all() + (key to verdict)).also { home.save(KEY, Json.encodeToJsonElement(it)) }
}
