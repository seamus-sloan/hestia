@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)

package com.sloan.hestia.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.AboutState
import com.sloan.hestia.AboutViewModel
import com.sloan.hestia.library.Actor
import com.sloan.hestia.library.CastMember
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.ageOn
import com.sloan.hestia.requests.Ratings
import com.sloan.hestia.requests.around
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char

private const val IMDB = "https://www.imdb.com"
private const val SHORT_STORY = 5

private val Day = LocalDate.Format {
    monthName(MonthNames.ENGLISH_FULL)
    char(' ')
    day(padding = Padding.NONE)
    chars(", ")
    year()
}

/** A place in the library: a title, or an actor in it. */
internal data class Stop(val id: String, val isActor: Boolean = false)

/** What the critics and the audience thought. Each score opens the page it comes from. */
@Composable
internal fun Scores(ratings: Ratings, imdbId: String?, rest: Color = Hearth.Well) {
    val browser = LocalUriHandler.current
    @Composable fun Score(from: String, score: String, url: String?) =
        Pressable({ url?.let(browser::openUri) }, Modifier.height(48.dp), rest = rest, label = "Open $from") {
            Row(Modifier.padding(horizontal = 18.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Detail(from)
                Label(score)
            }
        }
    if (ratings == Ratings()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ratings.imdb?.let { Score("IMDb", it.toString(), imdbId?.let { "$IMDB/title/$it" }) }
        ratings.critics?.let { Score("Rotten Tomatoes", "$it%", ratings.tomatoesUrl) }
        ratings.audience?.let { Score("Audience", "$it%", ratings.tomatoesUrl) }
    }
}

/** Who directed the movie or created the show, where anyone is named. */
@Composable
internal fun Makers(title: Title, about: AboutState) {
    val names = about.makers[title.id].orEmpty()
    if (names.isNotEmpty()) Detail("${if (title.isSeries) "Created" else "Directed"} by ${names.joinToString(", ")}", size = 17.sp, maxLines = 2)
}

/** The people in [title], more like it, and how it was made. Leaves out whatever isn't known. */
@Composable
internal fun AboutTitle(title: Title, about: AboutState, episodeCast: List<CastMember>, library: List<Title>, posterUrl: (String) -> String, onOpen: (Stop) -> Unit) {
    val known = about.titles[title.id] ?: return
    val similar = known.similar.mapNotNull { id -> library.find { it.id == id } }
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        if (title.isSeries) Makers(title, about)
        Cast("In this episode", episodeCast, posterUrl, onOpen)
        Cast("Cast", known.cast, posterUrl, onOpen)
        Strip("More like this", similar) { Tile(it.name, posterUrl(it.id), listOfNotNull(it.year?.toString())) { onOpen(Stop(it.id)) } }
        MakingOf(about.places[title.id].orEmpty(), known.imdbId)
    }
}

@Composable
private fun Cast(name: String, cast: List<CastMember>, posterUrl: (String) -> String, onOpen: (Stop) -> Unit) = Strip(name, cast) { member ->
    Tile(member.name, posterUrl(member.id), listOfNotNull(member.role.ifEmpty { null }, member.age?.let { "$it at release" })) {
        onOpen(Stop(member.id, isActor = true))
    }
}

@Composable
private fun MakingOf(places: List<String>, imdbId: String?) {
    if (places.isEmpty() && imdbId == null) return
    val browser = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading("Behind the scenes", 20.sp)
        if (places.isNotEmpty()) StoryText("Filming locations: ${places.joinToString(", ")}")
        imdbId?.let { id ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("IMDb" to "", "Trivia" to "trivia", "All filming locations" to "locations").forEach { (label, page) ->
                    PillButton(label, { browser.openUri("$IMDB/title/$id/$page") }, Icons.Leave, lit = false)
                }
            }
        }
    }
}

/** A named row of things, or nothing when there are none. */
@Composable
private fun <T> Strip(name: String, things: List<T>, tile: @Composable (T) -> Unit) {
    if (things.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(name, 20.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(things) { tile(it) } }
    }
}

@Composable
private fun Tile(name: String, url: String?, details: List<String>, badge: String? = null, onClick: () -> Unit) =
    Column(Modifier.width(116.dp), Arrangement.spacedBy(2.dp)) {
        Poster(name, url, Modifier.padding(bottom = 6.dp), badge, onClick)
        Label(name, size = 15.sp, maxLines = 2)
        details.forEach { Detail(it, size = 14.sp, maxLines = 2) }
    }

/** One person: who they are, what else the library has them in, and what they were doing around the time of [from]. */
@Composable
internal fun ActorPage(id: String, from: Title?, library: List<Title>, viewModel: AboutViewModel, about: AboutState, posterUrl: (String) -> String, onOpen: (Stop) -> Unit, onBack: () -> Unit) {
    LaunchedEffect(id) { viewModel.loadActor(id) }
    var openId by rememberSaveable { mutableStateOf<Int?>(null) }
    var wholeStory by rememberSaveable { mutableStateOf(false) }
    val actor = about.actors[id]
    val credits = about.credits[id].orEmpty()
    credits.find { it.wanted.tmdbId == openId }?.takeIf { actor != null }?.let { credit ->
        BackHandler { openId = null }
        val problem = "Seerr turned down ${credit.wanted.name}".takeIf { about.turnedDown }
        return WantedDetail(credit.wanted, problem, { viewModel.request(credit.wanted, actor!!) }) { openId = null }
    }
    LongPage(onBack) {
        if (actor == null) return@LongPage Message("Loading")
        val known = from?.let { about.titles[it.id] }
        val released = known?.released
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Art(posterUrl(id), Modifier.width(if (LocalSpace.current == Space.Roomy) 220.dp else 150.dp).aspectRatio(2f / 3f), label = actor.name)
            Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
                Heading(actor.name, if (LocalSpace.current == Space.Roomy) 42.sp else 30.sp)
                actor.life?.let { Detail(it, size = 17.sp, maxLines = 2) }
                val age = released?.let { actor.born?.ageOn(it) }
                if (age != null) Label("$age when ${from.name} came out", size = 19.sp, maxLines = 2)
                if (actor.story.isNotEmpty()) StoryText(
                    actor.story,
                    Modifier.clickable(onClickLabel = if (wholeStory) "Show less" else "Show more") { wholeStory = !wholeStory },
                    maxLines = if (wholeStory) Int.MAX_VALUE else SHORT_STORY,
                )
                actor.imdbId?.let {
                    val browser = LocalUriHandler.current
                    PillButton("IMDb", { browser.openUri("$IMDB/name/$it/") }, Icons.Leave, lit = false)
                }
            }
        }
        Strip("Also in your library", (actor.titles - from?.id).mapNotNull { owned -> library.find { it.id == owned } }) {
            Tile(it.name, posterUrl(it.id), listOfNotNull(it.year?.toString())) { onOpen(Stop(it.id)) }
        }
        if (released != null) Strip("Within a year of ${from.name}", credits.around(released, except = known.tmdbId)) { credit ->
            val owned = library.find { it.id == credit.wanted.libraryId }
            Tile(
                credit.wanted.name,
                credit.wanted.posterUrl,
                listOfNotNull(credit.wanted.year?.toString(), credit.role.ifEmpty { null }),
                credit.wanted.availability.label,
            ) { if (owned != null) onOpen(Stop(owned.id)) else openId = credit.wanted.tmdbId }
        }
    }
}

private val Actor.life: String?
    get() = listOfNotNull(
        born?.let { "Born ${it.format(Day)}" + birthplace?.let { place -> " in $place" }.orEmpty() },
        died?.let { "died ${it.format(Day)}" + born?.ageOn(it)?.let { age -> " aged $age" }.orEmpty() },
    ).joinToString(", ").ifEmpty { null }
