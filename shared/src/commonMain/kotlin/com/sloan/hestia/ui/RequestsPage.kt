package com.sloan.hestia.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sloan.hestia.Verdict
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.RequestsViewModel
import com.sloan.hestia.requests.Wanted
import com.sloan.hestia.scoreText

internal val Availability.label
    get() = when (this) {
        Availability.Missing -> null
        Availability.Requested -> "Requested"
        Availability.InLibrary -> "In library"
        Availability.Blocked -> "Blocked"
    }

/** Searches Seerr for something to request or to score, and lists what the household has [rated] where it keeps scores. */
@Composable
internal fun RequestsPage(viewModel: RequestsViewModel, rated: List<Verdict>?, onOpen: (Wanted) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shelf = rememberLazyGridState()
    var showsRated by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.search(state.text) }
    Column(verticalArrangement = Arrangement.spacedBy(LocalSpace.current.gap)) {
        val search = { text: String ->
            showsRated = false
            viewModel.search(text)
        }
        Tools(state.text, search, "Search to request") {
            if (rated != null) Chip("Rated", showsRated) { showsRated = !showsRated }
            if (state.text.isBlank() && !showsRated) Label("Trending now", size = 16.sp)
        }
        val results = state.results
        when {
            showsRated -> RatedWall(rated.orEmpty(), Modifier.weight(1f), onOpen)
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

/** Everything the household has scored, each with its score, and whose record keeps them. */
@Composable
internal fun RatedWall(rated: List<Verdict>, modifier: Modifier = Modifier, onOpen: (Wanted) -> Unit) = Column(modifier, Arrangement.spacedBy(8.dp)) {
    if (rated.isEmpty()) Box(Modifier.weight(1f)) { Message("Nothing rated yet") }
    else PosterWall(Modifier.weight(1f), rememberLazyGridState()) {
        items(rated, key = { "${it.wanted.isSeries}${it.wanted.tmdbId}" }) { verdict ->
            Poster(verdict.wanted.name, verdict.wanted.posterUrl, badge = scoreText(verdict.score)) { onOpen(verdict.wanted) }
        }
    }
    Detail("Scores are kept in a TMDB account. This product uses the TMDB API but is not endorsed or certified by TMDB.", size = 13.sp, maxLines = 2)
}
