package com.sloan.hestia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sloan.hestia.library.About
import com.sloan.hestia.library.Actor
import com.sloan.hestia.library.FilmingPlaces
import com.sloan.hestia.library.JellyfinClient
import com.sloan.hestia.requests.Credit
import com.sloan.hestia.requests.Ratings
import com.sloan.hestia.requests.SeerrClient
import com.sloan.hestia.requests.Wanted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException

/** Everything looked up so far, by the Jellyfin id of the title or the actor. What no source knew yet is missing. */
data class AboutState(
    val titles: Map<String, About> = emptyMap(),
    val ratings: Map<String, Ratings> = emptyMap(),
    val makers: Map<String, List<String>> = emptyMap(),
    val places: Map<String, List<String>> = emptyMap(),
    val actors: Map<String, Actor> = emptyMap(),
    val credits: Map<String, List<Credit>> = emptyMap(),
    /** Seerr turned down the last request. */
    val turnedDown: Boolean = false,
)

/** Looks up titles and their cast. Each source fills in its part, and one that can't be reached is asked again the next time. */
class AboutViewModel(private val jellyfin: JellyfinClient, private val seerr: SeerrClient, private val places: FilmingPlaces) : ViewModel() {
    private val _state = MutableStateFlow(AboutState())
    val state: StateFlow<AboutState> = _state.asStateFlow()

    fun loadTitle(id: String, isSeries: Boolean) = lookUp {
        val about = state.value.titles[id] ?: jellyfin.about(id).also { found -> _state.update { it.copy(titles = it.titles + (id to found)) } }
        about.tmdbId?.let { tmdbId ->
            if (id !in state.value.ratings) lookUp {
                val found = seerr.ratings(tmdbId, isSeries)
                _state.update { it.copy(ratings = it.ratings + (id to found)) }
            }
            if (id !in state.value.makers) lookUp {
                val found = seerr.makers(tmdbId, isSeries)
                _state.update { it.copy(makers = it.makers + (id to found)) }
            }
        }
        about.imdbId?.takeIf { id !in state.value.places }?.let { imdbId ->
            lookUp {
                val found = places.of(imdbId)
                _state.update { it.copy(places = it.places + (id to found)) }
            }
        }
    }

    /** Looks up only the cast of an episode, guests included. */
    fun loadEpisode(id: String) = lookUp {
        if (id !in state.value.titles) {
            val found = jellyfin.about(id)
            _state.update { it.copy(titles = it.titles + (id to found)) }
        }
    }

    fun loadActor(id: String) = lookUp {
        val actor = state.value.actors[id] ?: jellyfin.actor(id).also { found -> _state.update { it.copy(actors = it.actors + (id to found)) } }
        if (id !in state.value.credits) loadCredits(actor)
    }

    /** Requests something [actor] was in. */
    fun request(wanted: Wanted, actor: Actor) {
        _state.update { it.copy(turnedDown = false) }
        viewModelScope.launch {
            try {
                seerr.request(wanted)
                loadCredits(actor)
            } catch (_: IOException) {
                _state.update { it.copy(turnedDown = true) }
            }
        }
    }

    private suspend fun loadCredits(actor: Actor) {
        val found = seerr.credits(actor.tmdbId ?: return)
        _state.update { it.copy(credits = it.credits + (actor.id to found)) }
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
