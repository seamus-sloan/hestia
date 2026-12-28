package com.sloan.hestia.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TurnOffTest {
    @get:Rule val compose = createComposeRule()
    private val turnedOff = mutableListOf<String>()

    private fun show() = compose.setContent {
        PowerBlock(on = true, turnOn = {}, TurnOffs({ turnedOff += "everything" }, { turnedOff += "screen" }))
    }

    @Test
    fun `turns off on the second tap and not the first`() {
        show()

        compose.onNodeWithText("Turn off").performClick()
        compose.runOnIdle { turnedOff.shouldBeEmpty() }
        compose.onNodeWithText("Turn everything off").performClick()

        compose.runOnIdle { turnedOff.shouldContainExactly("everything") }
    }

    @Test
    fun `can leave the lights on`() {
        show()

        compose.onNodeWithText("Turn off").performClick()
        compose.onNodeWithText("Turn off, lights stay on").performClick()

        compose.runOnIdle { turnedOff.shouldContainExactly("screen") }
    }

    @Test
    fun `turns everything off at once when held`() {
        show()

        compose.onNodeWithText("Turn off").performTouchInput { longClick() }

        compose.runOnIdle { turnedOff.shouldContainExactly("everything") }
    }
}
