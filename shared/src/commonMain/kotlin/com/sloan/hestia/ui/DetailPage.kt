package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import com.sloan.hestia.AboutState
import com.sloan.hestia.Stop
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.library.Episode
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.next
import com.sloan.hestia.requests.Ratings
import com.sloan.hestia.requests.withTmdb
import com.sloan.hestia.requests.Wanted
import kotlin.time.Duration

/** One movie: its picture, its story, the household's [score], who is in it, and more like it from the [library]. */
@Composable
internal fun MoviePage(
    movie: Title,
    score: Double?,
    onRate: (() -> Unit)?,
    library: List<Title>,
    viewModel: TheaterViewModel,
    about: AboutState,
    onOpen: (Stop) -> Unit,
    onBack: () -> Unit,
) {
    val stop = Stop.Title(movie.id)
    DetailPage(
        name = movie.name,
        facts = movie.facts(about),
        overview = movie.overview,
        artUrl = viewModel.backdropUrl(movie.id),
        onBack = onBack,
        actions = {
            PillButton(if (movie.resumeAt.isPositive()) "Resume" else "Play", { viewModel.play(movie) }, Icons.Play)
            movie.trailer?.let { PillButton("Trailer", { viewModel.playTrailer(movie.name, it) }, lit = false) }
            if (score == null && onRate != null) PillButton("Rate", onRate, Icons.Star, lit = false)
        },
        praise = { Praise(stop, about, score, onRate) },
    ) { AboutTitle(stop, about, onOpen) { Similar(stop, about, library, viewModel::posterUrl, onOpen) } }
}

/** One title from outside the library, which can be requested and given a [score], and what is known about it. */
@Composable
internal fun RequestPage(
    stop: Stop.Request,
    score: Double?,
    onRate: ((Wanted) -> Unit)?,
    viewModel: TheaterViewModel,
    about: AboutState,
    onRequest: (Wanted) -> Unit,
    onOpen: (Stop) -> Unit,
    onWanted: (Wanted) -> Unit,
    onBack: () -> Unit,
) {
    val wanted = about.wanted[stop] ?: return LongPage(onBack) { Message("Loading") }
    val details = about.details[stop]
    DetailPage(
        name = wanted.name,
        facts = facts(wanted.year, about.titles[stop]?.certificate, details?.length ?: Duration.ZERO, details?.genres.orEmpty()),
        overview = wanted.overview,
        artUrl = wanted.backdropUrl ?: wanted.posterUrl,
        onBack = onBack,
        actions = {
            val label = if (about.turnedDown) "Seerr turned down ${wanted.name}" else wanted.availability.label
            if (label != null) Label(label, Modifier.align(Alignment.CenterVertically), size = 19.sp, maxLines = 2)
            else PillButton(if (wanted.isSeries) "Request every season" else "Request", { onRequest(wanted) }, Icons.Plus)
            details?.trailer?.let { PillButton("Trailer", { viewModel.playTrailer(wanted.name, it) }, lit = false) }
            if (score == null && onRate != null) PillButton("Rate", { onRate(wanted) }, Icons.Star, lit = false)
        },
        praise = { Praise(stop, about, score, onRate?.let { { it(wanted) } }) },
    ) { AboutTitle(stop, about, onOpen) { Strip("More like this", about.alike[stop].orEmpty()) { WantedTile(it, onWanted = onWanted) } } }
}

/** How a title was received, by TMDB's own visitors too. */
private fun AboutState.reception(stop: Stop) = (ratings[stop] ?: Ratings()).withTmdb(details[stop])

/** Who made it, how it was received, by the household too when it gave a score of its [own], and its tagline. */
@Composable
private fun Praise(stop: Stop, about: AboutState, own: Double?, onOwn: (() -> Unit)?) {
    Makers(stop, about)
    Scores(about.reception(stop), about.titles[stop]?.imdbId, ours = own, onOurs = onOwn ?: {})
    about.titles[stop]?.tagline?.let { Label(it, maxLines = 2) }
}

/** One series, with its episodes or its cast beside it. [episodeId] is the episode of it that is playing. */
@Composable
internal fun SeriesPage(
    series: Title,
    score: Double?,
    onRate: (() -> Unit)?,
    episodes: List<Episode>?,
    library: List<Title>,
    viewModel: TheaterViewModel,
    about: AboutState,
    episodeId: String?,
    onOpen: (Stop) -> Unit,
    onBack: () -> Unit,
) {
    val stop = Stop.Title(series.id)
    LaunchedEffect(series.id) { viewModel.loadEpisodes(series) }
    val next = episodes?.next()
    var season by rememberSaveable(series.id, next?.season) { mutableStateOf(next?.season) }
    var showsAbout by rememberSaveable { mutableStateOf(episodeId != null) }
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        val roomy = LocalSpace.current == Space.Roomy
        Column(
            Modifier.weight(0.72f).then(if (roomy) Modifier else Modifier.verticalScroll(rememberScrollState())),
            Arrangement.spacedBy(12.dp),
        ) {
            PillButton("Back", onBack, Icons.Back, lit = false)
            Art(viewModel.backdropUrl(series.id), Modifier.fillMaxWidth().then(if (roomy) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Hearth.Well).padding(20.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                Words(series.name, series.facts(about), series.overview, storyLines = if (roomy) 2 else 3, {
                    Scores(about.reception(stop), about.titles[stop]?.imdbId, rest = Hearth.Raised, ours = score, onOurs = onRate ?: {})
                }) {
                    next?.let {
                        val verb = if (it.resumeAt.isPositive()) "Resume" else "Play"
                        PillButton("$verb ${it.label}", { viewModel.play(series, it) }, Icons.Play)
                    }
                    series.trailer?.let { PillButton("Trailer", { viewModel.playTrailer(series.name, it) }, lit = false) }
                    if (score == null && onRate != null) PillButton("Rate", onRate, Icons.Star, lit = false)
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxHeight().melting(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Seasons(episodes.orEmpty().map(Episode::season).distinct(), season.takeUnless { showsAbout }, showsAbout, { showsAbout = true }) {
                    season = it
                    showsAbout = false
                }
            }
            if (showsAbout) item {
                AboutTitle(stop, about, onOpen, episode = episodeId?.let { Stop.Title(it) }) { Similar(stop, about, library, viewModel::posterUrl, onOpen) }
            }
            else if (episodes == null) item { Label("Loading episodes", Modifier.padding(16.dp)) }
            else {
                items(episodes.filter { it.season == season }, key = Episode::id) { episode ->
                    HoldToMark(episode.id, episode.watched) { onHold -> EpisodeRow(episode, onHold) { viewModel.play(series, episode) } }
                }
            }
        }
    }
}

/** A page to scroll through under a Back button that stays put. */
@Composable
internal fun LongPage(onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 70.dp), Arrangement.spacedBy(16.dp), content = content)
    PillButton("Back", onBack, Icons.Back, lit = false)
}

/** One title filling the page. [below] follows once the story is told. */
@Composable
internal fun DetailPage(
    name: String,
    facts: String,
    overview: String,
    artUrl: String?,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    praise: @Composable () -> Unit = {},
    below: @Composable () -> Unit = {},
) = LongPage(onBack) {
    val space = LocalSpace.current
    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Art(artUrl, Modifier.weight(1.15f).aspectRatio(16f / 9f))
        Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
            Words(name, facts, overview, storyLines = if (space == Space.Roomy) 5 else 3, praise, actions)
        }
    }
    below()
}

@Composable
private fun Words(name: String, facts: String, overview: String, storyLines: Int, praise: @Composable () -> Unit, actions: @Composable RowScope.() -> Unit) {
    val roomy = LocalSpace.current == Space.Roomy
    Heading(name, if (roomy) 42.sp else 30.sp)
    Detail(facts, size = 17.sp, maxLines = 2)
    if (roomy) praise()
    if (overview.isNotEmpty()) StoryText(overview, maxLines = storyLines)
    FlowRow(Modifier.padding(top = 6.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp)) { actions() }
    if (!roomy) praise()
}

private fun Title.facts(about: AboutState) = facts(
    year,
    about.titles[Stop.Title(id)]?.certificate,
    if (isSeries) Duration.ZERO else length,
    genres,
    watched,
)

private fun facts(year: Int?, certificate: String?, length: Duration, genres: List<String>, watched: Boolean = false) = listOfNotNull(
    year?.toString(),
    certificate,
    length.takeIf(Duration::isPositive)?.let(::runtime),
    genres.take(3).joinToString(", ").ifEmpty { null },
    "Watched".takeIf { watched },
).joinToString(", ")

@Composable
private fun Seasons(seasons: List<Int>, current: Int?, showsAbout: Boolean, onAbout: () -> Unit, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        seasons.forEach { Chip(if (it == 0) "Specials" else "Season $it", it == current) { onPick(it) } }
        Chip("Cast and more", showsAbout, onAbout)
    }
}

@Composable
private fun EpisodeRow(episode: Episode, onHold: () -> Unit, onClick: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(Hearth.Well)
        .combinedClickable(role = Role.Button, onClickLabel = "Play", onLongClickLabel = "More", onLongClick = onHold, onClick = onClick)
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
