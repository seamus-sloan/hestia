@file:OptIn(ExperimentalComposeUiApi::class)

package com.sloan.hestia.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sloan.hestia.AboutViewModel
import com.sloan.hestia.LocalState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.library.Order
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.browse
import com.sloan.hestia.library.letter
import com.sloan.hestia.library.topGenres
import kotlinx.coroutines.launch

private const val GENRES = 8
private val LETTERS = listOf('#') + ('A'..'Z')

private val Order.label
    get() = when (this) {
        Order.Newest -> "Newest"
        Order.AToZ -> "A to Z"
        Order.Shortest -> "Shortest"
    }

/**
 * One shelf of the library as a wall of posters, or wherever the [trail] of taps from it leads, which may be a title on
 * another shelf.
 */
@Composable
internal fun TitlesPage(
    shelf: Shelf,
    local: LocalState,
    trail: List<Stop>,
    follow: (List<Stop>) -> Unit,
    viewModel: TheaterViewModel,
    aboutViewModel: AboutViewModel,
) {
    val titles = local.shelves[shelf]
    var text by rememberSaveable { mutableStateOf("") }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var order by rememberSaveable { mutableStateOf(Order.Newest) }
    val wall = rememberLazyGridState()
    val library = local.shelves.values.flatten()
    fun find(stop: Stop?) = library.find { it.id == stop?.id }
    val here = trail.lastOrNull()
    val pages = rememberSaveableStateHolder()

    when {
        titles == null -> Message("Loading")
        here != null && (here.isActor || find(here) != null) -> {
            val back = { follow(trail.dropLast(1)) }
            val open = { stop: Stop -> follow(trail + stop) }
            val about by aboutViewModel.state.collectAsStateWithLifecycle()
            BackHandler(onBack = back)
            pages.SaveableStateProvider("${trail.size}${here.id}") {
                val title = find(here)
                if (title == null) ActorPage(here.id, find(trail.getOrNull(trail.size - 2)), library, aboutViewModel, about, viewModel::posterUrl, open, back)
                else {
                    val episodeId = local.player?.nowPlaying?.takeIf { it.artId == title.id && title.isSeries }?.itemId
                    LaunchedEffect(title.id) { aboutViewModel.loadTitle(title.id, title.isSeries) }
                    LaunchedEffect(episodeId) { episodeId?.let(aboutViewModel::loadEpisode) }
                    if (title.isSeries) SeriesPage(title, local.episodes[title.id], library, viewModel, about, episodeId, open, back)
                    else MoviePage(title, library, viewModel, about, open, back)
                }
            }
        }
        titles.isEmpty() -> Message("Nothing here yet")
        else -> {
            val found = remember(titles, text, genre, order) { titles.browse(text, genre, order) }
            val scope = rememberCoroutineScope()
            LaunchedEffect(text, genre, order) { wall.scrollToItem(0) }
            Column(verticalArrangement = Arrangement.spacedBy(LocalSpace.current.gap)) {
                Tools(text, { text = it }, "Search ${shelf.name.lowercase()}") {
                    Order.entries.filter { it != Order.Shortest || shelf == Shelf.Movies }
                        .forEach { Chip(it.label, it == order) { order = it } }
                    remember(titles) { titles.topGenres(GENRES) }.forEach { Chip(it, it == genre) { genre = if (genre == it) null else it } }
                }
                if (found.isEmpty()) Message("Nothing matches. Try fewer letters or another genre.")
                else Row(Modifier.weight(1f)) {
                    PosterWall(Modifier.weight(1f), wall) {
                        items(found, key = Title::id) { Poster(it.name, viewModel.posterUrl(it.id)) { follow(listOf(Stop(it.id))) } }
                    }
                    if (order == Order.AToZ && LocalSpace.current != Space.Sideways) {
                        LetterStrip(found.mapTo(mutableSetOf(), Title::letter)) { letter ->
                            scope.launch { wall.scrollToItem(found.indexOfFirst { it.letter == letter }) }
                        }
                    }
                }
            }
        }
    }
}

/** A search field with [choices] beside it. */
@Composable
internal fun Tools(text: String, onText: (String) -> Unit, hint: String, choices: @Composable () -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(text, onText, hint, Modifier.width(260.dp), leading = Icons.Search)
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { choices() }
    }

/** Posters side by side, about six across on a tablet and more on a phone. */
@Composable
internal fun PosterWall(
    modifier: Modifier,
    state: LazyGridState,
    content: LazyGridScope.() -> Unit,
) {
    val space = LocalSpace.current
    LazyVerticalGrid(
        GridCells.Adaptive(minSize = if (space == Space.Roomy) 165.dp else 108.dp),
        modifier.fillMaxSize().melting(),
        state,
        contentPadding = PaddingValues(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(space.gap),
        horizontalArrangement = Arrangement.spacedBy(space.gap),
        content = content,
    )
}

/** Jumps to a letter on a tap, or follows a finger down the strip. Letters missing from [present] are faint. */
@Composable
private fun LetterStrip(present: Set<Char>, onLetter: (Char) -> Unit) {
    var last by remember { mutableStateOf<Char?>(null) }
    Column(
        Modifier.width(36.dp).fillMaxHeight().pointerInput(present) {
            detectVerticalDragGestures(onDragEnd = { last = null }) { change, _ ->
                val letter = LETTERS[(change.position.y / size.height * LETTERS.size).toInt().coerceIn(LETTERS.indices)]
                if (letter in present && letter != last) {
                    last = letter
                    onLetter(letter)
                }
            }
        },
    ) {
        LETTERS.forEach { letter ->
            val here = letter in present
            Box(
                Modifier.weight(1f).fillMaxWidth().alpha(if (here) 1f else 0.35f).clickable(enabled = here) { onLetter(letter) },
                Alignment.Center,
            ) { Text(letter.toString(), fontSize = 14.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold) }
        }
    }
}
