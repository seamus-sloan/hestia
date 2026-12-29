package com.sloan.hestia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sloan.hestia.library.About
import com.sloan.hestia.library.Actor
import com.sloan.hestia.library.FilmingPlaces
import com.sloan.hestia.library.JellyfinClient
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.Credit
import com.sloan.hestia.requests.Ratings
import com.sloan.hestia.requests.SeerrClient
import com.sloan.hestia.requests.Wanted
import com.sloan.hestia.requests.WantedDetails
import com.sloan.hestia.requests.stop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException

/** Everything looked up so far. What no source knew yet is missing. */
data class AboutState(
    val titles: Map<Stop, About> = emptyMap(),
    val wanted: Map<Stop, Wanted> = emptyMap(),
    /** What Seerr knows about titles, whether or not the library has them. */
    val details: Map<Stop, WantedDetails> = emptyMap(),
    val ratings: Map<Stop, Ratings> = emptyMap(),
    val places: Map<Stop, List<String>> = emptyMap(),
    /** What goes well with a title the library may not have. */
    val alike: Map<Stop, List<Wanted>> = emptyMap(),
    val actors: Map<Stop, Actor> = emptyMap(),
    val credits: Map<Stop, List<Credit>> = emptyMap(),
    /** Seerr turned down the last request. */
    val turnedDown: Boolean = false,
)

/** Looks up titles and their cast. Each source fills in its part, and one that can't be reached is asked again the next time. */
class AboutViewModel(private val jellyfin: JellyfinClient, private val seerr: SeerrClient, private val places: FilmingPlaces) : ViewModel() {
    private val _state = MutableStateFlow(AboutState())
    val state: StateFlow<AboutState> = _state.asStateFlow()

    fun loadTitle(stop: Stop.Title, isSeries: Boolean) = lookUp {
        val about = state.value.titles[stop] ?: jellyfin.about(stop.id).also { found -> _state.update { it.copy(titles = it.titles + (stop to found)) } }
        about.tmdbId?.let { tmdbId ->
            if (stop !in state.value.details) lookUp {
                val found = seerr.details(tmdbId, isSeries)
                _state.update { it.copy(details = it.details + (stop to found)) }
            }
        }
        loadReception(stop, about, isSeries)
    }

    /** Looks up only the cast of an episode, guests included. */
    fun loadEpisode(stop: Stop.Title) = lookUp {
        if (stop !in state.value.titles) {
            val found = jellyfin.about(stop.id)
            _state.update { it.copy(titles = it.titles + (stop to found)) }
        }
    }

    /** Remembers [wanted], so that its page has something to show at once. */
    fun remember(wanted: Wanted) = _state.update { it.copy(wanted = it.wanted + (wanted.stop to wanted), turnedDown = false) }

    /** Looks up a title the library may not have. How far a request is gets asked every time. */
    fun loadRequest(stop: Stop.Request) = lookUp {
        val found = seerr.details(stop.tmdbId, stop.isSeries)
        _state.update {
            it.copy(
                titles = it.titles + (stop to found.about),
                wanted = it.wanted + (stop to found.wanted),
                details = it.details + (stop to found),
            )
        }
        loadReception(stop, found.about, stop.isSeries)
        if (stop !in state.value.alike) lookUp {
            val alike = seerr.alike(stop.tmdbId, stop.isSeries)
            _state.update { it.copy(alike = it.alike + (stop to alike)) }
        }
        found.about.cast.forEach { member -> lookUp { actor(member.stop) } }
    }

    /** Looks up someone. Their parts are asked for every time, because what is in the library or requested changes. */
    fun loadActor(stop: Stop) = lookUp {
        actor(stop)?.tmdbId?.let { tmdbId ->
            val found = seerr.credits(tmdbId)
            _state.update { it.copy(credits = it.credits + (stop to found)) }
        }
    }

    fun request(wanted: Wanted) {
        _state.update { it.copy(turnedDown = false) }
        viewModelScope.launch {
            try {
                seerr.request(wanted)
                _state.update { it.copy(wanted = it.wanted + (wanted.stop to wanted.copy(availability = Availability.Requested))) }
            } catch (_: IOException) {
                _state.update { it.copy(turnedDown = true) }
            }
        }
    }

    private fun loadReception(stop: Stop, about: About, isSeries: Boolean) {
        about.tmdbId?.takeIf { stop !in state.value.ratings }?.let { tmdbId ->
            lookUp {
                val found = seerr.ratings(tmdbId, isSeries)
                _state.update { it.copy(ratings = it.ratings + (stop to found)) }
            }
        }
        about.imdbId?.takeIf { stop !in state.value.places }?.let { imdbId ->
            lookUp {
                val found = places.of(imdbId)
                _state.update { it.copy(places = it.places + (stop to found)) }
            }
        }
    }

    private suspend fun actor(stop: Stop): Actor? {
        val found = state.value.actors[stop] ?: when (stop) {
            is Stop.Actor -> jellyfin.actor(stop.id)
            is Stop.Person -> seerr.actor(stop.tmdbId)
            is Stop.Title, is Stop.Request -> return null
        }
        _state.update { it.copy(actors = it.actors + (stop to found)) }
        return found
    }

    private fun lookUp(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
            } catch (_: SerializationException) {
            }
        }
    }
}
