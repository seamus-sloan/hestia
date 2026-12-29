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
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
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
    /** Its id in Jellyfin, once it is there. */
    val libraryId: String? = null,
)

/** TMDB's genres for talk shows and news, where actors only visit. */
private val VISITS = setOf(10767, 10763)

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

    suspend fun ratings(tmdbId: Int, isSeries: Boolean): Ratings =
        if (isSeries) read<TomatoesDto>("tv", tmdbId, "ratings").toRatings(imdb = null)
        else read<RatingsDto>("movie", tmdbId, "ratingscombined").run { (tomatoes ?: TomatoesDto()).toRatings(imdb?.score) }

    /** Returns who directed a movie or created a show. */
    suspend fun makers(tmdbId: Int, isSeries: Boolean): List<String> =
        if (isSeries) read<DetailsDto>("tv", tmdbId).creators.map(CrewDto::name)
        else read<DetailsDto>("movie", tmdbId).credits.crew.filter { it.job == "Director" }.map(CrewDto::name)

    /** Returns every part an actor has had, except as themselves. */
    suspend fun credits(actorTmdbId: Int): List<Credit> = read<PartsDto>("person", actorTmdbId, "combined_credits").cast.mapNotNull(ResultDto::toCredit)

    private suspend inline fun <reified T> read(kind: String, id: Int, vararg rest: String): T =
        json.decodeFromString(send { url { appendPathSegments("api", "v1", kind, id.toString(), *rest) } }.bodyAsText())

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
    val character: String? = null,
    val genreIds: List<Int> = emptyList(),
    val popularity: Double = 0.0,
) {
    private val released get() = (releaseDate ?: firstAirDate)?.ifEmpty { null }

    fun toCredit(): Credit? {
        val day = released ?: return null
        if (character.orEmpty().startsWith("Self") || genreIds.any(VISITS::contains)) return null
        return Credit(toWanted(), character.orEmpty(), LocalDate.parse(day), popularity)
    }

    fun toWanted() = Wanted(
        tmdbId = id,
        isSeries = mediaType == "tv",
        name = title ?: name ?: "Untitled",
        year = released?.take(4)?.toIntOrNull(),
        overview = overview.orEmpty(),
        posterUrl = posterPath?.let { POSTERS + it },
        backdropUrl = backdropPath?.let { BACKDROPS + it },
        availability = when (mediaInfo?.status) {
            2, 3 -> Availability.Requested
            4, 5 -> Availability.InLibrary
            6 -> Availability.Blocked
            else -> Availability.Missing
        },
        libraryId = mediaInfo?.jellyfinMediaId,
    )
}

@Serializable
private class MediaInfoDto(val status: Int? = null, val jellyfinMediaId: String? = null)

@Serializable
private class PartsDto(val cast: List<ResultDto> = emptyList())

@Serializable
private class RatingsDto(@SerialName("rt") val tomatoes: TomatoesDto? = null, val imdb: ImdbDto? = null)

@Serializable
private class ImdbDto(@SerialName("criticsScore") val score: Double? = null)

@Serializable
private class TomatoesDto(val url: String? = null, val criticsScore: Int? = null, val audienceScore: Int? = null) {
    fun toRatings(imdb: Double?) = Ratings(imdb, criticsScore, audienceScore, url)
}

@Serializable
private class DetailsDto(@SerialName("createdBy") val creators: List<CrewDto> = emptyList(), val credits: CreditsDto = CreditsDto())

@Serializable
private class CreditsDto(val crew: List<CrewDto> = emptyList())

@Serializable
private class CrewDto(val name: String, val job: String? = null)
