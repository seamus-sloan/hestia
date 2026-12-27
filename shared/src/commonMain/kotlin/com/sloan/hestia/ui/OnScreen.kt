package com.sloan.hestia.ui

import com.sloan.hestia.TheaterState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.PROJECTOR_CAST
import com.sloan.hestia.gear.YouTube
import com.sloan.hestia.gear.controlProjectorApp
import com.sloan.hestia.gear.pressKey
import com.sloan.hestia.gear.toYouTube
import com.sloan.hestia.library.NowPlaying

/** What the projector is showing, whichever app it comes from, and how to control it. */
internal class OnScreen(
    val title: String,
    val detail: String?,
    val artUrl: String?,
    /** A tall picture, which only the library has. */
    val posterUrl: String? = null,
    val paused: Boolean,
    /** How far in it is and its captions, which only Jellyfin tells. */
    val film: NowPlaying? = null,
    val togglePause: () -> Unit,
    val stop: () -> Unit,
    /** Plays the next episode, when there is one. */
    val playNext: (() -> Unit)? = null,
)

internal val TheaterState.youTube: YouTube? get() = entities[PROJECTOR_CAST]?.toYouTube()

internal fun TheaterState.onScreen(viewModel: TheaterViewModel): OnScreen? {
    val film = local.player?.nowPlaying
    val video = youTube as? YouTube.Video
    return when {
        film != null -> OnScreen(
            title = film.title,
            detail = film.detail,
            artUrl = viewModel.backdropUrl(film.artId),
            posterUrl = viewModel.posterUrl(film.artId),
            paused = film.paused,
            film = film,
            togglePause = viewModel::togglePause,
            stop = viewModel::stop,
            playNext = local.nextEpisode?.let { { viewModel.playNext(it) } },
        )
        video != null -> OnScreen(
            title = video.title,
            detail = video.channel,
            artUrl = local.startedVideo?.takeIf { it.title == video.title }?.artUrl,
            paused = video.paused,
            togglePause = { viewModel.press(controlProjectorApp(if (video.paused) "media_play" else "media_pause")) },
            stop = { viewModel.press(pressKey("HOME")) },
        )
        else -> null
    }
}

internal val NowPlaying.progress get() = if (length.isPositive()) (position / length).toFloat().coerceIn(0f, 1f) else 0f
internal val NowPlaying.timeLeft get() = "${runtime(length - position)} left"
