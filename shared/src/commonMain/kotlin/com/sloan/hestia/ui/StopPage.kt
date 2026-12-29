@file:OptIn(ExperimentalComposeUiApi::class)

package com.sloan.hestia.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sloan.hestia.AboutViewModel
import com.sloan.hestia.LocalState
import com.sloan.hestia.Stop
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.requests.Wanted
import com.sloan.hestia.verdictKey

/** The page at the end of a [trail] of taps, about a title or a person. */
@Composable
internal fun StopPage(
    trail: List<Stop>,
    local: LocalState,
    viewModel: TheaterViewModel,
    aboutViewModel: AboutViewModel,
    onOpen: (Stop) -> Unit,
    onWanted: (Wanted) -> Unit,
    onBack: () -> Unit,
) {
    val about by aboutViewModel.state.collectAsStateWithLifecycle()
    val library = local.shelves.values.flatten()
    BackHandler(onBack = onBack)
    when (val stop = trail.last()) {
        is Stop.Title -> {
            val title = library.find { it.id == stop.id } ?: return LongPage(onBack) { Message("Loading") }
            val episodeId = local.player?.nowPlaying?.takeIf { it.artId == title.id && title.isSeries }?.itemId
            LaunchedEffect(stop) { aboutViewModel.loadTitle(stop, title.isSeries) }
            LaunchedEffect(episodeId) { episodeId?.let { aboutViewModel.loadEpisode(Stop.Title(it)) } }
            if (title.isSeries) SeriesPage(title, local.episodes[title.id], library, viewModel, about, episodeId, onOpen, onBack)
            else MoviePage(title, local.verdicts[title.verdictKey], library, viewModel, about, onOpen, onBack)
        }
        is Stop.Request -> {
            LaunchedEffect(stop) { aboutViewModel.loadRequest(stop) }
            RequestPage(stop, viewModel, about, aboutViewModel::request, onOpen, onWanted, onBack)
        }
        is Stop.Actor, is Stop.Person -> {
            LaunchedEffect(stop) { aboutViewModel.loadActor(stop) }
            ActorPage(stop, trail.getOrNull(trail.lastIndex - 1), library, about, viewModel::posterUrl, onOpen, onWanted, onBack)
        }
    }
}
