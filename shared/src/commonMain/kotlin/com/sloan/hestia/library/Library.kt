package com.sloan.hestia.library

import kotlin.time.Duration

/** A Jellyfin library, named as it is in Jellyfin. */
enum class Shelf { Movies, Shows, Anime }

/** A movie or a series. */
data class Title(
    val id: String,
    val name: String,
    val isSeries: Boolean,
    val year: Int? = null,
    val length: Duration = Duration.ZERO,
    val overview: String = "",
    val watched: Boolean = false,
    val resumeAt: Duration = Duration.ZERO,
    /** Address of a trailer on the web, usually YouTube. */
    val trailer: String? = null,
    val genres: List<String> = emptyList(),
    val tmdbId: String? = null,
)

data class Episode(
    val id: String,
    val season: Int,
    val number: Int,
    val name: String,
    val length: Duration = Duration.ZERO,
    val overview: String = "",
    val watched: Boolean = false,
    val resumeAt: Duration = Duration.ZERO,
) {
    val label get() = "S$season E$number"
}

/** The episode to carry on with: the first unwatched one, or the very first when all are watched. */
fun List<Episode>.next(): Episode? = firstOrNull { !it.watched && it.season > 0 } ?: firstOrNull { it.season > 0 } ?: firstOrNull()

/** Something to carry on with: a half-watched item or the next episode of a series. */
data class UpNext(
    val itemId: String,
    /** Item whose artwork stands for this: the series for an episode, otherwise the item itself. */
    val artId: String,
    val name: String,
    val detail: String? = null,
    val resumeAt: Duration = Duration.ZERO,
    /** How much has been watched, from 0 to 1. */
    val progress: Float = 0f,
    /** When this, or its series, was last watched, in a form that sorts by time. Empty when unknown. */
    val lastWatched: String = "",
) {
    /** How long until it ends, or null when it hasn't been started. */
    val left: Duration? get() = if (progress > 0) resumeAt * (1.0 / progress - 1) else null
}

/** One set of captions, or one sound track. */
data class Track(val index: Int, val label: String)

/** What the projector's Jellyfin app is playing. */
data class NowPlaying(
    val itemId: String,
    /** Item whose poster and backdrop stand for this: the series for an episode, otherwise the item itself. */
    val artId: String,
    val title: String,
    val detail: String? = null,
    val paused: Boolean = false,
    val position: Duration = Duration.ZERO,
    val length: Duration = Duration.ZERO,
    val captions: List<Track> = emptyList(),
    /** Index of the captions on screen, or null when they are off. */
    val activeCaptions: Int? = null,
    val soundtracks: List<Track> = emptyList(),
    val activeSoundtrack: Int? = null,
) {
    val isEpisode get() = artId != itemId
}

/** A device running Jellyfin that accepts remote control. */
data class Player(val sessionId: String, val nowPlaying: NowPlaying?)

/** The player that shows the library on the projector. Every call may throw [kotlinx.io.IOException]. */
interface ProjectorPlayer {
    /** Returns the projector's player, or null while its Jellyfin app is closed. */
    suspend fun projector(): Player?
    suspend fun play(player: Player, itemId: String, from: Duration)
    suspend fun seek(player: Player, position: Duration)
    suspend fun pause(player: Player)
}
