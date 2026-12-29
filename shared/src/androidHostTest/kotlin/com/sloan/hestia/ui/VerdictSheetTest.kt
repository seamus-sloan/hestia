package com.sloan.hestia.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VerdictSheetTest {
    @get:Rule val compose = createComposeRule()
    private val saved = mutableListOf<Double>()

    private fun ask(before: Double? = null) = compose.setContent { VerdictSheet("Gifted", before, { saved += it }) {} }

    private val stars get() = compose.onNodeWithContentDescription("Stars")

    private fun save() = compose.onNodeWithText("Save").performClick()

    @Test
    fun `gives half a star on a tap on the left half of one`() {
        ask()
        stars.performTouchInput { click(Offset(width * 0.72f, centerY)) }
        save()
        compose.runOnIdle { saved shouldBe listOf(7.5) }
    }

    @Test
    fun `gives a whole star on a tap on the right half of one`() {
        ask()
        stars.performTouchInput { click(Offset(width * 0.78f, centerY)) }
        save()
        compose.runOnIdle { saved shouldBe listOf(8.0) }
    }

    @Test
    fun `follows a finger across the stars`() {
        ask()
        stars.performTouchInput { swipe(Offset(width * 0.1f, centerY), Offset(width * 0.33f, centerY), 300) }
        save()
        compose.runOnIdle { saved shouldBe listOf(3.5) }
    }

    @Test
    fun `takes a score without a finger`() {
        ask()
        stars.performSemanticsAction(SemanticsActions.SetProgress) { it(9.5f) }
        save()
        compose.runOnIdle { saved shouldBe listOf(9.5) }
    }

    @Test
    fun `has nothing to save before any star is given`() {
        ask()
        compose.onAllNodesWithText("Save").assertCountEquals(0)
    }

    @Test
    fun `starts from the score it had`() {
        ask(before = 6.0)
        save()
        compose.runOnIdle { saved shouldBe listOf(6.0) }
    }
}
