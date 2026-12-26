package com.sloan.hestia.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.gear.MAX_VOLUME
import com.sloan.hestia.gear.RECEIVER
import com.sloan.hestia.gear.Lights
import com.sloan.hestia.gear.setLight
import com.sloan.hestia.library.NowPlaying
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private val SKIP_BACK = 10.seconds

/** How long a jump is trusted over the projector, which takes a few seconds to report it. */
private val SEEK_SETTLE = 6.seconds

/** How high the fire burns while paused. */
private const val EMBERS = 0.12f
private val Gilt = Brush.linearGradient(listOf(Color(0xFFFFE08C), Color(0xFFE07B2D), Color(0xFFA9431D)))
private val Plaster = Brush.horizontalGradient(listOf(Color(0xFFA13D20), Color(0xFFD9772F), Color(0xFFE8913C), Color(0xFFD9772F), Color(0xFFA13D20)))
private val FrameShape = RoundedCornerShape(4.dp)
private val Tile = Color(0xFFFFE9C0)
private val TileInk = Color(0xFF8F2716)

/** The top of a firebox: straight sides under a shallow arch. */
private val Arch = GenericShape { size, _ ->
    val spring = size.height * 0.42f
    moveTo(0f, size.height)
    lineTo(0f, spring)
    arcTo(Rect(0f, 0f, size.width, spring * 2), 180f, 180f, false)
    lineTo(size.width, size.height)
    close()
}

/**
 * What's playing, hung over a fire that burns with the volume. The shelf shows how far in it is, and dragging along it
 * jumps there. The candles are the lights.
 */
@Composable
internal fun MantelPage(onScreen: OnScreen, entities: Map<String, Entity>, viewModel: TheaterViewModel) {
    val volume = ((entities[RECEIVER]?.number("volume_level") ?: 0.0) * 100 / MAX_VOLUME).toFloat().coerceIn(0f, 1f)
    val heat by animateFloatAsState(if (onScreen.paused) EMBERS else 0.4f + 0.6f * volume)
    val film = onScreen.film
    val playhead = rememberPlayhead(film, viewModel::seek)
    if (LocalSpace.current == Space.Upright) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) { Names(onScreen, 28f) }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.BottomCenter) {
                Shelfware(onScreen, entities, viewModel, maxWidth, maxHeight)
            }
            Shelf(film, playhead, Modifier.fillMaxWidth().height(34.dp))
            Hearthstone(onScreen, heat, playhead, viewModel, Modifier.fillMaxWidth(0.94f).weight(0.9f))
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.BottomCenter) {
                    Shelfware(onScreen, entities, viewModel, maxWidth * 0.62f, maxHeight)
                }
                Shelf(film, playhead, Modifier.fillMaxWidth(0.78f).height(38.dp))
                Hearthstone(onScreen, heat, playhead, viewModel, Modifier.fillMaxWidth(0.7f).weight(0.95f))
            }
            Column(Modifier.fillMaxWidth(0.24f), Arrangement.spacedBy(8.dp)) { Names(onScreen, if (LocalSpace.current == Space.Roomy) 36f else 24f) }
            film?.let {
                Column(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.24f), horizontalAlignment = Alignment.End) {
                    Heading(it.timeLeft, if (LocalSpace.current == Space.Roomy) 34.sp else 24.sp)
                    Detail("${runtime(it.position)} in", size = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun Names(onScreen: OnScreen, size: Float) {
    Heading(onScreen.title, size.sp, maxLines = 3)
    val upright = LocalSpace.current == Space.Upright
    val parts = listOfNotNull(onScreen.detail, onScreen.film?.timeLeft.takeIf { upright })
    if (parts.isNotEmpty()) Detail(parts.joinToString(", "), size = 18.sp, maxLines = 3)
}

/** Everything standing on the shelf: the picture, a candle for each room, and one that burns down with the film. */
@Composable
private fun Shelfware(onScreen: OnScreen, entities: Map<String, Entity>, viewModel: TheaterViewModel, width: Dp, height: Dp) {
    val candle = minOf(44.dp, width * 0.09f)
    val picture = minOf(width - candle * 5, height * (16f / 9f) * 0.94f)
    Row(Modifier.width(width).fillMaxHeight(), Arrangement.SpaceBetween, Alignment.Bottom) {
        LightsCandle(Lights.Theater, entities, viewModel, candle, height)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(candle * 0.4f)) {
            Box(Modifier.width(picture).aspectRatio(16f / 9f).background(Gilt, FrameShape).padding(minOf(12.dp, picture * 0.03f))) {
                Art(onScreen.artUrl, Modifier.fillMaxSize(), FrameShape)
            }
            onScreen.film?.let { Candle(lit = true, Modifier.size(candle, height * 0.7f), left = 1 - it.progress) }
        }
        LightsCandle(Lights.Gaming, entities, viewModel, candle, height)
    }
}

@Composable
private fun LightsCandle(lights: Lights, entities: Map<String, Entity>, viewModel: TheaterViewModel, width: Dp, height: Dp) {
    val on = entities[lights.id]?.state == "on"
    Box(
        Modifier.clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Switch, onClickLabel = if (on) "Turn off" else "Turn on") { viewModel.press(setLight(lights.id, !on)) }
            .semantics { contentDescription = "${lights.name} lights" }
            .padding(horizontal = 6.dp),
    ) { Candle(on, Modifier.size(width, minOf(height * 0.42f, 120.dp))) }
}

/** Where in the film it is: where a finger put it until the projector gets there, then where the projector says. */
internal class Playhead {
    var film by mutableStateOf<NowPlaying?>(null)
    var held by mutableStateOf<Duration?>(null)
    var dragging by mutableStateOf(false)
    var seek: (Duration) -> Unit = {}

    val position get() = held ?: film?.position ?: Duration.ZERO

    fun back(by: Duration) {
        moveTo(position - by)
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

@Composable
internal fun Shelf(film: NowPlaying?, playhead: Playhead, modifier: Modifier) = BoxWithConstraints(
    modifier.clip(RoundedCornerShape(8.dp))
        .background(Brush.verticalGradient(0f to Color(0xFFFFD07A), 0.28f to Color(0xFFFFD07A), 0.281f to Color(0xFF7C2C1A), 1f to Color(0xFF6B2415))),
) {
    if (film == null || !film.length.isPositive()) return@BoxWithConstraints
    val width = constraints.maxWidth
    val inset = maxHeight * 0.22f
    val drag = rememberDraggableState { playhead.moveTo(playhead.position + film.length * (it / width).toDouble()) }
    Box(
        Modifier.fillMaxSize()
            .semantics { contentDescription = "${runtime(film.position)} in" }
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStarted = { playhead.dragging = true },
                onDragStopped = {
                    playhead.dragging = false
                    playhead.held?.let(playhead.seek)
                },
            ),
    ) {
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp).padding(bottom = inset).fillMaxWidth()) {
            Box(
                Modifier.fillMaxWidth((playhead.position / film.length).toFloat().coerceIn(0.01f, 1f)).height(9.dp).clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFD9401F), Color(0xFFFF9A2A), Color(0xFFFFE27A)))),
            )
        }
    }
}

/** The fire between its tiles, which are the controls. */
@Composable
private fun Hearthstone(onScreen: OnScreen, heat: Float, playhead: Playhead, viewModel: TheaterViewModel, modifier: Modifier) {
    val film = onScreen.film
    Row(modifier.background(Plaster).padding(start = 12.dp, end = 12.dp, top = 12.dp), Arrangement.spacedBy(14.dp)) {
        TileColumn(Modifier.weight(0.42f)) {
            Tile(if (onScreen.paused) Icons.Play else Icons.Pause, if (onScreen.paused) "Resume" else "Pause", Modifier.weight(1f), lit = true, onClick = onScreen.togglePause)
            if (film != null) Tile(Icons.Rewind, "Back 10 s", Modifier.weight(1f)) { playhead.back(SKIP_BACK) }
        }
        Box(Modifier.weight(1f).fillMaxHeight().clip(Arch).background(Color(0xFF7A2A18)).padding(start = 9.dp, end = 9.dp, top = 9.dp)) {
            Box(Modifier.fillMaxSize().clip(Arch).background(Brush.verticalGradient(listOf(Color(0xFF2C0B0B), Color(0xFF7A2814))))) {
                Fire(heat, Modifier.fillMaxSize())
            }
        }
        TileColumn(Modifier.weight(0.42f)) {
            if (film != null && film.captions.isNotEmpty()) CaptionsTile(film, viewModel::showCaptions, Modifier.weight(1f))
            Tile(Icons.Stop, "Stop", Modifier.weight(1f), onClick = onScreen.stop)
        }
    }
}

@Composable
private fun TileColumn(modifier: Modifier, tiles: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxHeight().padding(bottom = 12.dp), Arrangement.spacedBy(8.dp), content = tiles)

@Composable
private fun Tile(icon: ImageVector, label: String, modifier: Modifier, lit: Boolean = false, onClick: () -> Unit) = Box(
    modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).then(if (lit) Modifier.background(Hearth.Ember) else Modifier.background(Tile))
        .clickable(role = Role.Button, onClick = onClick),
    Alignment.Center,
) {
    CompositionLocalProvider(LocalContentColor provides if (lit) Hearth.Ink else TileInk) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val cramped = LocalSpace.current == Space.Sideways
            Glyph(icon, label.takeIf { cramped }, if (cramped) 22.dp else 30.dp)
            if (!cramped) Label(label, size = if (LocalSpace.current == Space.Roomy) 17.sp else 14.sp)
        }
    }
}

@Composable
private fun CaptionsTile(film: NowPlaying, onSelect: (Int?) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    fun choose(index: Int?) {
        open = false
        onSelect(index)
    }
    Box(modifier) {
        Tile(Icons.Captions, "Captions", Modifier.fillMaxSize(), lit = film.activeCaptions != null) { open = true }
        Menu(open, { open = false }) {
            MenuChoice("Off", selected = film.activeCaptions == null) { choose(null) }
            film.captions.forEach { captions ->
                MenuChoice(captions.label, selected = captions.index == film.activeCaptions) { choose(captions.index) }
            }
        }
    }
}
