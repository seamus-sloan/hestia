package com.sloan.hestia.requests

import com.sloan.hestia.StatusException
import com.sloan.hestia.json
import com.sloan.hestia.send
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.appendPathSegments
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val POSTERS = "https://image.tmdb.org/t/p/w342"
private const val BACKDROPS = "https://image.tmdb.org/t/p/w1280"

enum class Availability { Missing, Requested, InLibrary, Blocked }

/** A movie or show that can be requested. */
data class Wanted(
    val tmdbId: Int,
    val isSeries: Boolean,
    val name: String,
    val year: Int?,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val availability: Availability,
)

private val TURNED_AWAY = setOf(401, 403)

/**
 * Talks to Seerr as the user whose session [cookie] it holds. Without one, or once Seerr stops taking it, it gets
 * another from [signIn]. Every call may throw [kotlinx.io.IOException].
 */
class SeerrClient(
    private val http: HttpClient,
    private val server: String,
    private var cookie: String?,
    private val signIn: suspend () -> String,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun trending(): List<Wanted> = results { url { appendPathSegments("api", "v1", "discover", "trending") } }

    suspend fun search(text: String): List<Wanted> = results {
        url {
            appendPathSegments("api", "v1", "search")
            encodedParameters.append("query", text.encodeURLParameter())
        }
    }

    /** Requests [wanted], with every season when it is a show. */
    suspend fun request(wanted: Wanted) {
        send {
            method = HttpMethod.Post
            url { appendPathSegments("api", "v1", "request") }
            json(
                buildJsonObject {
                    put("mediaType", if (wanted.isSeries) "tv" else "movie")
                    put("mediaId", wanted.tmdbId)
                    if (wanted.isSeries) put("seasons", "all")
                },
            )
        }
    }

    private suspend fun results(configure: HttpRequestBuilder.() -> Unit): List<Wanted> {
        val answer = send(configure).bodyAsText()
        return json.decodeFromString<ResultsDto>(answer).results
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
            .map(ResultDto::toWanted)
    }

    private suspend fun send(configure: HttpRequestBuilder.() -> Unit): HttpResponse {
        val session = cookie ?: return sendSignedInAnew(configure)
        return try {
            sendWith(session, configure)
        } catch (e: StatusException) {
            if (e.status !in TURNED_AWAY) throw e
            sendSignedInAnew(configure)
        }
    }

    private suspend fun sendSignedInAnew(configure: HttpRequestBuilder.() -> Unit) =
        sendWith(signIn().also { cookie = it }, configure)

    private suspend fun sendWith(session: String, configure: HttpRequestBuilder.() -> Unit) = http.send(server) {
        configure()
        header(HttpHeaders.Cookie, session)
    }
}

@Serializable
private class ResultsDto(val results: List<ResultDto>)

@Serializable
private class ResultDto(
    val id: Int,
    val mediaType: String,
    val title: String? = null,
    val name: String? = null,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val mediaInfo: MediaInfoDto? = null,
) {
    fun toWanted() = Wanted(
        tmdbId = id,
        isSeries = mediaType == "tv",
        name = title ?: name ?: "Untitled",
        year = (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull(),
        overview = overview.orEmpty(),
        posterUrl = posterPath?.let { POSTERS + it },
        backdropUrl = backdropPath?.let { BACKDROPS + it },
        availability = when (mediaInfo?.status) {
            2, 3 -> Availability.Requested
            4, 5 -> Availability.InLibrary
            6 -> Availability.Blocked
            else -> Availability.Missing
        },
    )
}

@Serializable
private class MediaInfoDto(val status: Int? = null)
