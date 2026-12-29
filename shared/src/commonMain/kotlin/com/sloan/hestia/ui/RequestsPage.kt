@file:OptIn(ExperimentalComposeUiApi::class)

package com.sloan.hestia.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.RequestsViewModel
import com.sloan.hestia.requests.Wanted

internal val Availability.label
    get() = when (this) {
        Availability.Missing -> null
        Availability.Requested -> "Requested"
        Availability.InLibrary -> "In library"
        Availability.Blocked -> "Blocked"
    }

/** Searches Seerr and requests what isn't in the library yet. */
@Composable
internal fun RequestsPage(viewModel: RequestsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<Int?>(null) }
    val shelf = rememberLazyGridState()
    val open = state.results?.find { it.tmdbId == openId }

    if (open != null) {
        BackHandler { openId = null }
        WantedDetail(open, state.problem, { viewModel.request(open) }) { openId = null }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(LocalSpace.current.gap)) {
        Tools(state.text, viewModel::search, "Search to request") { if (state.text.isBlank()) Label("Trending now", size = 16.sp) }
        val results = state.results
        when {
            state.problem != null -> Message(state.problem.orEmpty())
            results == null -> Message("Loading")
            results.isEmpty() -> Message("Nothing found for \"${state.text}\"")
            else -> PosterWall(Modifier.weight(1f), shelf) {
                items(results, key = { "${it.isSeries}${it.tmdbId}" }) { wanted ->
                    Poster(wanted.name, wanted.posterUrl, badge = wanted.availability.label) { openId = wanted.tmdbId }
                }
            }
        }
    }
}

@Composable
internal fun WantedDetail(wanted: Wanted, problem: String?, onRequest: () -> Unit, onBack: () -> Unit) = DetailPage(
    name = wanted.name,
    facts = listOfNotNull(wanted.year?.toString(), if (wanted.isSeries) "Show" else "Movie").joinToString(", "),
    overview = wanted.overview,
    artUrl = wanted.backdropUrl ?: wanted.posterUrl,
    onBack = onBack,
    actions = {
        val label = problem ?: wanted.availability.label
        if (label != null) Label(label, size = 19.sp, maxLines = 2)
        else PillButton(if (wanted.isSeries) "Request every season" else "Request", onRequest, Icons.Plus)
    },
)
