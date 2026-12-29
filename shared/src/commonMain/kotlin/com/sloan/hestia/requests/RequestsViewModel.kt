package com.sloan.hestia.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.IOException

private val TYPING_PAUSE = 400.milliseconds

data class RequestsState(
    val text: String = "",
    /** Trending titles until something is typed. Null while loading. */
    val results: List<Wanted>? = null,
    val problem: String? = null,
)

class RequestsViewModel(private val seerr: SeerrClient) : ViewModel() {
    private val _state = MutableStateFlow(RequestsState())
    val state: StateFlow<RequestsState> = _state.asStateFlow()
    private var lookup: Job? = null

    /** Looks for [text] once typing pauses, or shows what is trending when it is blank. */
    fun search(text: String) {
        _state.update { it.copy(text = text, problem = null) }
        lookup?.cancel()
        lookup = viewModelScope.launch {
            delay(TYPING_PAUSE)
            try {
                val results = if (text.isBlank()) seerr.trending() else seerr.search(text.trim())
                _state.update { it.copy(results = results) }
            } catch (_: IOException) {
                _state.update { it.copy(problem = "Seerr can't be reached") }
            }
        }
    }
}
