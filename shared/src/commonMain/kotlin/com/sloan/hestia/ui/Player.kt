package com.sloan.hestia.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.library.NowPlaying
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private val BACK = (-10).seconds
private val AHEAD = 30.seconds

/** Any shorter and a large picture over the name would be a sliver. */
private val TALL_ENOUGH_TO_STACK = 460.dp

/** How wide the controls are when all of them show, in small buttons. */
private const val WIDEST_TRANSPORT = 7.3f

/** How long a jump is trusted over the projector, which takes a few seconds to report it. */
private val SEEK_SETTLE = 6.seconds

/** What's playing and how to control it. A video the projector tells little about gets only what it can do. A tap on the picture runs [onCast]. */
@Composable
internal fun Player(onScreen: OnScreen, viewModel: TheaterViewModel, onCast: (() -> Unit)?, modifier: Modifier = Modifier) =
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val film = onScreen.film
        val playhead = rememberPlayhead(film, viewModel::seek)
        val roomy = LocalSpace.current == Space.Roomy
        val stacked = roomy && maxHeight >= TALL_ENOUGH_TO_STACK
        Column(verticalArrangement = Arrangement.spacedBy(if (roomy) 14.dp else 6.dp, Alignment.CenterVertically)) {
            if (stacked) {
                Scene(onScreen.artUrl, onCast, Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 330.dp).fillMaxHeight())
                Names(onScreen, playhead, 40f)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Scene(onScreen.artUrl, onCast, Modifier.width(190.dp).aspectRatio(16f / 9f))
                    Names(onScreen, playhead, 24f)
                }
            }
            if (film != null && film.length.isPositive()) SeekBar(film, playhead, movable = onScreen.skip == null)
            Transport(onScreen, playhead, viewModel)
        }
    }

@Composable
private fun Scene(url: String?, onCast: (() -> Unit)?, modifier: Modifier) =
    Art(url, if (onCast == null) modifier else modifier.clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button, onClick = onCast)) {
        if (onCast != null) Label(
            "Who's in this?",
            Modifier.align(Alignment.BottomEnd).padding(12.dp).clip(CircleShape).background(Hearth.SolidWell).padding(horizontal = 14.dp, vertical = 8.dp),
            size = 15.sp,
        )
    }

@Composable
private fun Names(onScreen: OnScreen, playhead: Playhead, size: Float) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val detail = if (size > 30) 20.sp else 16.sp
    Heading(onScreen.title, size.sp)
    onScreen.detail?.let { Detail(it, size = detail) }
    onScreen.film?.takeIf { it.length.isPositive() }?.let {
        Detail("${runtime(playhead.position)} in, ${runtime(it.length - playhead.position)} left", size = detail)
    }
}

@Composable
private fun Transport(onScreen: OnScreen, playhead: Playhead, viewModel: TheaterViewModel) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val roomy = LocalSpace.current == Space.Roomy
    val gap = if (roomy) 14.dp else 8.dp
    val small = min(if (roomy) 72.dp else 52.dp, (maxWidth - gap * 6) / WIDEST_TRANSPORT)
    val film = onScreen.film
    val skip = onScreen.skip ?: playhead::skip
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        if (film != null && film.captions.isNotEmpty()) {
            TracksButton(Icons.Captions, "Captions", small, listOf(null to "Off") + film.captions.map { it.index to it.label }, film.activeCaptions, viewModel::showCaptions)
        }
        if (film != null && film.soundtracks.size > 1) {
            TracksButton(Icons.Music, "Sound track", small, film.soundtracks.map { it.index to it.label }, film.activeSoundtrack, viewModel::playSoundtrack)
        }
        if (film != null) RoundButton(Icons.Rewind, "Back 10 seconds", small) { skip(BACK) }
        RoundButton(if (onScreen.paused) Icons.Play else Icons.Pause, if (onScreen.paused) "Resume" else "Pause", small * 1.3f, lit = true, onScreen.togglePause)
        if (film != null) RoundButton(Icons.Forward, "Skip 30 seconds", small) { skip(AHEAD) }
        onScreen.playNext?.let { RoundButton(Icons.Next, "Next episode", small, onClick = it) }
        RoundButton(Icons.Stop, "Stop", small, onClick = onScreen.stop)
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, size: Dp, lit: Boolean = false, onClick: () -> Unit) =
    Pressable(onClick, Modifier.size(size), lit) { Glyph(icon, label, size * 0.42f) }

/** Offers [tracks], each with its index and its name, and marks the [active] one. */
@Composable
internal fun <T> TracksButton(icon: ImageVector, label: String, size: Dp, tracks: List<Pair<T, String>>, active: T?, onSelect: (T) -> Unit) = MenuButton(
    button = { open -> RoundButton(icon, label, size, onClick = open) },
) { close ->
    tracks.forEach { (index, name) ->
        MenuChoice(name, selected = index == active) {
            close()
            onSelect(index)
        }
    }
}

/** Where in the film it is: where a finger put it until the projector gets there, then where the projector says. */
internal class Playhead {
    var film by mutableStateOf<NowPlaying?>(null)
    var held by mutableStateOf<Duration?>(null)
    var dragging by mutableStateOf(false)
    var seek: (Duration) -> Unit = {}

    val position get() = held ?: film?.position ?: Duration.ZERO

    /** Jumps [by] this much from here, back when it is negative. */
    fun skip(by: Duration) = jumpTo(position + by)

    fun jumpTo(position: Duration) {
        moveTo(position)
        held?.let(seek)
    }

    fun moveTo(position: Duration) {
        held = position.coerceIn(Duration.ZERO, film?.length ?: return)
    }
}

@Composable
internal fun rememberPlayhead(film: NowPlaying?, seek: (Duration) -> Unit): Playhead {
    val playhead = remember(film?.itemId) { Playhead() }
    playhead.film = film
    playhead.seek = seek
    LaunchedEffect(playhead, playhead.held, playhead.dragging) {
        if (!playhead.dragging && playhead.held != null) {
            delay(SEEK_SETTLE)
            playhead.held = null
        }
    }
    return playhead
}

/**
 * How far in the film is. It moves from where it is, so a stray tap never jumps, and the projector follows once the finger lets go.
 * One that isn't [movable] only shows it.
 */
@Composable
internal fun SeekBar(film: NowPlaying, playhead: Playhead, modifier: Modifier = Modifier, movable: Boolean = true) = BoxWithConstraints(modifier.fillMaxWidth().height(48.dp)) {
    val width = constraints.maxWidth
    val part = (playhead.position / film.length).toFloat()
    val drag = rememberDraggableState { playhead.moveTo(playhead.position + film.length * (it / width).toDouble()) }
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        Modifier.fillMaxSize()
            .semantics {
                contentDescription = "Place in the film"
                stateDescription = "${runtime(playhead.position)} in"
                progressBarRangeInfo = ProgressBarRangeInfo(part, 0f..1f)
                if (movable) setProgress { target ->
                    playhead.jumpTo(film.length * target.toDouble())
                    true
                }
            }
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                enabled = movable,
                onDragStarted = { playhead.dragging = true },
                onDragStopped = {
                    playhead.dragging = false
                    playhead.held?.let(playhead.seek)
                },
            ),
    ) { slider(part, track) }
}
