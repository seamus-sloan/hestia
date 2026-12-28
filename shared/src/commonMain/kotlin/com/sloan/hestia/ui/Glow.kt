package com.sloan.hestia.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay

/** How long to rest between frames. With the wait for the next one, that makes about 30 a second, or 15 when calm. */
private const val REST_MILLIS = 25L
private const val CALM_REST_MILLIS = 58L
private const val SHRINK = 8
private const val SQUASH = 1.2f

private val Heat = arrayOf(
    0f to Color(0xFFFFB057),
    0.15f to Color(0xFFF5732B),
    0.29f to Color(0xFFD4401F),
    0.47f to Color(0xFF94211F),
    0.68f to Color(0xFF57111C),
    1f to Color(0xFF2B0913),
)

/**
 * Seconds that pass at [speed] while this is on screen, about 30 times a second, or half that when [calm] to save the
 * battery. They stand still at 0 and when motion is turned off.
 */
@Composable
internal fun rememberSeconds(speed: Float = 1f, calm: Boolean = false): FloatState {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(speed) {
        if (speed == 0f || currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            delay(if (calm) CALM_REST_MILLIS else REST_MILLIS)
            val now = withFrameNanos { it }
            seconds.floatValue += speed * (now - last) / 1_000_000_000f
            last = now
        }
    }
    return seconds
}

/** The fire behind every page. It swells and ripples with [loudness], from 0 to 1, and dies down as [shade] nears 1. It stops while [hidden]. */
@Composable
internal fun Glow(loudness: Float, shade: Float = 0f, hidden: Boolean = false) {
    val loud by animateFloatAsState(loudness, tween(600))
    val dimmed by animateFloatAsState(shade, tween(1_200))
    val seconds by rememberSeconds(speed = if (hidden) 0f else 0.6f + 1.4f * loudness)
    val ripple = remember { Animatable(1f) }
    LaunchedEffect(loudness) {
        ripple.snapTo(0f)
        ripple.animateTo(1f, tween(1_100, easing = LinearEasing))
    }
    Canvas(Modifier.fillMaxSize().drawnSmall()) {
        val reach = max(size.width, size.height) * (0.54f + 0.5f * loud)
        val hearth = Offset(size.width / 2, size.height * 1.06f)
        drawRect(Heat.last().second)
        scale(1f, 1 / SQUASH, hearth) {
            glow(hearth, reach * 1.45f, *Heat)
            repeat(TONGUES) { tongue(it, seconds, loud, hearth, reach) }
            val spread = ripple.value
            if (spread < 1f) {
                val light = Color(0xFFFFC27A)
                glow(
                    hearth, reach * (0.3f + 1.2f * spread),
                    0.6f to light.copy(alpha = 0f), 0.84f to light.copy(alpha = 0.16f * (1 - spread)), 1f to light.copy(alpha = 0f),
                )
            }
        }
        if (dimmed > 0f) drawRect(Color(0xFF10040A), alpha = dimmed)
    }
}

/** Draws a small picture and stretches it to fill, which costs far less and doesn't show on something this soft. */
internal fun Modifier.drawnSmall() = layout { measurable, constraints ->
    val (width, height) = constraints.maxWidth to constraints.maxHeight
    val small = measurable.measure(Constraints.fixed(width / SHRINK + 1, height / SHRINK + 1))
    layout(width, height) {
        small.placeWithLayer(0, 0) {
            scaleX = width / small.width.toFloat()
            scaleY = height / small.height.toFloat()
            transformOrigin = TransformOrigin(0f, 0f)
            compositingStrategy = CompositingStrategy.Offscreen
        }
    }
}

private const val TONGUES = 4

/** One slow lick of heat, or a cooler dip between two. */
private fun DrawScope.tongue(index: Int, seconds: Float, loud: Float, hearth: Offset, reach: Float) {
    val turn = seconds * (0.16f + 0.05f * index) + index * PI.toFloat() * 0.7f
    val color = if (index % 2 == 0) Color(0xFFFF7A32) else Color(0xFF3A0A16)
    val center = Offset(hearth.x + cos(turn) * reach * 0.55f, hearth.y - reach * (0.42f + 0.16f * sin(turn * 1.7f)))
    glow(center, reach * (0.42f + 0.12f * loud), 0f to color.copy(alpha = 0.2f + 0.22f * loud), 1f to color.copy(alpha = 0f))
}

private fun DrawScope.glow(center: Offset, radius: Float, vararg stops: Pair<Float, Color>) = drawRect(
    Brush.radialGradient(*stops, center = center, radius = radius),
    topLeft = Offset(0f, -size.height),
    size = Size(size.width, size.height * 3),
)
