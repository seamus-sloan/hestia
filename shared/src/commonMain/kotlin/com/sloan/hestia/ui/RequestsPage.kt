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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** Searches Seerr for something to request. */
@Composable
internal fun RequestsPage(viewModel: RequestsViewModel, onOpen: (Wanted) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shelf = rememberLazyGridState()
    LaunchedEffect(Unit) { viewModel.search(state.text) }
    Column(verticalArrangement = Arrangement.spacedBy(LocalSpace.current.gap)) {
        Tools(state.text, viewModel::search, "Search to request") { if (state.text.isBlank()) Label("Trending now", size = 16.sp) }
        val results = state.results
        when {
            state.problem != null -> Message(state.problem.orEmpty())
            results == null -> Message("Loading")
            results.isEmpty() -> Message("Nothing found for \"${state.text}\"")
            else -> PosterWall(Modifier.weight(1f), shelf) {
                items(results, key = { "${it.isSeries}${it.tmdbId}" }) { wanted ->
                    Poster(wanted.name, wanted.posterUrl, badge = wanted.availability.label) { onOpen(wanted) }
                }
            }
        }
    }
}
