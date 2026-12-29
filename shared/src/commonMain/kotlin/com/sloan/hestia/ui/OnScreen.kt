package com.sloan.hestia.ui

import com.sloan.hestia.TheaterState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.film
import com.sloan.hestia.gear.Key
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.gear.YouTube
import com.sloan.hestia.gear.controlProjectorApp
import com.sloan.hestia.gear.skipOnRoku
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.youTube
import kotlin.time.Duration

/** What the projector is showing, whichever app it comes from, and how to control it. */
internal class OnScreen(
    val title: String,
    val detail: String?,
    val artUrl: String?,
    /** A tall picture, which only the library has. */
    val posterUrl: String? = null,
    val paused: Boolean,
    /** How far in it is and its tracks, which only Jellyfin tells. */
    val film: NowPlaying? = null,
    val togglePause: () -> Unit,
    val stop: () -> Unit,
    /** Plays the next episode, when there is one. */
    val playNext: (() -> Unit)? = null,
    /** Skips ahead, or back when it is negative, on a screen that can't be sent to an exact place. */
    val skip: ((Duration) -> Unit)? = null,
)

internal fun TheaterState.onScreen(viewModel: TheaterViewModel): OnScreen? {
    val film = film
    val playNext = local.nextEpisode?.let { { viewModel.playNext(it) } }
    val video = youTube as? YouTube.Video
    return when {
        film != null && tv == Tv.LivingRoom -> OnScreen(
            title = film.title,
            detail = film.detail,
            artUrl = viewModel.backdropUrl(film.artId),
            posterUrl = viewModel.posterUrl(film.artId),
            paused = film.paused,
            film = film.copy(captions = emptyList(), soundtracks = emptyList()),
            togglePause = { viewModel.press(Key.PlayPause) },
            stop = { viewModel.press(Key.Home) },
            playNext = playNext,
            skip = { viewModel.press(skipOnRoku(it)) },
        )
        film != null -> OnScreen(
            title = film.title,
            detail = film.detail,
            artUrl = viewModel.backdropUrl(film.artId),
            posterUrl = viewModel.posterUrl(film.artId),
            paused = film.paused,
            film = film,
            togglePause = viewModel::togglePause,
            stop = viewModel::stop,
            playNext = playNext,
        )
        video != null -> OnScreen(
            title = video.title,
            detail = video.channel,
            artUrl = local.startedVideo?.takeIf { it.title == video.title }?.artUrl,
            paused = video.paused,
            togglePause = { viewModel.press(controlProjectorApp(if (video.paused) "media_play" else "media_pause")) },
            stop = { viewModel.press(Key.Home) },
        )
        else -> null
    }
}

internal val NowPlaying.progress get() = if (length.isPositive()) (position / length).toFloat().coerceIn(0f, 1f) else 0f
internal val NowPlaying.timeLeft get() = "${runtime(length - position)} left"
