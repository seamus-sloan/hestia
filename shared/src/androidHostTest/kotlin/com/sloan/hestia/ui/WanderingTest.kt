package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.sp
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1152dp-h688dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WanderingTest {
    @get:Rule val compose = createComposeRule()

    /** The middle of each character from left to right, weighed by brightness. */
    private fun characters(): List<Float> {
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val columns = (0..<pixels.width).map { x -> (0..<pixels.height).sumOf { y -> pixels[x, y].red.toDouble() } }
        val middles = mutableListOf<Float>()
        var weight = 0.0
        var sum = 0.0
        columns.forEachIndexed { x, bright ->
            weight += bright
            sum += bright * x
            if (bright == 0.0 && weight > 0) {
                middles += (sum / weight).toFloat()
                weight = 0.0
                sum = 0.0
            }
        }
        return middles
    }

    @Test
    fun `moves every character by the same distance`() {
        val seconds = mutableFloatStateOf(0f)
        compose.setContent {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                Wandering(seconds) { Text("H I H I H I H I", color = Color.White, fontSize = 25.sp, letterSpacing = 1.3.sp) }
            }
        }
        val before = characters()
        seconds.floatValue = 1.2f
        val moved = characters().zip(before) { now, then -> now - then }

        moved.min() shouldBeGreaterThan 0.5f
        (moved.max() - moved.min()) shouldBeLessThan 0.1f
    }
}
