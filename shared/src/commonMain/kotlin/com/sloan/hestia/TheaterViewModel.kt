package com.sloan.hestia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.GearException
import com.sloan.hestia.gear.Link
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.followDial
import com.sloan.hestia.gear.gap
import com.sloan.hestia.gear.pressKey
import com.sloan.hestia.library.Episode
import com.sloan.hestia.library.Jumps
import com.sloan.hestia.library.Player
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.UpNext
import com.sloan.hestia.youtube.Video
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

private val PLAYER_CHECK_INTERVAL = 3.seconds
private val LIBRARY_RETRY_INTERVAL = 10.seconds
private val LIBRARY_REFRESH_INTERVAL = 10.minutes

/** Everything the theater screen shows. */
data class TheaterState(
    val link: Link = Link.Connecting,
    val entities: Map<String, Entity> = emptyMap(),
    val local: LocalState = LocalState(),
)

/** What this device knows that Home Assistant doesn't. */
data class LocalState(
    val shelves: Map<Shelf, List<Title>> = emptyMap(),
    val upNext: List<UpNext> = emptyList(),
    val episodes: Map<String, List<Episode>> = emptyMap(),
    val player: Player? = null,
    /** What follows the episode the player is on. */
    val nextEpisode: Episode? = null,
    /** The last video this device started, for its artwork. */
    val startedVideo: Video? = null,
    val busyWith: String? = null,
    val problem: String? = null,
    /** Jellyfin no longer takes this device's sign-in. */
    val signedOut: Boolean = false,
)

class TheaterViewModel(private val services: Services) : ViewModel() {
    private val local = MutableStateFlow(LocalState())
    private val dials = mutableMapOf<String, Channel<ServiceCall>>()
    private val jumps = Jumps(services.jellyfin)
    private val libraryChanges = MutableStateFlow(0)
    private var task: Job? = null

    val state: StateFlow<TheaterState> =
        combine(services.home.link, services.home.entities, local, ::TheaterState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, TheaterState())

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
        viewModelScope.launch { followPlayer() }
        viewModelScope.launch { followEpisode() }
        viewModelScope.launch { jumps.follow { attempt(it) } }
    }

    fun posterUrl(itemId: String) = services.jellyfin.posterUrl(itemId)
    fun backdropUrl(itemId: String) = services.jellyfin.backdropUrl(itemId)

    fun switchTo(mode: Mode) = runTask(
        when (mode) {
            Mode.Movie -> "Getting the projector ready"
            Mode.PlayStation -> "Switching to PlayStation"
            Mode.Off -> "Turning everything off"
        },
    ) { services.theater.switchTo(mode) }

    fun play(movie: Title) = runTask("Starting ${movie.name}") { services.theater.play(movie.id, movie.resumeAt) }

    fun play(series: Title, episode: Episode) =
        runTask("Starting ${series.name} ${episode.label}") { services.theater.play(episode.id, episode.resumeAt) }

    fun play(upNext: UpNext) =
        runTask("Starting ${upNext.name}") { services.theater.play(upNext.itemId, upNext.resumeAt) }

    fun play(video: Video) {
        local.update { it.copy(startedVideo = video) }
        runTask("Starting ${video.title}") { services.theater.watch(video.address) }
    }

    fun playTrailer(name: String, address: String) =
        runTask("Starting the trailer for $name") { services.theater.watch(address) }

    fun loadEpisodes(series: Title) {
        viewModelScope.launch {
            attempt {
                val episodes = services.jellyfin.episodes(series.id)
                local.update { it.copy(episodes = it.episodes + (series.id to episodes)) }
            }
        }
    }

    /** Sends [call]. Going home also calls off whatever is still starting, so it doesn't open again. */
    fun press(call: ServiceCall) {
        if (call == pressKey("HOME")) {
            task?.cancel()
            local.update { it.copy(busyWith = null) }
        }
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

    fun playNext(episode: Episode) = withPlayer { services.jellyfin.play(it, episode.id, episode.resumeAt) }

    fun stop() = withPlayer { services.jellyfin.stop(it) }

    fun seek(position: Duration) {
        jumps.jumpTo(position)
    }

    fun showCaptions(index: Int?) = withPlayer { services.jellyfin.showCaptions(it, index) }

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

    private suspend fun followEpisode() =
        local.map { it.player?.nowPlaying }.distinctUntilChangedBy { it?.itemId }.collectLatest { playing ->
            local.update { it.copy(nextEpisode = null) }
            if (playing == null) return@collectLatest
            while (!attempt { services.jellyfin.episodeAfter(playing).let { next -> local.update { it.copy(nextEpisode = next) } } }) {
                delay(LIBRARY_RETRY_INTERVAL)
            }
        }

    private suspend fun followPlayer() {
        while (true) {
            val player = try {
                services.jellyfin.projector()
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
