package com.sloan.hestia.youtube

import com.sloan.hestia.send
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ParametersBuilder
import io.ktor.http.appendPathSegments
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val YOUTUBE_DATA = "https://www.googleapis.com/youtube/v3"

/** Google answers at most this many items at once. */
private const val PAGE = 50
private const val MAX_SUBSCRIPTION_PAGES = 5
private const val UPLOADS_PER_CHANNEL = 5
private const val SEARCH_RESULTS = 25
private const val REQUESTS_AT_ONCE = 8
private val ACCESS_TOKEN_LIFE = 50.minutes

/**
 * Reads YouTube as the person who owns [refreshToken]. Every call may throw [IOException], or [SignedOutException] once
 * Google stops accepting the token. Google allows 100 searches a day, and [latest] costs about one of 10,000 daily
 * units per subscription.
 */
class YouTubeClient(
    private val http: HttpClient,
    private val google: GoogleSignIn,
    private val refreshToken: String,
    private val server: String = YOUTUBE_DATA,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val signIn = Mutex()
    private var accessToken: String? = null
    private var signedInAt = TimeSource.Monotonic.markNow()

    suspend fun me(): Profile {
        val me = get<ItemsDto<ChannelDto>>("channels") {
            append("part", "snippet")
            append("mine", "true")
        }.items.firstOrNull() ?: throw IOException("This Google account has no YouTube channel")
        return Profile(me.snippet.title, me.snippet.thumbnails["default"]?.url)
    }

    /** Returns the newest videos from every subscription, newest first. */
    suspend fun latest(): List<Video> = coroutineScope {
        val gate = Semaphore(REQUESTS_AT_ONCE)
        val uploads = subscriptions().map { channel -> async { gate.withPermit { uploads(channel) } } }.awaitAll().flatten()
        videos(uploads.sortedByDescending { it.videoPublishedAt?.let(Instant::parse) }.take(PAGE).map(UploadDetailsDto::videoId))
    }

    suspend fun search(text: String): List<Video> = videos(
        get<ItemsDto<FoundDto>>("search") {
            append("part", "id")
            append("type", "video")
            append("maxResults", SEARCH_RESULTS.toString())
            append("q", text)
        }.items.map { it.id.videoId },
    )

    private suspend fun subscriptions(): List<String> {
        val channels = mutableListOf<String>()
        var page: String? = null
        repeat(MAX_SUBSCRIPTION_PAGES) {
            val answer = get<ItemsDto<SubscriptionDto>>("subscriptions") {
                append("part", "snippet")
                append("mine", "true")
                append("maxResults", PAGE.toString())
                page?.let { append("pageToken", it) }
            }
            channels += answer.items.map { it.snippet.resourceId.channelId }
            page = answer.nextPageToken ?: return channels
        }
        return channels
    }

    /** Every channel UC… has a playlist UULF… of its uploads without Shorts and streams. It is missing when empty. */
    private suspend fun uploads(channelId: String): List<UploadDetailsDto> = try {
        get<ItemsDto<UploadDto>>("playlistItems") {
            append("part", "contentDetails")
            append("playlistId", "UULF" + channelId.removePrefix("UC"))
            append("maxResults", UPLOADS_PER_CHANNEL.toString())
        }.items.map(UploadDto::contentDetails).filter { it.videoPublishedAt != null }
    } catch (e: SignedOutException) {
        throw e
    } catch (_: IOException) {
        emptyList()
    }

    private suspend fun videos(ids: List<String>): List<Video> {
        if (ids.isEmpty()) return emptyList()
        val found = get<ItemsDto<VideoDto>>("videos") {
            append("part", "snippet,contentDetails")
            append("id", ids.joinToString(","))
        }.items.map(VideoDto::toVideo).filter { it.length.isPositive() }.associateBy(Video::id)
        return ids.mapNotNull(found::get)
    }

    private suspend inline fun <reified T> get(resource: String, crossinline query: ParametersBuilder.() -> Unit): T {
        val token = accessToken()
        val answer = http.send(server) {
            url {
                appendPathSegments(resource)
                parameters.query()
            }
            bearerAuth(token)
        }
        return json.decodeFromString<T>(answer.bodyAsText())
    }

    private suspend fun accessToken(): String = signIn.withLock {
        accessToken?.takeIf { signedInAt.elapsedNow() < ACCESS_TOKEN_LIFE } ?: google.accessToken(refreshToken).also {
            accessToken = it
            signedInAt = TimeSource.Monotonic.markNow()
        }
    }
}

@Serializable
private class ItemsDto<T>(val items: List<T> = emptyList(), val nextPageToken: String? = null)

@Serializable
private class ThumbnailDto(val url: String)

@Serializable
private class ChannelDto(val snippet: ChannelSnippetDto)

@Serializable
private class ChannelSnippetDto(val title: String, val thumbnails: Map<String, ThumbnailDto> = emptyMap())

@Serializable
private class SubscriptionDto(val snippet: SubscriptionSnippetDto)

@Serializable
private class SubscriptionSnippetDto(val resourceId: ResourceDto)

@Serializable
private class ResourceDto(val channelId: String)

@Serializable
private class UploadDto(val contentDetails: UploadDetailsDto)

@Serializable
private class UploadDetailsDto(val videoId: String, val videoPublishedAt: String? = null)

@Serializable
private class FoundDto(val id: FoundIdDto)

@Serializable
private class FoundIdDto(val videoId: String)

@Serializable
private class VideoDto(val id: String, val snippet: VideoSnippetDto, val contentDetails: VideoDetailsDto) {
    fun toVideo() = Video(
        id = id,
        title = snippet.title,
        channel = snippet.channelTitle,
        published = Instant.parse(snippet.publishedAt),
        length = Duration.parseIsoString(contentDetails.duration),
        thumbnailUrl = snippet.picture("medium", "high", "default"),
        artUrl = snippet.picture("maxres", "standard", "high"),
    )
}

@Serializable
private class VideoSnippetDto(
    val title: String,
    val channelTitle: String,
    val publishedAt: String,
    val thumbnails: Map<String, ThumbnailDto> = emptyMap(),
) {
    fun picture(vararg sizes: String) = sizes.firstNotNullOfOrNull { thumbnails[it]?.url }
}

@Serializable
private class VideoDetailsDto(val duration: String = "PT0S")
