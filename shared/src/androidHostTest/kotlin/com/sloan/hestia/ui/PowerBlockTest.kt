package com.sloan.hestia.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    private fun show() = compose.setContent { PowerBlock(on, { switched += "on" }, TurnOffs({ switched += "off" })) }

    @Test
    fun `turns a screen that is off on with one tap`() {
        show()

        compose.onNodeWithText("Turn on").performClick()

        compose.runOnIdle { switched.shouldContainExactly("on") }
    }

    @Test
    fun `offers to turn off once the screen is on`() {
        show()

        on = true
        compose.onNodeWithText("Turn off").performClick()
        compose.onNodeWithText("Turn everything off").performClick()

        compose.runOnIdle { switched.shouldContainExactly("off") }
    }
}
