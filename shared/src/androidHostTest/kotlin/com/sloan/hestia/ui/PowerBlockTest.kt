package com.sloan.hestia.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PowerBlockTest {
    @get:Rule val compose = createComposeRule()
    private var on by mutableStateOf(false)
    private val switched = mutableListOf<String>()

    private fun show() = compose.setContent {
        PowerBlock(on, { switched += "screen on" }, { switched += "screen off" }, { switched += "everything off" })
    }

    @Test
    fun `turns the screen on while it is off`() {
        show()

        compose.onNodeWithText("Turn on").performClick()

        compose.runOnIdle { switched.shouldContainExactly("screen on") }
    }

    @Test
    fun `turns only the screen off with a tap once it is on`() {
        show()

        on = true
        compose.onNodeWithText("Turn off").performClick()

        compose.runOnIdle { switched.shouldContainExactly("screen off") }
    }

    @Test
    fun `turns everything off when held`() {
        on = true
        show()

        compose.onNodeWithText("Turn off").performTouchInput { longClick() }

        compose.runOnIdle { switched.shouldContainExactly("everything off") }
    }
}
