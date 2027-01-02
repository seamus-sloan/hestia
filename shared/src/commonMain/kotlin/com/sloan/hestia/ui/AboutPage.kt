@file:OptIn(ExperimentalLayoutApi::class)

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.AboutState
import com.sloan.hestia.Stop
import com.sloan.hestia.library.About
import com.sloan.hestia.library.Actor
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.ageOn
import com.sloan.hestia.library.ages
import com.sloan.hestia.requests.Ratings
import com.sloan.hestia.requests.Wanted
import com.sloan.hestia.requests.around
import com.sloan.hestia.requests.moviesToGet
import com.sloan.hestia.requests.stop
import com.sloan.hestia.scoreText
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.todayIn

private const val IMDB = "https://www.imdb.com"
private const val SHORT_STORY = 5

private val Day = LocalDate.Format {
    monthName(MonthNames.ENGLISH_FULL)
    char(' ')
    day(padding = Padding.NONE)
    chars(", ")
    year()
}

/**
 * What the household gave it, when it has, and what the critics and the audience thought. Each of theirs opens the page
 * it comes from, and [onOurs] changes [ours].
 */
@Composable
internal fun Scores(ratings: Ratings, imdbId: String?, rest: Color = Hearth.Well, ours: Double? = null, onOurs: () -> Unit = {}) {
    val browser = LocalUriHandler.current
    @Composable fun Pill(label: String, onClick: () -> Unit, content: @Composable () -> Unit) =
        Pressable(onClick, Modifier.height(48.dp), rest = rest, label = label) {
            Row(Modifier.padding(horizontal = 18.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { content() }
        }
    @Composable fun Score(from: String, score: String, url: String?) = Pill("Open $from", { url?.let(browser::openUri) }) {
        Detail(from)
        Label(score)
    }
    if (ratings == Ratings() && ours == null) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ours?.let {
            Pill("Change our score", onOurs) {
                Icon(Icons.StarFull, null, Modifier.size(18.dp), Hearth.Highlight)
                Detail("Ours")
                Label(scoreText(it))
            }
        }
        ratings.imdb?.let { Score("IMDb", it.toString(), imdbId?.let { "$IMDB/title/$it" }) }
        ratings.tmdb?.let { Score("TMDB", scoreText(it), ratings.tmdbUrl) }
        ratings.critics?.let { Score("Rotten Tomatoes", "$it%", ratings.tomatoesUrl) }
        ratings.audience?.let { Score("Audience", "$it%", ratings.tomatoesUrl) }
    }
}

/** Who directed the movie or created the show, where anyone is named. */
@Composable
internal fun Makers(stop: Stop, about: AboutState) {
    val details = about.details[stop] ?: return
    if (details.makers.isEmpty()) return
    Detail("${if (details.wanted.isSeries) "Created" else "Directed"} by ${details.makers.joinToString(", ")}", size = 17.sp, maxLines = 2)
}

/** Who is in a title, what is [similar], and how it was made. Leaves out whatever isn't known. */
@Composable
internal fun AboutTitle(stop: Stop, about: AboutState, onOpen: (Stop) -> Unit, episode: Stop? = null, similar: @Composable () -> Unit) {
    val known = about.titles[stop] ?: return
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        if (about.details[stop]?.wanted?.isSeries == true && stop is Stop.Title) Makers(stop, about)
        about.titles[episode]?.let { Cast("In this episode", it, about, onOpen) }
        Cast("Cast", known, about, onOpen)
        similar()
        MakingOf(about.places[stop].orEmpty(), known.imdbId)
    }
}

/** Titles from the [library] like the one at [stop]. */
@Composable
internal fun Similar(stop: Stop, about: AboutState, library: List<Title>, posterUrl: (String) -> String, onOpen: (Stop) -> Unit) =
    Strip("More like this", about.titles[stop]?.similar.orEmpty().mapNotNull { id -> library.find { it.id == id } }) { TitleTile(it, posterUrl, onOpen) }

@Composable
private fun Cast(name: String, title: About, about: AboutState, onOpen: (Stop) -> Unit) = Strip(name, title.cast) { member ->
    val age = member.age ?: title.released?.let { about.actors[member.stop]?.born?.ageOn(it) }
    Tile(member.name, listOfNotNull(member.role.ifEmpty { null }, age?.let { "$it at release" })) {
        Poster(member.name, member.photoUrl, it) { onOpen(member.stop) }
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
internal fun <T> Strip(name: String, things: List<T>, tile: @Composable (T) -> Unit) {
    if (things.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(name, 20.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(things) { tile(it) } }
    }
}

/** A [poster] over a name and its [details]. */
@Composable
private fun Tile(name: String, details: List<String>, poster: @Composable (Modifier) -> Unit) =
    Column(Modifier.width(116.dp), Arrangement.spacedBy(2.dp)) {
        poster(Modifier.padding(bottom = 6.dp))
        Label(name, size = 15.sp, maxLines = 2)
        details.forEach { Detail(it, size = 14.sp, maxLines = 2) }
    }

@Composable
private fun TitleTile(title: Title, posterUrl: (String) -> String, onOpen: (Stop) -> Unit) =
    Tile(title.name, listOfNotNull(title.year?.toString())) { TitlePoster(title, posterUrl(title.id), it) { onOpen(Stop.Title(title.id)) } }

/** A title that the library may not have, and the [role] someone has in it. */
@Composable
internal fun WantedTile(wanted: Wanted, role: String = "", onWanted: (Wanted) -> Unit) =
    Tile(wanted.name, listOfNotNull(wanted.year?.toString(), role.ifEmpty { null })) {
        Poster(wanted.name, wanted.posterUrl, it, wanted.availability.label) { onWanted(wanted) }
    }

/**
 * One person: who they are, what else the library has them in, what they were doing around the time of the title at
 * [from], and the movies that [onWanted] can request.
 */
@Composable
internal fun ActorPage(
    stop: Stop,
    from: Stop?,
    library: List<Title>,
    about: AboutState,
    posterUrl: (String) -> String,
    onOpen: (Stop) -> Unit,
    onWanted: (Wanted) -> Unit,
    onBack: () -> Unit,
) {
    var wholeStory by rememberSaveable { mutableStateOf(false) }
    val actor = about.actors[stop]
    val credits = about.credits[stop].orEmpty()
    LongPage(onBack) {
        if (actor == null) return@LongPage Message("Loading")
        val known = about.titles[from]
        val released = known?.released
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Art(actor.photoUrl, Modifier.width(if (LocalSpace.current == Space.Roomy) 220.dp else 150.dp).aspectRatio(2f / 3f), label = actor.name)
            Column(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
                Heading(actor.name, if (LocalSpace.current == Space.Roomy) 42.sp else 30.sp)
                actor.life?.let { Detail(it, size = 17.sp, maxLines = 2) }
                val today = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())
                actor.ages(today, released)?.let { Label(it, size = 19.sp) }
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
        val owned = (actor.titles + credits.mapNotNull { it.wanted.libraryId }).distinct().filter { Stop.Title(it) != from }
        Strip("Also in your library", owned.mapNotNull { id -> library.find { it.id == id } }) { TitleTile(it, posterUrl, onOpen) }
        val name = (from as? Stop.Title)?.let { stop -> library.find { it.id == stop.id }?.name } ?: about.wanted[from]?.name
        if (released != null && name != null) Strip("Within a year of $name", credits.around(released, except = known.tmdbId)) {
            WantedTile(it.wanted, it.role, onWanted)
        }
        Strip("Movies you don't have", credits.moviesToGet().filter { it.wanted.stop != from }) { WantedTile(it.wanted, it.role, onWanted) }
    }
}

private val Actor.life: String?
    get() = listOfNotNull(
        born?.let { "Born ${it.format(Day)}" + birthplace?.let { place -> " in $place" }.orEmpty() },
        died?.let { "died ${it.format(Day)}" + born?.ageOn(it)?.let { age -> " aged $age" }.orEmpty() },
    ).joinToString(", ").ifEmpty { null }
