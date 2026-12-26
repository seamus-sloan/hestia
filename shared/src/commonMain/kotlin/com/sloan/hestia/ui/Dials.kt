package com.sloan.hestia.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** How long a dial trusts the finger over the device after a change. */
private const val SETTLE_MILLIS = 2_000L

/** The value a dial shows: the finger's while it is being changed, then the device's again. */
class DialState(private val max: Int) {
    internal var device by mutableIntStateOf(0)
    internal var held by mutableStateOf<Int?>(null)
    internal var dragging by mutableStateOf(false)
    internal var onChange: (Int) -> Unit = {}

    val shown: Int get() = held ?: device.coerceIn(0, max)

    fun moveTo(value: Int) {
        val next = value.coerceIn(0, max)
        if (next == shown) return
        held = next
        onChange(next)
    }
}

/** Remembers a dial for a device currently at [value]. [onChange] receives every new value up to [max]. */
@Composable
fun rememberDialState(value: Int, max: Int, onChange: (Int) -> Unit): DialState {
    val state = remember(max) { DialState(max) }
    state.device = value
    state.onChange = onChange
    LaunchedEffect(state.held, state.dragging) {
        if (!state.dragging && state.held != null) {
            delay(SETTLE_MILLIS)
            state.held = null
        }
    }
    return state
}

/**
 * Lets a sideways drag turn [state], going from nothing to [max] over [travel]. It moves from where it is, so a stray
 * tap never jumps the volume.
 */
@Composable
internal fun Modifier.turns(state: DialState, label: String, max: Int, travel: Dp): Modifier {
    var position by remember { mutableFloatStateOf(0f) }
    val pixels = with(LocalDensity.current) { travel.toPx() }
    val drag = rememberDraggableState { delta ->
        position = (position + delta / pixels * max).coerceIn(0f, max.toFloat())
        state.moveTo(position.roundToInt())
    }
    return semantics {
        contentDescription = label
        progressBarRangeInfo = ProgressBarRangeInfo(state.shown.toFloat(), 0f..max.toFloat())
        setProgress { target ->
            state.moveTo(target.roundToInt())
            true
        }
    }.draggable(
        state = drag,
        orientation = Orientation.Horizontal,
        onDragStarted = {
            position = state.shown.toFloat()
            state.dragging = true
        },
        onDragStopped = { state.dragging = false },
    )
}

private val HeatAlong = listOf(Color(0xFFB8361F), Color(0xFFFF9A4A))

/** A slim bar with a knob, filled to its value out of [max]. */
@Composable
internal fun Slider(label: String, state: DialState, max: Int, modifier: Modifier = Modifier) =
    BoxWithConstraints(modifier.height(48.dp).fillMaxWidth()) {
        val track = MaterialTheme.colorScheme.outlineVariant
        Canvas(Modifier.fillMaxSize().turns(state, label, max, travel = maxWidth)) { slider(state.shown / max.toFloat(), track) }
    }

internal fun DrawScope.slider(part: Float, track: Color) {
    val knob = 13.dp.toPx()
    val thick = 12.dp.toPx()
    val top = (size.height - thick) / 2
    val reach = knob + (size.width - 2 * knob) * part
    drawRoundRect(track, Offset(0f, top), Size(size.width, thick), CornerRadius(thick / 2))
    if (part > 0f) drawRoundRect(Brush.horizontalGradient(HeatAlong, endX = reach), Offset(0f, top), Size(reach, thick), CornerRadius(thick / 2))
    drawCircle(if (part > 0f) Color(0xFFFFE3BD) else Color(0xFFA8705F), knob, Offset(reach, size.height / 2))
}
