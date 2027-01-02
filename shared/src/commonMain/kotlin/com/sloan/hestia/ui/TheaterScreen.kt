package com.sloan.hestia.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sloan.hestia.AboutViewModel
import com.sloan.hestia.LocalState
import com.sloan.hestia.Stop
import com.sloan.hestia.TheaterState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.film
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.Room
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.gear.YouTube
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.playing
import com.sloan.hestia.requests.RequestsViewModel
import com.sloan.hestia.requests.Wanted
import com.sloan.hestia.requests.stop
import com.sloan.hestia.rated
import com.sloan.hestia.requests.stop
import com.sloan.hestia.youTube
import com.sloan.hestia.youtube.Video
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json

private val SLEEP_AFTER = 5.minutes
private val LEFT_ALONE_AFTER = 30.minutes

/** How long a touch holds a phone's screen awake before its own timer starts, enough to outlast a short video. */
private val HELD_AWAKE_FOR = 45.seconds

/** How much darker the fire is while something plays, for a dark room. */
private const val DIMMED_FOR_FILM = 0.5f

/** How high the glow stands in a room that tells neither its volume nor its lights. */
private const val STEADY_GLOW = 0.3f

internal enum class Page { Home, Movies, Shows, Anime, YouTube, Seerr, Remote, Lights }

/** What this room's dock holds: every page, or only the lights where there is nothing else. */
internal val Room.pages get() = if (tv == null) listOf(Page.Lights) else Page.entries.filter { it != Page.Lights || lights.isNotEmpty() }

/** How much room the screen gives: a phone or a tablet, both on their side. */
internal enum class Space(val margin: Dp, val gap: Dp, val bar: Dp) {
    Sideways(margin = 14.dp, gap = 8.dp, bar = 48.dp),
    Roomy(margin = 40.dp, gap = 16.dp, bar = 48.dp),
}

private val TrailSaver = Saver<List<Stop>, String>(save = { Json.encodeToString(it) }, restore = { Json.decodeFromString(it) })

/** What fills the frame: a [page], or the end of a [trail] that started on one. */
private data class Place(val page: Page?, val trail: List<Stop>)

private fun LocalState.pageOf(titleId: String?) = shelves.entries.find { (_, titles) -> titles.any { it.id == titleId } }?.key?.page

/** Returns the page a [trail] has led to: a title's shelf, or Seerr. A person stays on the page they were found on. */
private fun LocalState.pageOf(trail: List<Stop>) = trail.asReversed().firstNotNullOfOrNull { stop ->
    when (stop) {
        is Stop.Title -> pageOf(stop.id)
        is Stop.Request -> Page.Seerr
        is Stop.Actor, is Stop.Person -> null
    }
}

internal val LocalSpace = staticCompositionLocalOf { Space.Roomy }

private fun spaceFor(height: Dp) = if (height < 520.dp) Space.Sideways else Space.Roomy

/** A phone's own volume buttons. They turn the theater's volume while [turn] is set, and the phone's when it isn't. */
class VolumeButtons {
    /** Turns the volume by a number of steps, down when it is negative. */
    var turn: ((Int) -> Unit)? = null
}

/** What to do when a server no longer takes this device's sign-in. */
internal class SignInAgain(val homeAssistant: () -> Unit, val jellyfin: () -> Unit)

internal val TheaterState.volume: Int get() = ((entities[tv.speaker]?.number("volume_level") ?: 0.0) * 100).roundToInt()

/** How bright the lights of [room] are, from 0 to 1. The fire follows it where there is no volume. */
private fun TheaterState.brightnessIn(room: Room) = room.lights.map { entities[it.id].brightness() }.average().toFloat() / 100

/** The whole of a [room] on one screen. [youTube] fills its page with what to do on play. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun TheaterScreen(
    room: Room,
    goToRoom: (Room) -> Unit,
    viewModel: TheaterViewModel,
    aboutViewModel: AboutViewModel,
    requestsViewModel: RequestsViewModel,
    signIn: SignInAgain,
    volumeButtons: VolumeButtons,
    onLeftAlone: (Boolean) -> Unit,
    onHeldAwake: (Boolean) -> Unit,
    youTube: @Composable (onPlay: (Video) -> Unit) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var page by rememberSaveable(room) { mutableStateOf(room.pages.first()) }
    var trail by rememberSaveable(room, stateSaver = TrailSaver) { mutableStateOf(emptyList()) }
    var wasShowing by rememberSaveable(room) { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    var asleep by remember { mutableStateOf(false) }
    val places = rememberSaveableStateHolder()
    val onScreen = state.onScreen(viewModel).takeIf { room.tv != null }
    val showing = onScreen != null
    val volume = rememberDialState(state.volume, state.tv.maxVolume) { viewModel.turnDial(state.tv.setVolume(it)) }
    val hasVolume = room.tv != null && room.tv != Tv.LivingRoom && state.entities[state.tv.speaker]?.state == "on"

    /** Moves on or back to the end of [next]. What is left behind opens afresh the next time. */
    fun follow(next: List<Stop>) {
        trail.indices.map { trail.take(it + 1) }.filter { it != next.take(it.size) }.forEach { places.removeState(Place(null, it).toString()) }
        trail = next
    }

    fun goTo(next: Page, title: String? = null) {
        page = next
        follow(listOfNotNull(title?.let { Stop.Title(it) }))
    }

    /** Opens the page of [stop], once however fast it is tapped. */
    fun open(stop: Stop) {
        if (stop != trail.lastOrNull()) follow(trail + stop)
    }

    /** Opens [wanted] in the library when it is there, and on Seerr's page when it isn't. */
    fun open(wanted: Wanted) {
        aboutViewModel.remember(wanted)
        open(if (state.local.pageOf(wanted.libraryId) == null) wanted.stop else Stop.Title(wanted.libraryId.orEmpty()))
    }

    DisposableEffect(hasVolume, volume) {
        if (hasVolume) volumeButtons.turn = { volume.moveTo(volume.shown + it) }
        onDispose { volumeButtons.turn = null }
    }
    LaunchedEffect(room, showing) {
        if (showing && !wasShowing) goTo(Page.Remote)
        wasShowing = showing
    }
    LaunchedEffect(state.playing == null) {
        if (state.playing == null) viewModel.answerSwitch(false)
    }
    LaunchedEffect(touches, state.local.judging) {
        asleep = false
        delay(SLEEP_AFTER)
        asleep = true
    }
    LeftAlone(touches, playing = showing || state.mode == Mode.PlayStation, onLeftAlone)
    HeldAwake(touches, onHeldAwake)
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                    touches++
                }
            }
        },
    ) {
        CompositionLocalProvider(LocalSpace provides spaceFor(maxHeight), LocalMarkWatched provides viewModel::setWatched) {
            val sleep = remember { MutableTransitionState(false) }.apply { targetState = asleep }
            val hidden = sleep.isIdle && sleep.currentState
            Box(Modifier.fillMaxSize().drawWithContent { if (!hidden) drawContent() }) {
                Glow(
                    loudness = when (room.tv) {
                        null -> state.brightnessIn(room)
                        Tv.LivingRoom -> STEADY_GLOW
                        else -> state.volume.coerceAtMost(state.tv.maxVolume) / state.tv.maxVolume.toFloat()
                    },
                    shade = if (onScreen?.paused == false) DIMMED_FOR_FILM else 0f,
                    hidden,
                )
                val place = if (trail.isEmpty()) Place(page, trail) else Place(null, trail)
                val tuck = remember(place) { Tuck() }
                Frame(room, goToRoom, state, viewModel, volume, state.local.pageOf(trail) ?: page, place, tuck, onScreen, ::goTo, signIn) { shown ->
                    places.SaveableStateProvider(shown.toString()) {
                        when (shown.page) {
                            null -> StopPage(shown.trail, state.local, viewModel, aboutViewModel, { open(it) }, { open(it) }) { follow(trail.dropLast(1)) }
                            Page.Home -> HomePage(state, viewModel, ::goTo)
                            Page.Movies, Page.Shows, Page.Anime -> {
                                val shelf = Shelf.valueOf(shown.page.name)
                                TitlesPage(shelf, state.local.shelves[shelf], viewModel::posterUrl, tuck) { goTo(shown.page, it.id) }
                            }
                            Page.YouTube -> youTube { video ->
                                viewModel.play(video)
                                if (state.tv != Tv.Theater) goTo(Page.Remote)
                            }
                            Page.Seerr -> RequestsPage(requestsViewModel, state.local.rated.takeIf { viewModel.keepsScores }) { open(it) }
                            Page.Remote -> {
                                val playing = state.film?.artId
                                RemotePage(onScreen, on = state.mode != Mode.Off, viewModel, onCast = state.local.pageOf(playing)?.let { { goTo(it, playing) } })
                            }
                            Page.Lights -> LightsPage(room.lights, state.entities, viewModel::turnDial, viewModel::press)
                        }
                    }
                }
            }
            val playing = state.playing
            state.local.switch?.takeIf { playing != null }?.let { switch ->
                BackHandler { viewModel.answerSwitch(false) }
                SwitchQuestion(playing.orEmpty(), switch.to, viewModel::answerSwitch)
            }
            state.local.judging?.let { title ->
                BackHandler { viewModel.judge(null) }
                VerdictSheet(title.name, state.local.verdicts[title.stop]?.score, { viewModel.keepVerdict(title, it) }) { viewModel.judge(null) }
            }
            AnimatedVisibility(sleep, enter = fadeIn(tween(900)), exit = fadeOut()) {
                Box(Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
                    SleepScreen(
                        onScreen,
                        playing = room == Room.Theater && state.mode == Mode.PlayStation,
                        state.local.shelves.values.flatten(),
                        viewModel::posterUrl,
                    )
                }
            }
        }
    }
}

/** Tells [onLeftAlone] when nobody has touched the app for half an hour and nothing is [playing], and when that ends. */
@Composable
internal fun LeftAlone(touches: Int, playing: Boolean, onLeftAlone: (Boolean) -> Unit) = LaunchedEffect(touches, playing) {
    onLeftAlone(false)
    if (playing) return@LaunchedEffect
    delay(LEFT_ALONE_AFTER)
    onLeftAlone(true)
}

/** Tells [onHeldAwake] to hold the screen awake at each touch, and to let go once nobody has touched the app for a while. */
@Composable
internal fun HeldAwake(touches: Int, onHeldAwake: (Boolean) -> Unit) = LaunchedEffect(touches) {
    onHeldAwake(true)
    delay(HELD_AWAKE_FOR)
    onHeldAwake(false)
}

/** What stays around every [place], which belongs to a [page]: the bar above with whatever needs saying in it, and the dock below. */
@Composable
private fun Frame(
    room: Room,
    goToRoom: (Room) -> Unit,
    state: TheaterState,
    viewModel: TheaterViewModel,
    volume: DialState,
    page: Page,
    place: Place,
    tuck: Tuck,
    onScreen: OnScreen?,
    goTo: (Page) -> Unit,
    signIn: SignInAgain,
    content: @Composable (Place) -> Unit,
) {
    val space = LocalSpace.current
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val notice = state.notice(viewModel::dismissProblem, signIn)
    LaunchedEffect(notice?.text) { if (notice != null) tuck.away = false }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = space.margin, vertical = space.gap)) {
        if (!typing || space != Space.Sideways) {
            Tucked(tuck, space.gap) { TopBar(room, goToRoom, state, viewModel, volume, onScreen.takeIf { page != Page.Remote }, notice) { goTo(Page.Remote) } }
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(space.gap)) {
            Crossfade(place, Modifier.weight(1f), tween(180), label = "page", content = content)
            if (room.tv != null && state.local.busyWith == null && state.youTube is YouTube.WhoIsWatching) WhoIsWatching(viewModel::press)
            if (!typing && room.pages.size > 1) Dock(room.pages, page) { goTo(it) }
        }
    }
}
