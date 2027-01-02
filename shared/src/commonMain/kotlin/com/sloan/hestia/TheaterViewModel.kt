package com.sloan.hestia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.HouseLights
import com.sloan.hestia.gear.Key
import com.sloan.hestia.gear.Link
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.PROJECTOR_CAST
import com.sloan.hestia.gear.Brightness
import com.sloan.hestia.gear.Picture
import com.sloan.hestia.gear.PictureMode
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.gear.TvPicture
import com.sloan.hestia.gear.YouTube
import com.sloan.hestia.gear.followDial
import com.sloan.hestia.gear.gap
import com.sloan.hestia.gear.setProjectorPicture
import com.sloan.hestia.gear.switchPicture
import com.sloan.hestia.gear.toBrightness
import com.sloan.hestia.gear.toPicture
import com.sloan.hestia.gear.toYouTube
import com.sloan.hestia.library.Episode
import com.sloan.hestia.library.Jumps
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.library.Player
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.library.Title
import com.sloan.hestia.requests.TmdbClient
import com.sloan.hestia.requests.Wanted
import com.sloan.hestia.requests.stop
import com.sloan.hestia.library.UpNext
import com.sloan.hestia.youtube.Video
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

private val PLAYER_CHECK_INTERVAL = 3.seconds
private val PICTURE_CHECK_INTERVAL = 10.seconds
private val LIBRARY_RETRY_INTERVAL = 10.seconds
private val LIBRARY_REFRESH_INTERVAL = 10.minutes

/** How much of a movie counts as all of it when nobody knows where its credits start. */
private const val WATCHED_PART = 0.9

/** Everything a room's screen shows. */
data class TheaterState(
    val link: Link = Link.Connecting,
    val entities: Map<String, Entity> = emptyMap(),
    val local: LocalState = LocalState(),
    val tv: Tv = Tv.Theater,
)

/** Returns the name of the film or video on screen, or null when there is none. */
val TheaterState.playing: String?
    get() = film?.title ?: (youTube as? YouTube.Video)?.title

/** What Jellyfin is playing here. It goes on listing a film for minutes after the living room's TV has left it. */
val TheaterState.film: NowPlaying?
    get() = local.player?.nowPlaying?.takeIf { tv != Tv.LivingRoom || entities[tv.speaker]?.text("app_name") == App.Jellyfin.name }

/** What YouTube is doing in the theater. Other screens don't tell. */
val TheaterState.youTube: YouTube? get() = if (tv == Tv.Theater) entities[PROJECTOR_CAST]?.toYouTube() else null

/** Returns the picture mode of the room's screen, or null while it is off or doesn't tell. */
val TheaterState.picture: Picture?
    get() = when (tv) {
        Tv.Theater -> entities[Env.PROJECTOR_PICTURE]?.toPicture()
        Tv.Bedroom -> local.picture?.let { mode -> Picture(mode.name, PictureMode.entries.map { it.name }) }
        Tv.LivingRoom -> null
    }

/** Returns how bright the projector is, or null while it is off, doesn't tell, or the room has another screen. */
val TheaterState.brightness: Brightness?
    get() = if (tv == Tv.Theater) entities[Env.PROJECTOR_BRIGHTNESS]?.toBrightness() else null

/** Every score, the best first. A title the library has opens there. */
val LocalState.rated: List<Verdict>
    get() {
        val owned = shelves.values.flatten().associateBy { it.tmdb }
        return verdicts.values.sortedByDescending { it.score }.map { verdict ->
            owned[verdict.wanted.stop]?.let { verdict.copy(wanted = verdict.wanted.copy(libraryId = it.id)) } ?: verdict
        }
    }

/** What a tap would replace what's playing with, if whoever tapped means it. [to] is null when it would turn off. */
class Switch(val to: String?, val start: () -> Unit)

/** What this device knows that Home Assistant doesn't. */
data class LocalState(
    val shelves: Map<Shelf, List<Title>> = emptyMap(),
    val upNext: List<UpNext> = emptyList(),
    val episodes: Map<String, List<Episode>> = emptyMap(),
    val player: Player? = null,
    /** What follows the episode the player is on. */
    val nextEpisode: Episode? = null,
    /** Where the credits of what's playing start, when that is known and no episode follows. */
    val creditsAt: Duration? = null,
    /** The last video this device started, for its artwork. */
    val startedVideo: Video? = null,
    /** The bedroom TV's picture mode, which Home Assistant doesn't know. */
    val picture: PictureMode? = null,
    val switch: Switch? = null,
    /** What the household gave each title it has scored. */
    val verdicts: Map<Stop.Request, Verdict> = emptyMap(),
    /** The title to give a score to now. */
    val judging: Wanted? = null,
    val busyWith: String? = null,
    val problem: String? = null,
    /** Jellyfin no longer takes this device's sign-in. */
    val signedOut: Boolean = false,
)

class TheaterViewModel(private val services: Services) : ViewModel() {
    private val local = MutableStateFlow(LocalState())
    private val dials = mutableMapOf<String?, Channel<ServiceCall>>()
    private val jumps = Jumps(services.jellyfin)
    private val watch = FilmWatch()
    private val lights = HouseLights(services.home)
    private val libraryChanges = MutableStateFlow(0)
    private var task: Job? = null

    val state: StateFlow<TheaterState> =
        combine(services.home.link, services.home.entities, local) { link, entities, local -> TheaterState(link, entities, local, services.tv) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, TheaterState(tv = services.tv))

    init {
        services.home.start(viewModelScope)
        Shelf.entries.forEach { shelf ->
            keepFresh {
                val titles = services.jellyfin.titles(shelf)
                local.update { it.copy(shelves = it.shelves + (shelf to titles)) }
            }
        }
        keepFresh {
            val upNext = services.jellyfin.upNext()
            local.update { it.copy(upNext = upNext) }
        }
        services.scores?.let { viewModelScope.launch { followVerdicts(it) } }
        viewModelScope.launch { followPlayer() }
        viewModelScope.launch { followEpisode() }
        services.picture?.let { viewModelScope.launch { followPicture(it) } }
        viewModelScope.launch { jumps.follow { attempt(it) } }
    }

    fun posterUrl(itemId: String) = services.jellyfin.posterUrl(itemId)
    fun backdropUrl(itemId: String) = services.jellyfin.backdropUrl(itemId)

    fun switchTo(mode: Mode) = when (mode) {
        Mode.Movie if services.tv != Tv.Theater -> runTask("Turning the TV on") { services.stage.switchTo(mode) }
        Mode.Movie -> askFirst("the home screen") { runTask("Getting the projector ready") { services.stage.switchTo(mode) } }
        Mode.PlayStation -> askFirst("PlayStation") { runTask("Switching to PlayStation") { services.stage.switchTo(mode) } }
        Mode.Off -> runTask("Turning everything off") { services.stage.switchTo(mode) }
    }

    /** Turns the room's screen off and leaves its lights. Asks first when that would end what's playing. */
    fun turnScreenOff() = askFirst(to = null) { runTask("Turning it off") { services.stage.turnScreenOff() } }

    fun play(movie: Title) = start(movie.name) { services.stage.play(movie.id, movie.resumeAt) }

    fun play(series: Title, episode: Episode) =
        start("${series.name} ${episode.label}") { services.stage.play(episode.id, episode.resumeAt) }

    fun play(upNext: UpNext) = start(upNext.name) { services.stage.play(upNext.itemId, upNext.resumeAt) }

    fun play(video: Video) = start(video.title) {
        local.update { it.copy(startedVideo = video) }
        services.stage.watch(video.address)
    }

    fun playTrailer(name: String, address: String) = start("the trailer for $name") { services.stage.watch(address) }

    private fun start(name: String, block: suspend () -> Unit) = askFirst(name) { runTask("Starting $name", block) }

    /** Runs [start] at once, or asks first when it would end what's playing. */
    private fun askFirst(to: String?, start: () -> Unit) =
        if (state.value.playing == null) start() else local.update { it.copy(switch = Switch(to, start)) }

    /** Answers the question a tap raised while something was playing. */
    fun answerSwitch(yes: Boolean) {
        val switch = local.getAndUpdate { it.copy(switch = null) }.switch
        if (yes) switch?.start?.invoke()
    }

    /** Takes [item] off the list of things to carry on with until it is watched again. */
    fun remove(item: UpNext) {
        local.update { it.copy(upNext = it.upNext - item) }
        viewModelScope.launch {
            attempt { services.jellyfin.removeUpNext(item) }
            libraryChanges.update { it + 1 }
        }
    }

    fun loadEpisodes(series: Title) {
        viewModelScope.launch { attempt { refreshEpisodes(series.id) } }
    }

    private suspend fun refreshEpisodes(seriesId: String) {
        val episodes = services.jellyfin.episodes(seriesId)
        local.update { it.copy(episodes = it.episodes + (seriesId to episodes)) }
    }

    /** Whether the app was built with somewhere to keep scores. */
    val keepsScores get() = services.scores != null

    /** Asks for the score of [title], or stops asking when it is null. */
    fun judge(title: Wanted?) = local.update { it.copy(judging = title) }

    /** Asks for the score of [title] from the library, when TMDB knows it. */
    fun judge(title: Title) = judge(title.toWanted(posterUrl(title.id)))

    fun keepVerdict(title: Wanted, score: Double) {
        val scores = services.scores ?: return
        viewModelScope.launch {
            attempt {
                try {
                    scores.keep(title.stop, score)
                } catch (_: IOException) {
                    throw GearException("TMDB didn't keep the score")
                }
                local.update { it.copy(verdicts = it.verdicts + (title.stop to Verdict(title, score)), judging = null) }
            }
        }
    }

    /**
     * Reads the scores now, whenever something finishes playing, and every so often. One just given stays until TMDB lists it.
     * shortcut: a score removed on TMDB's site stays until the app restarts, track recent writes to replace the rest
     */
    private suspend fun followVerdicts(scores: TmdbClient) {
        while (true) {
            val seen = libraryChanges.value
            try {
                val kept = scores.verdicts().associateBy { it.wanted.stop }
                local.update { it.copy(verdicts = it.verdicts + kept) }
            } catch (_: IOException) {
            }
            withTimeoutOrNull(LIBRARY_REFRESH_INTERVAL) { libraryChanges.first { it != seen } }
        }
    }

    /** Asks for a score when [film] was a movie watched to its end that has none yet. */
    private fun askAbout(film: NowPlaying) {
        val now = local.value
        val movie = now.shelves.values.flatten().find { it.id == film.itemId && !it.isSeries } ?: return
        val watched = film.position >= (now.creditsAt ?: (film.length * WATCHED_PART))
        val title = movie.toWanted(posterUrl(movie.id)) ?: return
        if (watched && keepsScores && title.stop !in now.verdicts) judge(title)
    }

    /** Marks a movie, a series or an episode as [watched] for this user, or as not. */
    fun setWatched(id: String, watched: Boolean) {
        viewModelScope.launch {
            attempt {
                services.jellyfin.setWatched(id, watched)
                libraryChanges.update { it + 1 }
                local.value.episodes.filter { (series, episodes) -> series == id || episodes.any { it.id == id } }.keys.forEach { refreshEpisodes(it) }
            }
        }
    }

    /** Presses [key] on the room's remote. Going home also calls off whatever is still starting, so it doesn't open again. */
    fun press(key: Key) {
        if (key == Key.Home) {
            task?.cancel()
            local.update { it.copy(busyWith = null) }
        }
        press(services.tv.press(key))
    }

    /** Puts the room's screen in picture [mode], one of the choices it offers. */
    fun setPicture(mode: String) {
        val tv = services.picture
        viewModelScope.launch {
            attempt {
                if (tv == null) {
                    val shown = services.home.entities.map { it[Env.PROJECTOR_PICTURE]?.state }
                    switchPicture(mode, shown) { services.home.call(setProjectorPicture(mode)) }
                } else {
                    val picture = PictureMode.valueOf(mode)
                    tv.switchTo(picture)
                    local.update { it.copy(picture = picture) }
                }
            }
        }
    }

    fun open(app: App) = runTask("Opening ${app.name}") { services.stage.open(app) }

    fun press(call: ServiceCall) {
        viewModelScope.launch { attempt { services.home.call(call) } }
    }

    /** Sends [call] while a dial moves, skipping values that newer ones have replaced. */
    fun turnDial(call: ServiceCall) {
        dials.getOrPut(call.entityId) { newDial(call.gap) }.trySend(call)
    }

    private fun newDial(gap: Duration) = Channel<ServiceCall>(Channel.CONFLATED).also { turns ->
        viewModelScope.launch { followDial(turns, gap) { turn -> attempt { services.home.call(turn) } } }
    }

    fun togglePause() {
        if (!jumps.togglePause()) withPlayer { services.jellyfin.togglePause(it) }
    }

    fun playNext(episode: Episode) =
        if (services.tv == Tv.LivingRoom) runTask("Starting ${episode.label}") { services.stage.play(episode.id, episode.resumeAt) }
        else withPlayer { services.jellyfin.play(it, episode.id, episode.resumeAt) }

    fun stop() = withPlayer { services.jellyfin.stop(it) }

    fun seek(position: Duration) {
        jumps.jumpTo(position)
    }

    fun showCaptions(index: Int?) = withPlayer { services.jellyfin.showCaptions(it, index) }

    fun playSoundtrack(index: Int) = withPlayer { services.jellyfin.playSoundtrack(it, index) }

    fun dismissProblem() = local.update { it.copy(problem = null) }

    private fun withPlayer(action: suspend (Player) -> Unit) {
        val player = local.value.player ?: return
        viewModelScope.launch {
            attempt {
                action(player)
                val now = services.jellyfin.projector()
                local.update { it.copy(player = now) }
            }
        }
    }

    private fun runTask(description: String, block: suspend () -> Unit) {
        task?.cancel()
        task = viewModelScope.launch {
            local.update { it.copy(busyWith = description, problem = null) }
            attempt(block)
            local.update { it.copy(busyWith = null) }
        }
    }

    /** Runs [block] and returns whether it worked, showing what went wrong if not. */
    private suspend fun attempt(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: GearException) {
        local.update { it.copy(problem = e.message) }
        false
    } catch (e: IOException) {
        val signedOut = (e as? StatusException)?.status == 401
        local.update { if (signedOut) it.copy(signedOut = true) else it.copy(problem = "Jellyfin can't be reached") }
        false
    }

    /** Runs [load] now, whenever something finishes playing, and every so often in between. */
    private fun keepFresh(load: suspend () -> Unit) = viewModelScope.launch {
        while (true) {
            val seen = libraryChanges.value
            val wait = if (attempt(load)) LIBRARY_REFRESH_INTERVAL else LIBRARY_RETRY_INTERVAL
            withTimeoutOrNull(wait) { libraryChanges.first { it != seen } }
        }
    }

    private suspend fun followPicture(tv: TvPicture) {
        while (true) {
            val mode = tv.mode()
            local.update { it.copy(picture = mode) }
            delay(PICTURE_CHECK_INTERVAL)
        }
    }

    private suspend fun followEpisode() =
        local.map { it.player?.nowPlaying }.distinctUntilChangedBy { it?.itemId }.collectLatest { playing ->
            local.update { it.copy(nextEpisode = null, creditsAt = null) }
            if (playing == null) return@collectLatest
            while (!attempt { lookAhead(playing) }) delay(LIBRARY_RETRY_INTERVAL)
        }

    private suspend fun lookAhead(playing: NowPlaying) {
        val next = services.jellyfin.episodeAfter(playing)
        local.update { it.copy(nextEpisode = next) }
        if (next != null) return
        val creditsAt = services.jellyfin.creditsAt(playing.itemId)
        local.update { it.copy(creditsAt = creditsAt) }
    }

    /** Does what a movie theater does when a film starts or ends. */
    private fun follow(cue: Cue?) {
        if (cue is Cue.End) askAbout(cue.film)
        if (cue == null || services.tv != Tv.Theater) return
        viewModelScope.launch {
            attempt {
                when (cue) {
                    Cue.Start -> lights.dim(Clock.System.now())
                    is Cue.End -> lights.raise()
                }
            }
        }
    }

    private suspend fun followPlayer() {
        while (true) {
            val player = try {
                services.jellyfin.projector().also { follow(watch.see(it?.nowPlaying, local.value.creditsAt, Clock.System.now())) }
            } catch (_: IOException) {
                local.value.player
            }
            if (!jumps.underWay) {
                val finished = local.value.player?.nowPlaying?.itemId
                local.update { it.copy(player = player) }
                if (finished != null && finished != player?.nowPlaying?.itemId) libraryChanges.update { it + 1 }
            }
            delay(PLAYER_CHECK_INTERVAL)
        }
    }
}
