package com.sloan.hestia.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.sloan.hestia.gear.Key
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PadTest {
    @get:Rule val compose = createComposeRule()
    private val presses = mutableListOf<Key>()

    private fun show() = compose.setContent { Pad({ presses += it }, 300.dp) }

    @Test
    fun `moves once against each swipe, the way a finger drags a page`() {
        show()

        listOf(Offset(20f, -120f), Offset(-20f, 120f), Offset(-120f, 20f), Offset(120f, -20f)).forEach { way ->
            compose.onNodeWithText("OK").performTouchInput {
                down(center)
                repeat(6) { moveBy(way / 6f) }
                up()
            }
        }

        compose.runOnIdle { presses.shouldContainExactly(Key.Down, Key.Up, Key.Right, Key.Left) }
    }

    @Test
    fun `presses the button under a tap that wobbles`() {
        show()

        compose.onNodeWithContentDescription("Right").performTouchInput {
            down(center)
            moveBy(Offset(0f, 20.dp.toPx()))
            up()
        }

        compose.runOnIdle { presses.shouldContainExactly(Key.Right) }
    }
}
