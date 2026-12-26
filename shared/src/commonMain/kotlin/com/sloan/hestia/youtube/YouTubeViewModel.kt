package com.sloan.hestia.youtube

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException

/** Longer than for Seerr, because Google allows only 100 searches a day. */
private val TYPING_PAUSE = 900.milliseconds
private val REFRESH_INTERVAL = 30.minutes
private val RETRY_INTERVAL = 1.minutes

data class YouTubeState(
    val text: String = "",
    /** New videos from subscriptions. Null while loading. */
    val latest: List<Video>? = null,
    /** What [text] found, or null when nothing has been searched for. */
    val found: List<Video>? = null,
    val problem: String? = null,
    val signedOut: Boolean = false,
)

/** One person's YouTube. */
class YouTubeViewModel(private val youTube: YouTubeClient) : ViewModel() {
    private val _state = MutableStateFlow(YouTubeState())
    val state: StateFlow<YouTubeState> = _state.asStateFlow()
    private var lookup: Job? = null

    init {
        viewModelScope.launch {
            while (true) {
                val loaded = attempt {
                    val latest = youTube.latest()
                    _state.update { it.copy(latest = latest) }
                }
                delay(if (loaded) REFRESH_INTERVAL else RETRY_INTERVAL)
            }
        }
    }

    /** Searches for [text] once typing pauses, or goes back to the newest videos when it is blank. */
    fun search(text: String) {
        lookup?.cancel()
        _state.update { it.copy(text = text, found = null, problem = null) }
        if (text.isBlank()) return
        lookup = viewModelScope.launch {
            delay(TYPING_PAUSE)
            attempt {
                val found = youTube.search(text.trim())
                _state.update { it.copy(found = found) }
            }
        }
    }

    private suspend fun attempt(block: suspend () -> Unit): Boolean = try {
        block()
        _state.update { it.copy(problem = null) }
        true
    } catch (_: SignedOutException) {
        _state.update { it.copy(signedOut = true) }
        false
    } catch (e: IOException) {
        _state.update { it.copy(problem = if ("403" in e.message.orEmpty()) "YouTube's daily limit is used up" else "YouTube can't be reached") }
        false
    }
}
