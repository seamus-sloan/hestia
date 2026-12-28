package com.sloan.hestia.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SwitchQuestionTest {
    @get:Rule val compose = createComposeRule()
    private val answers = mutableListOf<Boolean>()

    private fun ask(to: String? = "Bleach") = compose.setContent { SwitchQuestion("Gifted", to) { answers += it } }

    @Test
    fun `switches when told to`() {
        ask()
        compose.onNodeWithText("Switch").performClick()
        compose.runOnIdle { answers shouldBe listOf(true) }
    }

    @Test
    fun `turns off when told to`() {
        ask(to = null)
        compose.onNodeWithText("Turn off").performClick()
        compose.runOnIdle { answers shouldBe listOf(true) }
    }

    @Test
    fun `keeps playing on a tap beside the question`() {
        ask()
        compose.onRoot().performTouchInput { click(Offset(2f, 2f)) }
        compose.runOnIdle { answers shouldBe listOf(false) }
    }

    @Test
    fun `answers nothing on a tap on the question itself`() {
        ask()
        compose.onNodeWithText("Gifted will stop").performTouchInput { click() }
        compose.runOnIdle { answers shouldBe emptyList() }
    }
}
