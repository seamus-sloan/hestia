package com.sloan.hestia.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

private const val TONGUES = 5

/** One flat colour of the fire, as parts of its full width and height. */
private class Layer(val color: Color, val width: Float, val height: Float)

private val Layers = listOf(
    Layer(Color(0xFFC9331A), 0.78f, 1f),
    Layer(Color(0xFFF26B1C), 0.64f, 0.78f),
    Layer(Color(0xFFFFB02E), 0.48f, 0.55f),
    Layer(Color(0xFFFFE894), 0.28f, 0.32f),
)

/** A log fire drawn in flat colours. [heat], from 0 to 1, is how high it burns. */
@Composable
internal fun Fire(heat: Float, modifier: Modifier = Modifier) {
    val seconds by rememberSeconds()
    Canvas(modifier) {
        val floor = size.height * 0.84f
        Layers.forEachIndexed { index, layer ->
            val high = floor * layer.height * (0.3f + 0.66f * heat)
            flames(layer.color, floor, size.width * layer.width, high, seconds * 1.5f + index * 1.9f)
        }
        log(tilt = -6f, shade = Color(0xFF5B2114), cut = Color(0xFFE08A45), cutAtEnd = true, lift = 0.1f)
        log(tilt = 5f, shade = Color(0xFF421610), cut = Color(0xFFF0A157), cutAtEnd = false, lift = 0.05f)
    }
}

/** Joined tongues of flame, tallest in the middle, each swaying at its own pace. */
private fun DrawScope.flames(color: Color, floor: Float, width: Float, height: Float, time: Float) {
    val left = (size.width - width) / 2
    val step = width / TONGUES
    fun rise(part: Float) = 1f - 0.72f * abs(part * 2 - 1).let { it * it }
    val path = Path().apply {
        moveTo(left, floor)
        var x = left
        var y = floor
        repeat(TONGUES) { i ->
            val nextX = x + step
            val tipX = x + step * (0.5f + 0.32f * sin(time * 1.3f + i * 2.1f))
            val tipY = floor - height * rise((i + 0.5f) / TONGUES) * (0.78f + 0.22f * sin(time * (2.1f + i * 0.31f) + i * 1.7f))
            val nextY = if (i == TONGUES - 1) floor else floor - height * rise((i + 1f) / TONGUES) * (0.42f + 0.08f * sin(time * 1.9f + i))
            cubicTo(x, (y + tipY) / 2, tipX, tipY + height * 0.26f, tipX, tipY)
            cubicTo(tipX, tipY + height * 0.26f, nextX, (nextY + tipY) / 2, nextX, nextY)
            x = nextX
            y = nextY
        }
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.log(tilt: Float, shade: Color, cut: Color, cutAtEnd: Boolean, lift: Float) {
    val thick = size.height * 0.115f
    val long = size.width * 0.66f
    val at = Offset((size.width - long) / 2, size.height * (1 - lift) - thick)
    rotate(tilt, Offset(size.width / 2, at.y + thick / 2)) {
        drawRoundRect(shade, at, Size(long, thick), CornerRadius(thick / 2))
        val face = Offset(if (cutAtEnd) at.x + long - thick / 2 else at.x + thick / 2, at.y + thick / 2)
        drawCircle(cut, thick * 0.47f, face)
        drawCircle(Color(0xFF8A3A1C), thick * 0.24f, face, style = Stroke(thick * 0.07f))
    }
}

/** A candle [left] of its full height tall, from 0 to 1, with a flame while it is [lit]. */
@Composable
internal fun Candle(lit: Boolean, modifier: Modifier = Modifier, left: Float = 1f) {
    val seconds by rememberSeconds()
    Canvas(modifier) {
        val wide = size.width * 0.5f
        val flame = min(size.width * 1.05f, size.height * 0.45f)
        val top = flame + (size.height - flame) * (1 - left.coerceIn(0.08f, 1f))
        val middle = size.width / 2
        drawRoundRect(Color(0xFFFBE3B0), Offset(middle - wide / 2, top), Size(wide, size.height - top), CornerRadius(wide * 0.1f))
        drawRoundRect(Color(0xFFFFF3D3), Offset(middle - wide / 2, top), Size(wide * 0.45f, (size.height - top) * 0.3f), CornerRadius(wide * 0.2f))
        drawLine(Color(0xFF3A120C), Offset(middle, top), Offset(middle, top - flame * 0.16f), strokeWidth = size.width * 0.05f)
        if (lit) {
            val sway = sin(seconds * 3.1f) * size.width * 0.05f
            val stretch = 1f + 0.08f * sin(seconds * 5.3f)
            candleFlame(Color(0xFFFF8A1F), Offset(middle, top - flame * 0.1f), size.width * 0.4f, flame * 0.88f * stretch, sway)
            candleFlame(Color(0xFFFFE48A), Offset(middle, top - flame * 0.1f), size.width * 0.21f, flame * 0.5f * stretch, sway * 0.6f)
        }
    }
}

private fun DrawScope.candleFlame(color: Color, foot: Offset, width: Float, height: Float, sway: Float) = drawPath(
    Path().apply {
        moveTo(foot.x + sway, foot.y - height)
        cubicTo(foot.x + width * 0.2f, foot.y - height * 0.62f, foot.x + width / 2, foot.y - height * 0.5f, foot.x + width / 2, foot.y - height * 0.25f)
        cubicTo(foot.x + width / 2, foot.y + height * 0.06f, foot.x - width / 2, foot.y + height * 0.06f, foot.x - width / 2, foot.y - height * 0.25f)
        cubicTo(foot.x - width / 2, foot.y - height * 0.5f, foot.x - width * 0.1f, foot.y - height * 0.62f, foot.x + sway, foot.y - height)
        close()
    },
    color,
)
