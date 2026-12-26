package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.library.Episode
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.next
import kotlin.time.Duration

private const val LOOKALIKES = 12

/** One movie: its picture, its story, and more like it from [shelf]. */
@Composable
internal fun MoviePage(movie: Title, shelf: List<Title>, viewModel: TheaterViewModel, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val lookalikes = shelf.filter { it.id != movie.id && it.genres.any(movie.genres::contains) }.take(LOOKALIKES)
    DetailPage(
        name = movie.name,
        facts = movie.facts,
        overview = movie.overview,
        artUrl = viewModel.backdropUrl(movie.id),
        onBack = onBack,
        actions = {
            PillButton(if (movie.resumeAt.isPositive()) "Resume" else "Play", { viewModel.play(movie) }, Icons.Play)
            movie.trailer?.let { PillButton("Trailer", { viewModel.playTrailer(movie.name, it) }, lit = false) }
        },
    ) {
        if (lookalikes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading("More like this", 20.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(lookalikes, key = Title::id) { Poster(it.name, viewModel.posterUrl(it.id), Modifier.width(108.dp)) { onOpen(it.id) } }
                }
            }
        }
    }
}

/** One series, with its episodes beside it where there is room and under it where there isn't. */
@Composable
internal fun SeriesPage(series: Title, episodes: List<Episode>?, viewModel: TheaterViewModel, onBack: () -> Unit) {
    LaunchedEffect(series.id) { viewModel.loadEpisodes(series) }
    val next = episodes?.next()
    var season by rememberSaveable(series.id, next?.season) { mutableStateOf(next?.season) }
    val about = @Composable { artSize: Modifier ->
        Art(viewModel.backdropUrl(series.id), Modifier.fillMaxWidth().then(artSize))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Hearth.Well).padding(20.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            Words(series.name, series.facts, series.overview, storyLines = 3) {
                next?.let {
                    val verb = if (it.resumeAt.isPositive()) "Resume" else "Play"
                    PillButton("$verb ${it.label}", { viewModel.play(series, it) }, Icons.Play)
                }
                series.trailer?.let { PillButton("Trailer", { viewModel.playTrailer(series.name, it) }, lit = false) }
            }
        }
    }
    val list: LazyListScope.() -> Unit = {
        if (episodes == null) item { Label("Loading episodes", Modifier.padding(16.dp)) }
        else {
            item { Seasons(episodes.map(Episode::season).distinct(), season) { season = it } }
            items(episodes.filter { it.season == season }, key = Episode::id) { EpisodeRow(it) { viewModel.play(series, it) } }
        }
    }
    if (LocalSpace.current == Space.Upright) {
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton("Back", onBack, Icons.Back, lit = false)
                    about(Modifier.aspectRatio(16f / 9f))
                }
            }
            list()
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            val roomy = LocalSpace.current == Space.Roomy
            Column(
                Modifier.weight(0.72f).then(if (roomy) Modifier else Modifier.verticalScroll(rememberScrollState())),
                Arrangement.spacedBy(12.dp),
            ) {
                PillButton("Back", onBack, Icons.Back, lit = false)
                about(if (roomy) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f))
            }
            LazyColumn(Modifier.weight(1f).fillMaxHeight().melting(), verticalArrangement = Arrangement.spacedBy(8.dp), content = list)
        }
    }
}

/** One title filling the page. [below] follows once the story is told. */
@Composable
internal fun DetailPage(
    name: String,
    facts: String,
    overview: String,
    artUrl: String?,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
    below: @Composable () -> Unit = {},
) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
    PillButton("Back", onBack, Icons.Back, lit = false)
    val space = LocalSpace.current
    if (space == Space.Upright) {
        Art(artUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Words(name, facts, overview, storyLines = 12, actions)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Art(artUrl, Modifier.weight(1.15f).aspectRatio(16f / 9f))
            Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                Words(name, facts, overview, storyLines = if (space == Space.Roomy) 7 else 3, actions)
            }
        }
    }
    below()
}

@Composable
private fun Words(name: String, facts: String, overview: String, storyLines: Int, actions: @Composable () -> Unit) {
    Heading(name, if (LocalSpace.current == Space.Roomy) 42.sp else 30.sp)
    Detail(facts, size = 17.sp, maxLines = 2)
    if (overview.isNotEmpty()) StoryText(overview, maxLines = storyLines)
    Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(10.dp)) { actions() }
}

private val Title.facts
    get() = listOfNotNull(
        year?.toString(),
        length.takeIf { it.isPositive() && !isSeries }?.let(::runtime),
        genres.take(3).joinToString(", ").ifEmpty { null },
        "Watched".takeIf { watched },
    ).joinToString(", ")

@Composable
private fun Seasons(seasons: List<Int>, current: Int?, onPick: (Int) -> Unit) {
    if (seasons.size < 2) return
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        seasons.forEach { Chip(if (it == 0) "Specials" else "Season $it", it == current) { onPick(it) } }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, onClick: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(Hearth.Well)
        .clickable(role = Role.Button, onClickLabel = "Play", onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 12.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Detail(episode.number.toString(), Modifier.width(32.dp), size = 20.sp)
    Column(Modifier.weight(1f)) {
        Label(episode.name)
        Detail(
            listOfNotNull(
                episode.length.takeIf(Duration::isPositive)?.let(::runtime),
                episode.resumeAt.takeIf(Duration::isPositive)?.let { "${runtime(episode.length - it)} left" },
            ).joinToString(", "),
            size = 14.sp,
        )
    }
    if (episode.watched) Glyph(Icons.Check, "Watched", 22.dp)
}
