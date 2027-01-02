package com.sloan.hestia.requests

import com.sloan.hestia.Stop
import com.sloan.hestia.Verdict
import com.sloan.hestia.json
import com.sloan.hestia.send
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.appendPathSegments
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

const val TMDB = "https://api.themoviedb.org"

private fun kind(isSeries: Boolean) = if (isSeries) "tv" else "movie"

/**
 * Keeps the household's scores in one TMDB account. [token] is the app's own and [session] lets it write to that
 * account. Every call may throw [kotlinx.io.IOException].
 */
class TmdbClient(private val http: HttpClient, private val server: String, private val token: String, private val session: String) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Returns every score the account has given. */
    suspend fun verdicts(): List<Verdict> = rated(isSeries = false) + rated(isSeries = true)

    /** Gives [title] a [score] out of ten in half points, in place of the one it had. TMDB shows it a few seconds later. */
    suspend fun keep(title: Stop.Request, score: Double) {
        send {
            method = HttpMethod.Post
            url { appendPathSegments("3", kind(title.isSeries), title.tmdbId.toString(), "rating") }
            json(buildJsonObject { put("value", score) })
        }
    }

    private suspend fun rated(isSeries: Boolean): List<Verdict> {
        val found = mutableListOf<Verdict>()
        var page = 0
        do {
            page++
            // TMDB reads the account from the session, whatever number stands in the path.
            val answer = send {
                url { appendPathSegments("3", "account", "0", "rated", if (isSeries) "tv" else "movies") }
                url.parameters.append("page", page.toString())
            }.bodyAsText()
            val rated = json.decodeFromString<RatedDto>(answer)
            found += rated.results.map { it.toVerdict(isSeries) }
        } while (page < rated.totalPages)
        return found
    }

    private suspend fun send(configure: HttpRequestBuilder.() -> Unit) = http.send(server) {
        bearerAuth(token)
        url.parameters.append("session_id", session)
        configure()
    }
}

@Serializable
private class RatedDto(val results: List<RatedTitleDto>, @SerialName("total_pages") val totalPages: Int)

@Serializable
private class RatedTitleDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val overview: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val rating: Double,
) {
    fun toVerdict(isSeries: Boolean) = Verdict(
        Wanted(
            tmdbId = id,
            isSeries = isSeries,
            name = title ?: name.orEmpty(),
            year = date(releaseDate ?: firstAirDate)?.year,
            overview = overview,
            posterUrl = posterPath?.let { POSTERS + it },
            backdropUrl = backdropPath?.let { BACKDROPS + it },
            availability = Availability.Missing,
        ),
        rating,
    )
}
