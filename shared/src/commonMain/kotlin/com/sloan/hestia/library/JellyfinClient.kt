package com.sloan.hestia.library

import com.sloan.hestia.Env
import com.sloan.hestia.Stop
import com.sloan.hestia.buildUrl
import com.sloan.hestia.json
import com.sloan.hestia.send
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private const val TICKS_PER_MICROSECOND = 10L
private const val CAPTIONS_OFF = -1
private const val UP_NEXT_LIMIT = 10

/** How many to ask for, so that enough are left after some are left out. */
private const val UP_NEXT_CANDIDATES = "30"

/** Anything watched for less than this was a wrong pick or a quick look. */
private val BARELY_STARTED = 2.minutes

/** How many watched episodes to look through for when each series was last watched. */
private const val WATCHED_LIMIT = "100"

private const val SIMILAR_LIMIT = "12"
/** The names chapters give the credits, but not a scene after them. */
private val CREDITS = Regex("""(.*\W)?credits( continued)?|ed|ending|outro""", RegexOption.IGNORE_CASE)

private val ON_SCREEN = setOf("Actor", "GuestStar")

/** Jellyfin writes a day as a moment on it, such as 1997-12-12T05:00:00.0000000Z. */
private fun date(moment: String?) = moment?.let { LocalDate.parse(it.substringBefore('T')) }

private fun episodeLabel(season: Int?, number: Int?, name: String) = "S$season E$number, $name"

private fun ticks(count: Long?) = ((count ?: 0) / TICKS_PER_MICROSECOND).microseconds

private val Duration.ticks get() = inWholeMicroseconds * TICKS_PER_MICROSECOND

/**
 * Talks to a Jellyfin 12 server as the user who owns [token], and plays on the device called [screen].
 * A screen that isn't [controllable] only tells what it plays.
 */
class JellyfinClient(
    private val http: HttpClient,
    private val server: String,
    private val token: String,
    private val screen: String = Env.JELLYFIN_PROJECTOR,
    private val controllable: Boolean = true,
) : ProjectorPlayer {
    private val json = Json { ignoreUnknownKeys = true }

    /** Returns everything on [shelf], newest arrivals first. */
    suspend fun titles(shelf: Shelf): List<Title> {
        val library = items { appendPathSegments("UserViews") }.find { it.name == shelf.name }
            ?: throw IOException("Jellyfin has no library called ${shelf.name}")
        return items {
            appendPathSegments("Items")
            parameters.append("parentId", library.id)
            parameters.append("includeItemTypes", "Movie,Series")
            parameters.append("recursive", "true")
            parameters.append("sortBy", "DateCreated")
            parameters.append("sortOrder", "Descending")
            parameters.append("fields", "Overview,RemoteTrailers,Genres,ProviderIds")
        }.map(ItemDto::toTitle)
    }

    /** Returns every episode of a series in viewing order. */
    suspend fun episodes(seriesId: String): List<Episode> = items {
        appendPathSegments("Shows", seriesId, "Episodes")
        parameters.append("fields", "Overview")
    }.map(ItemDto::toEpisode)

    /** Returns what else there is to know about a title or an episode. */
    suspend fun about(id: String): About {
        val item = item(id)
        val released = date(item.premiere)
        val cast = item.people.filter { it.type in ON_SCREEN }.distinctBy(PersonDto::id)
        val birthdays = if (cast.isEmpty()) emptyMap() else items {
            appendPathSegments("Items")
            parameters.append("ids", cast.joinToString(",", transform = PersonDto::id))
        }.associate { it.id to date(it.premiere) }
        val similar = items {
            appendPathSegments("Items", id, "Similar")
            parameters.append("limit", SIMILAR_LIMIT)
        }
        return About(
            tagline = item.taglines.firstOrNull(),
            certificate = item.certificate,
            released = released,
            imdbId = item.providerIds["Imdb"],
            tmdbId = item.providerIds["Tmdb"]?.toIntOrNull(),
            cast = cast.map { CastMember(Stop.Actor(it.id), it.name, it.role.orEmpty(), posterUrl(it.id), age = released?.let { day -> birthdays[it.id]?.ageOn(day) }) },
            similar = similar.map(ItemDto::id),
        )
    }

    /** Returns someone from the cast. Asking also makes Jellyfin look up a person it knows little about, for the next time. */
    suspend fun actor(id: String): Actor {
        val item = item(id)
        val titles = items {
            appendPathSegments("Items")
            parameters.append("personIds", id)
            parameters.append("includeItemTypes", "Movie,Series")
            parameters.append("recursive", "true")
            parameters.append("sortBy", "PremiereDate")
            parameters.append("sortOrder", "Descending")
        }
        return Actor(
            name = item.name,
            photoUrl = posterUrl(id),
            born = date(item.premiere),
            died = date(item.end),
            birthplace = item.locations.firstOrNull(),
            story = item.overview.orEmpty(),
            imdbId = item.providerIds["Imdb"],
            tmdbId = item.providerIds["Tmdb"]?.toIntOrNull(),
            titles = titles.map(ItemDto::id),
        )
    }

    /** Returns where the credits of a movie or an episode start, as the server found them or by the names of its chapters. */
    suspend fun creditsAt(itemId: String): Duration? {
        val found = json.decodeFromString<SegmentsDto>(
            get {
                appendPathSegments("MediaSegments", itemId)
                parameters.append("includeSegmentTypes", "Outro")
            },
        ).items.maxOfOrNull(SegmentDto::startTicks)
        val item = if (found == null) item(itemId) else null
        val named = item?.chapters?.lastOrNull { CREDITS.matches(it.name.orEmpty()) && it.startTicks > (item.runTimeTicks ?: 0) / 2 }
        return (found ?: named?.startTicks)?.let(::ticks)
    }

    /** Marks a movie, an episode, or every episode of a series as [watched]. Either way it loses its place. */
    suspend fun setWatched(itemId: String, watched: Boolean) =
        post(method = if (watched) HttpMethod.Post else HttpMethod.Delete) { appendPathSegments("UserPlayedItems", itemId) }

    /** Returns the episode that follows the one playing, or null when there is none. */
    suspend fun episodeAfter(playing: NowPlaying): Episode? {
        if (!playing.isEpisode) return null
        return items {
            appendPathSegments("Shows", playing.artId, "Episodes")
            parameters.append("startItemId", playing.itemId)
            parameters.append("limit", "2")
        }.getOrNull(1)?.toEpisode()
    }

    /** Returns what this user is in the middle of and the next episode of each series they follow, last watched first. */
    suspend fun upNext(): List<UpNext> {
        val halfWatched = items {
            appendPathSegments("UserItems", "Resume")
            parameters.append("mediaTypes", "Video")
            parameters.append("limit", UP_NEXT_CANDIDATES)
        }.filter { ticks(it.userData.positionTicks) >= BARELY_STARTED }
        val nextEpisodes = items {
            appendPathSegments("Shows", "NextUp")
            parameters.append("limit", UP_NEXT_CANDIDATES)
        }
        val watched = items {
            appendPathSegments("Items")
            parameters.append("includeItemTypes", "Episode")
            parameters.append("recursive", "true")
            parameters.append("filters", "IsPlayed")
            parameters.append("sortBy", "DatePlayed")
            parameters.append("sortOrder", "Descending")
            parameters.append("limit", WATCHED_LIMIT)
        }.distinctBy(ItemDto::seriesId).associate { it.seriesId to it.userData.lastPlayed }
        val removed = removedUpNext()
        return (halfWatched.map { it.toUpNext(it.userData.lastPlayed) } + nextEpisodes.map { it.toUpNext(watched[it.seriesId]) })
            .sortedByDescending(UpNext::lastWatched)
            .distinctBy(UpNext::artId)
            .filterNot { item -> removed[item.artId]?.let { item.lastWatched <= it } == true }
            .take(UP_NEXT_LIMIT)
    }

    /** Leaves [item] out of [upNext] on every device until it is watched again. Its place and history stay as they are. */
    suspend fun removeUpNext(item: UpNext) {
        val removed = removedUpNext() + (item.artId to item.lastWatched)
        post(buildJsonObject { putJsonObject("CustomPrefs") { removed.forEach { (id, lastWatched) -> put(id, lastWatched) } } }) { removals() }
    }

    /** Returns when each removed item had last been watched, by the id of its artwork. */
    private suspend fun removedUpNext(): Map<String, String> =
        json.decodeFromString<PreferencesDto>(get { removals() }).custom.mapNotNull { (id, value) -> value?.let { id to it } }.toMap()

    private fun URLBuilder.removals() {
        appendPathSegments("DisplayPreferences", "continue-watching")
        parameters.append("client", "hestia")
    }

    /** Approves another device's Quick Connect [code], which signs it in as this user. */
    suspend fun approve(code: String) = post {
        appendPathSegments("QuickConnect", "Authorize")
        parameters.append("code", code)
    }

    override suspend fun projector(): Player? =
        json.decodeFromString<List<SessionDto>>(get { appendPathSegments("Sessions") })
            .firstOrNull { it.deviceName == screen && (it.supportsRemoteControl || !controllable) }
            ?.toPlayer()

    override suspend fun play(player: Player, itemId: String, from: Duration) = post {
        appendPathSegments("Sessions", player.sessionId, "Playing")
        parameters.append("playCommand", "PlayNow")
        parameters.append("itemIds", itemId)
        if (from.isPositive()) {
            parameters.append("startPositionTicks", from.ticks.toString())
        }
    }

    suspend fun togglePause(player: Player) =
        post { appendPathSegments("Sessions", player.sessionId, "Playing", "PlayPause") }

    override suspend fun pause(player: Player) = post { appendPathSegments("Sessions", player.sessionId, "Playing", "Pause") }

    suspend fun stop(player: Player) = post { appendPathSegments("Sessions", player.sessionId, "Playing", "Stop") }

    override suspend fun seek(player: Player, position: Duration) = post {
        appendPathSegments("Sessions", player.sessionId, "Playing", "Seek")
        parameters.append("seekPositionTicks", position.ticks.toString())
    }

    /** Switches to the captions with [index], or turns them off when it is null. */
    suspend fun showCaptions(player: Player, index: Int?) = switchTrack(player, "SetSubtitleStreamIndex", index ?: CAPTIONS_OFF)

    /** Switches to the sound track with [index], such as another language or fewer channels. */
    suspend fun playSoundtrack(player: Player, index: Int) = switchTrack(player, "SetAudioStreamIndex", index)

    private suspend fun switchTrack(player: Player, name: String, index: Int) {
        val command = buildJsonObject {
            put("Name", name)
            putJsonObject("Arguments") { put("Index", index.toString()) }
        }
        post(command) { appendPathSegments("Sessions", player.sessionId, "Command") }
    }

    fun posterUrl(itemId: String) = imageUrl(itemId, "Primary", maxWidth = 360)

    fun backdropUrl(itemId: String) = imageUrl(itemId, "Backdrop", maxWidth = 1280)

    private fun imageUrl(itemId: String, kind: String, maxWidth: Int) = buildUrl(server) {
        appendPathSegments("Items", itemId, "Images", kind)
        parameters.append("maxWidth", maxWidth.toString())
    }

    private suspend fun item(id: String) = json.decodeFromString<ItemDto>(get { appendPathSegments("Items", id) })

    private suspend fun items(address: URLBuilder.() -> Unit) = json.decodeFromString<ItemsDto>(get(address)).items

    private suspend fun get(address: URLBuilder.() -> Unit): String = http.send(server) {
        url.address()
        signIn()
    }.bodyAsText()

    private suspend fun post(body: JsonObject? = null, method: HttpMethod = HttpMethod.Post, address: URLBuilder.() -> Unit) {
        http.send(server) {
            this.method = method
            url.address()
            signIn()
            body?.let(::json)
        }
    }

    private fun HttpRequestBuilder.signIn() =
        header(HttpHeaders.Authorization, "MediaBrowser Token=\"$token\"")
}

@Serializable
private class ItemsDto(@SerialName("Items") val items: List<ItemDto>)

@Serializable
private class ItemDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("Type") val type: String? = null,
    @SerialName("ProductionYear") val year: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("RemoteTrailers") val trailers: List<TrailerDto> = emptyList(),
    @SerialName("ParentIndexNumber") val season: Int? = null,
    @SerialName("IndexNumber") val number: Int? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("UserData") val userData: UserDataDto = UserDataDto(),
    /** When a title came out, or a person was born. */
    @SerialName("PremiereDate") val premiere: String? = null,
    /** When a series ended, or a person died. */
    @SerialName("EndDate") val end: String? = null,
    @SerialName("OfficialRating") val certificate: String? = null,
    @SerialName("Taglines") val taglines: List<String> = emptyList(),
    @SerialName("ProviderIds") val providerIds: Map<String, String?> = emptyMap(),
    @SerialName("ProductionLocations") val locations: List<String> = emptyList(),
    @SerialName("People") val people: List<PersonDto> = emptyList(),
    @SerialName("Chapters") val chapters: List<ChapterDto> = emptyList(),
) {
    fun toTitle() = Title(
        id = id,
        name = name,
        isSeries = type == "Series",
        year = year,
        length = ticks(runTimeTicks),
        overview = overview.orEmpty(),
        watched = userData.played,
        resumeAt = ticks(userData.positionTicks),
        trailer = trailers.firstNotNullOfOrNull { it.url },
        genres = genres,
        tmdbId = providerIds["Tmdb"],
    )

    fun toUpNext(lastWatched: String?) = UpNext(
        itemId = id,
        artId = seriesId ?: id,
        name = seriesName ?: name,
        detail = seriesName?.let { episodeLabel(season, number, name) },
        resumeAt = ticks(userData.positionTicks),
        progress = if (runTimeTicks == null) 0f else userData.positionTicks.toFloat() / runTimeTicks,
        lastWatched = lastWatched.orEmpty(),
    )

    fun toEpisode() = Episode(
        id = id,
        season = season ?: 0,
        number = number ?: 0,
        name = name,
        length = ticks(runTimeTicks),
        overview = overview.orEmpty(),
        watched = userData.played,
        resumeAt = ticks(userData.positionTicks),
    )
}

@Serializable
private class PersonDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("Role") val role: String? = null,
    @SerialName("Type") val type: String? = null,
)

@Serializable
private class ChapterDto(@SerialName("Name") val name: String? = null, @SerialName("StartPositionTicks") val startTicks: Long)

@Serializable
private class SegmentsDto(@SerialName("Items") val items: List<SegmentDto>)

@Serializable
private class SegmentDto(@SerialName("StartTicks") val startTicks: Long)

@Serializable
private class PreferencesDto(@SerialName("CustomPrefs") val custom: Map<String, String?> = emptyMap())

@Serializable
private class TrailerDto(@SerialName("Url") val url: String? = null)

@Serializable
private class UserDataDto(
    @SerialName("Played") val played: Boolean = false,
    @SerialName("PlaybackPositionTicks") val positionTicks: Long = 0,
    @SerialName("LastPlayedDate") val lastPlayed: String? = null,
)

@Serializable
private class SessionDto(
    @SerialName("Id") val id: String,
    @SerialName("DeviceName") val deviceName: String? = null,
    @SerialName("SupportsRemoteControl") val supportsRemoteControl: Boolean = false,
    @SerialName("NowPlayingItem") val nowPlaying: NowPlayingDto? = null,
    @SerialName("PlayState") val playState: PlayStateDto? = null,
) {
    fun toPlayer() = Player(id, nowPlaying?.toNowPlaying(playState ?: PlayStateDto()))
}

@Serializable
private class NowPlayingDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("ParentIndexNumber") val season: Int? = null,
    @SerialName("IndexNumber") val number: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("MediaStreams") val streams: List<StreamDto> = emptyList(),
) {
    fun toNowPlaying(state: PlayStateDto) = NowPlaying(
        itemId = id,
        artId = seriesId ?: id,
        title = seriesName ?: name,
        detail = seriesName?.let { episodeLabel(season, number, name) },
        paused = state.isPaused,
        position = ticks(state.positionTicks),
        length = ticks(runTimeTicks),
        captions = tracks("Subtitle").map(StreamDto::toCaptions),
        activeCaptions = state.captionsIndex?.takeIf { it != CAPTIONS_OFF },
        soundtracks = tracks("Audio").map(StreamDto::toSoundtrack),
        activeSoundtrack = state.soundtrackIndex,
    )

    private fun tracks(type: String) = streams.filter { it.type == type }.sortedByDescending { it.language == "eng" }
}

@Serializable
private class StreamDto(
    @SerialName("Type") val type: String,
    @SerialName("Index") val index: Int,
    @SerialName("DisplayTitle") val title: String? = null,
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Language") val language: String? = null,
) {
    fun toCaptions() = Track(index, title?.removeSuffix(" - ${codec?.uppercase()}") ?: "Captions")

    fun toSoundtrack() = Track(index, title?.removeSuffix(" - Default") ?: "Sound track")
}

@Serializable
private class PlayStateDto(
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("PositionTicks") val positionTicks: Long? = null,
    @SerialName("SubtitleStreamIndex") val captionsIndex: Int? = null,
    @SerialName("AudioStreamIndex") val soundtrackIndex: Int? = null,
)
