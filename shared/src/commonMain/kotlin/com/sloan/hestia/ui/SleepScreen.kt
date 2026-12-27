package com.sloan.hestia.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sloan.hestia.library.NowPlaying
import com.sloan.hestia.library.Title
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

private const val ROWS = 3
private const val DRIFT_DP_PER_SECOND = 14f
private val GAP = 12.dp

private val Dark = Color(0xFF0D0407)
private val DimGold = Color(0xFFFFD7A8)

/** Lets the library drift by under the time, and under what the theater is [playing] or showing. */
@Composable
internal fun SleepScreen(onScreen: OnScreen?, playing: Boolean, library: List<Title>, posterUrl: (String) -> String) =
    Box(Modifier.fillMaxSize().background(Dark)) {
        Drift(library, posterUrl)
        val busy = onScreen != null || playing
        Vignette(if (busy) 0.97f else 0.85f, wide = busy)
        Wandering {
            if (!busy) SleepClock()
            else if (LocalSpace.current == Space.Upright) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(26.dp)) {
                    Picture(onScreen)
                    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(textAlign = TextAlign.Center)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Words(onScreen) }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(if (LocalSpace.current == Space.Roomy) 48.dp else 32.dp), verticalAlignment = Alignment.CenterVertically) {
                    Picture(onScreen)
                    Column { Words(onScreen) }
                }
            }
        }
    }

/** Keeps [content] slowly moving, so it can't burn into the screen. */
@Composable
private fun BoxScope.Wandering(content: @Composable () -> Unit) {
    val seconds by rememberSeconds()
    val reach = if (LocalSpace.current == Space.Roomy) 60.dp else 24.dp
    Box(
        Modifier.align(Alignment.Center).graphicsLayer {
            translationX = sin(seconds / 47f) * reach.toPx()
            translationY = cos(seconds / 71f) * reach.toPx()
        },
    ) { content() }
}

/** Darkens the middle, where the words are, and lets the posters show around it. */
@Composable
private fun Vignette(middle: Float, wide: Boolean) {
    val upright = LocalSpace.current == Space.Upright
    Canvas(Modifier.fillMaxSize().drawnSmall()) {
        val reach = Size(size.width * if (upright) 1.5f else if (wide) 0.62f else 0.42f, size.height * if (upright) 0.62f else if (wide) 0.9f else 0.6f)
        scale(1f, reach.height / reach.width) {
            drawRect(
                Brush.radialGradient(0.25f to Dark.copy(alpha = middle), 0.6f to Dark.copy(alpha = middle * 0.88f), 1f to Dark.copy(alpha = 0.55f), radius = reach.width),
                topLeft = Offset(0f, -size.height * 2),
                size = Size(size.width, size.height * 5),
            )
        }
    }
}

@Composable
private fun SleepClock() {
    val size = when (LocalSpace.current) {
        Space.Upright -> 68.sp
        Space.Sideways -> 80.sp
        Space.Roomy -> 128.sp
    }
    Text(rememberClock(), color = DimGold, fontSize = size, lineHeight = size, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
}

/** The poster, a video's own picture, or a gamepad, a little dimmed for a dark room. */
@Composable
private fun Picture(onScreen: OnScreen?) {
    val height = if (LocalSpace.current == Space.Roomy) 430.dp else 280.dp
    val dimmed = Modifier.graphicsLayer { alpha = 0.8f }
    when {
        onScreen == null -> Box(dimmed.size(height * 0.7f).clip(RoundedCornerShape(26.dp)).background(Hearth.Raised), Alignment.Center) {
            Icon(Icons.Gamepad, null, Modifier.size(height * 0.35f), DimGold)
        }
        onScreen.posterUrl == null -> Art(onScreen.artUrl, dimmed.height(height * 0.6f).aspectRatio(16f / 9f))
        else -> Art(onScreen.posterUrl, dimmed.height(height).aspectRatio(2f / 3f)) {
            onScreen.film?.let { Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(it.progress).height(6.dp).background(Hearth.Highlight)) }
        }
    }
}

@Composable
private fun Words(onScreen: OnScreen?) {
    val roomy = LocalSpace.current == Space.Roomy
    SleepClock()
    Heading(onScreen?.title ?: "PlayStation", if (roomy) 44.sp else 28.sp, Modifier.padding(top = 18.dp).widthIn(max = if (roomy) 560.dp else 340.dp))
    val detail = if (roomy) 24.sp else 17.sp
    onScreen?.detail?.let { Detail(it, Modifier.padding(top = 6.dp), detail) }
    onScreen?.film?.takeIf { it.length.isPositive() }?.let {
        Detail(ending(it, Clock.System.now(), TimeZoneContext.System.currentTimeZone()), Modifier.padding(top = 6.dp), detail)
    }
}

/** Says how much is left of [film], and when that will be over if it keeps playing. */
internal fun ending(film: NowPlaying, now: Instant, zone: TimeZone): String =
    if (film.paused) "Paused, ${film.timeLeft}"
    else "${film.timeLeft}, ends at ${clockText((now + film.length - film.position).toLocalDateTime(zone).time)}"

@Composable
private fun Drift(library: List<Title>, posterUrl: (String) -> String) {
    if (library.isEmpty()) return
    val shuffled = remember(library) { library.shuffled() }
    val drifted = rememberSeconds(DRIFT_DP_PER_SECOND)
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(GAP)) {
        repeat(ROWS) { row ->
            DriftingRow(shuffled, posterUrl, start = row * shuffled.size / ROWS, drifted, Modifier.weight(1f))
        }
    }
}

/** Slides a few posters as one, and only lays them out again when one has left and the next is due. */
@Composable
private fun DriftingRow(titles: List<Title>, posterUrl: (String) -> String, start: Int, drifted: FloatState, modifier: Modifier) =
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val poster = maxHeight * 2 / 3
        val step = poster + GAP
        val slots = (maxWidth / step).toInt() + 2
        val gone by remember(step) { derivedStateOf { (drifted.floatValue / step.value).toInt() } }
        Row(
            Modifier.wrapContentWidth(Alignment.Start, unbounded = true).graphicsLayer { translationX = (step * gone - drifted.floatValue.dp).toPx() },
            Arrangement.spacedBy(GAP),
        ) {
            repeat(slots) { slot ->
                val index = start + gone + slot
                key(index) {
                    AsyncImage(
                        posterUrl(titles[index % titles.size].id),
                        null,
                        Modifier.fillMaxHeight().width(poster).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
