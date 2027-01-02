package com.sloan.hestia.requests

import com.sloan.hestia.StatusException
import com.sloan.hestia.Stop
import com.sloan.hestia.json
import com.sloan.hestia.library.About
import com.sloan.hestia.library.Actor
import com.sloan.hestia.library.CastMember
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
import kotlin.time.Duration
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal const val POSTERS = "https://image.tmdb.org/t/p/w342"
internal const val BACKDROPS = "https://image.tmdb.org/t/p/w1280"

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

/** The page of this title. */
val Wanted.stop get() = Stop.Request(tmdbId, isSeries)

/** What Seerr knows about a title beyond its poster. */
data class WantedDetails(
    val wanted: Wanted,
    val about: About,
    /** Who directed the movie or created the show. */
    val makers: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val length: Duration = Duration.ZERO,
    /** Address of a trailer on YouTube. */
    val trailer: String? = null,
    /** What TMDB's visitors gave it out of ten, once anyone has voted. */
    val tmdbScore: Double? = null,
)

/** TMDB's genres for talk shows and news, where actors only visit. */
private val VISITS = setOf(10767, 10763)

private const val MOST_CAST = 15

/** TMDB leaves a date it doesn't know empty. */
internal fun date(text: String?) = text?.ifEmpty { null }?.let { LocalDate.parse(it) }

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
        if (isSeries) read<TomatoesDto>(kind(isSeries), tmdbId, "ratings").toRatings(imdb = null)
        else read<RatingsDto>(kind(isSeries), tmdbId, "ratingscombined").run { (tomatoes ?: TomatoesDto()).toRatings(imdb?.score) }

    /** Returns everything there is to know about a title, whether or not the library has it. */
    suspend fun details(tmdbId: Int, isSeries: Boolean): WantedDetails = read<DetailsDto>(kind(isSeries), tmdbId).toDetails(isSeries)

    /** Returns what to watch by anyone who liked this title. */
    suspend fun alike(tmdbId: Int, isSeries: Boolean): List<Wanted> =
        read<ResultsDto>(kind(isSeries), tmdbId, "recommendations").results.map(ResultDto::toWanted)

    suspend fun actor(tmdbId: Int): Actor = read<ActorDto>("person", tmdbId).toActor()

    /** Returns every part an actor has had, except as themselves. */
    suspend fun credits(actorTmdbId: Int): List<Credit> = read<PartsDto>("person", actorTmdbId, "combined_credits").cast.mapNotNull(ResultDto::toCredit)

    private fun kind(isSeries: Boolean) = if (isSeries) "tv" else "movie"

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
    private val released get() = date(releaseDate ?: firstAirDate)

    fun toCredit(): Credit? {
        val day = released ?: return null
        if (character.orEmpty().startsWith("Self") || genreIds.any(VISITS::contains)) return null
        return Credit(toWanted(), character.orEmpty(), day, popularity)
    }

    fun toWanted() = Wanted(
        tmdbId = id,
        isSeries = mediaType == "tv",
        name = title ?: name ?: "Untitled",
        year = released?.year,
        overview = overview.orEmpty(),
        posterUrl = posterPath?.let { POSTERS + it },
        backdropUrl = backdropPath?.let { BACKDROPS + it },
        availability = mediaInfo?.availability ?: Availability.Missing,
        libraryId = mediaInfo?.jellyfinMediaId,
    )
}

@Serializable
private class MediaInfoDto(val status: Int? = null, val jellyfinMediaId: String? = null) {
    val availability get() = when (status) {
        2, 3 -> Availability.Requested
        4, 5 -> Availability.InLibrary
        6 -> Availability.Blocked
        else -> Availability.Missing
    }
}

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
private class DetailsDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val mediaInfo: MediaInfoDto? = null,
    val tagline: String? = null,
    val runtime: Int? = null,
    val genres: List<NamedDto> = emptyList(),
    val externalIds: ExternalIdsDto = ExternalIdsDto(),
    val relatedVideos: List<VideoDto> = emptyList(),
    val releases: ByCountryDto = ByCountryDto(),
    val contentRatings: ByCountryDto = ByCountryDto(),
    val createdBy: List<NamedDto> = emptyList(),
    val credits: CreditsDto = CreditsDto(),
    val voteAverage: Double = 0.0,
) {
    fun toDetails(isSeries: Boolean): WantedDetails {
        val released = date(releaseDate ?: firstAirDate)
        return WantedDetails(
            wanted = Wanted(
                tmdbId = id,
                isSeries = isSeries,
                name = title ?: name ?: "Untitled",
                year = released?.year,
                overview = overview.orEmpty(),
                posterUrl = posterPath?.let { POSTERS + it },
                backdropUrl = backdropPath?.let { BACKDROPS + it },
                availability = mediaInfo?.availability ?: Availability.Missing,
                libraryId = mediaInfo?.jellyfinMediaId,
            ),
            about = About(
                tagline = tagline?.ifEmpty { null },
                certificate = (releases.results + contentRatings.results).filter { it.country == "US" }.firstNotNullOfOrNull(CountryDto::certificate),
                released = released,
                imdbId = externalIds.imdbId,
                tmdbId = id,
                cast = credits.cast.distinctBy(CastDto::id).take(MOST_CAST).map(CastDto::toCastMember),
            ),
            makers = if (isSeries) createdBy.map(NamedDto::name) else credits.crew.filter { it.job == "Director" }.map(CrewDto::name),
            genres = genres.map(NamedDto::name),
            length = (runtime ?: 0).minutes,
            trailer = relatedVideos.firstOrNull { it.type == "Trailer" }?.url,
            tmdbScore = ((voteAverage * 10).roundToInt() / 10.0).takeIf { it > 0 },
        )
    }
}

@Serializable
private class NamedDto(val name: String)

@Serializable
private class ExternalIdsDto(val imdbId: String? = null)

@Serializable
private class VideoDto(val type: String? = null, val url: String? = null)

@Serializable
private class ByCountryDto(val results: List<CountryDto> = emptyList())

/** A country's certificates: one [rating] for a show, and one for each kind of release of a movie. */
@Serializable
private class CountryDto(
    @SerialName("iso_3166_1") val country: String,
    val rating: String? = null,
    @SerialName("release_dates") val releases: List<ReleaseDto> = emptyList(),
) {
    val certificate get() = (listOf(rating) + releases.map(ReleaseDto::certification)).firstOrNull { !it.isNullOrEmpty() }
}

@Serializable
private class ReleaseDto(val certification: String? = null)

@Serializable
private class CreditsDto(val cast: List<CastDto> = emptyList(), val crew: List<CrewDto> = emptyList())

@Serializable
private class CastDto(val id: Int, val name: String, val character: String? = null, val profilePath: String? = null) {
    fun toCastMember() = CastMember(Stop.Person(id), name, character.orEmpty(), profilePath?.let { POSTERS + it })
}

@Serializable
private class CrewDto(val name: String, val job: String? = null)

@Serializable
private class ActorDto(
    val id: Int,
    val name: String,
    val birthday: String? = null,
    val deathday: String? = null,
    val placeOfBirth: String? = null,
    val biography: String? = null,
    val profilePath: String? = null,
    val imdbId: String? = null,
) {
    fun toActor() = Actor(
        name = name,
        photoUrl = profilePath?.let { POSTERS + it },
        born = date(birthday),
        died = date(deathday),
        birthplace = placeOfBirth,
        story = biography.orEmpty(),
        imdbId = imdbId,
        tmdbId = id,
    )
}
