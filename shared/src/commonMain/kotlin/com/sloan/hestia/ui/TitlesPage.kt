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
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.library.Episode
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

/** One shelf of the library as a wall of posters, or one title opened from it. [titles] is null until the shelf loads. */
@Composable
internal fun TitlesPage(
    shelf: Shelf,
    titles: List<Title>?,
    episodes: Map<String, List<Episode>>,
    openId: String?,
    onOpen: (String?) -> Unit,
    viewModel: TheaterViewModel,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var order by rememberSaveable { mutableStateOf(Order.Newest) }
    val wall = rememberLazyGridState()
    val open = titles?.find { it.id == openId }

    when {
        titles == null -> Message("Loading")
        titles.isEmpty() -> Message("Nothing here yet")
        open != null -> {
            BackHandler { onOpen(null) }
            if (open.isSeries) SeriesPage(open, episodes[open.id], viewModel) { onOpen(null) }
            else MoviePage(open, titles, viewModel, onOpen) { onOpen(null) }
        }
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
                        items(found, key = Title::id) { Poster(it.name, viewModel.posterUrl(it.id)) { onOpen(it.id) } }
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

/** A search field with [choices] beside it, or under it on a phone held upright. */
@Composable
internal fun Tools(text: String, onText: (String) -> Unit, hint: String, choices: @Composable () -> Unit) {
    val scrolling = @Composable { modifier: Modifier ->
        Row(modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { choices() }
    }
    if (LocalSpace.current == Space.Upright) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(text, onText, hint, leading = Icons.Search)
            scrolling(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(text, onText, hint, Modifier.width(260.dp), leading = Icons.Search)
            scrolling(Modifier.weight(1f))
        }
    }
}

/** Posters side by side, about six across on a tablet and three on a phone. */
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
