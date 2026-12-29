package com.sloan.hestia.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.sloan.hestia.Verdict
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VerdictSheetTest {
    @get:Rule val compose = createComposeRule()
    private val saved = mutableListOf<Verdict>()

    private fun ask(before: Verdict? = null) = compose.setContent { VerdictSheet("Gifted", listOf("Ana", "Ben"), before, { saved += it }) {} }

    private fun countDown() {
        compose.onNodeWithText("3, 2, 1").performClick()
        compose.mainClock.advanceTimeBy(3_100)
    }

    private fun give(who: String, halves: Float) =
        compose.onNodeWithContentDescription("$who's score").performSemanticsAction(SemanticsActions.SetProgress) { it(halves) }

    @Test
    fun `counts down before it asks for the scores`() {
        ask()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("3, 2, 1").performClick()
        listOf("3", "2", "1").forEach {
            compose.mainClock.advanceTimeByFrame()
            compose.onNodeWithText(it).assertExists()
            compose.mainClock.advanceTimeBy(1_000)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("Ana's score").assertExists()
    }

    @Test
    fun `saves what each person gave`() {
        ask()
        countDown()
        give("Ana", 17f)
        give("Ben", 16f)
        compose.onNodeWithText("8.25").assertExists()
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { saved shouldBe listOf(mapOf("Ana" to 8.5, "Ben" to 8.0)) }
    }

    @Test
    fun `leaves out who gave nothing`() {
        ask()
        countDown()
        give("Ben", 14f)
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { saved shouldBe listOf(mapOf("Ben" to 7.0)) }
    }

    @Test
    fun `has nothing to save before anyone gives a score`() {
        ask()
        countDown()
        compose.onAllNodesWithText("Save").assertCountEquals(0)
    }

    @Test
    fun `skips the countdown when changing an earlier verdict`() {
        ask(before = mapOf("Ana" to 6.0))
        compose.onNodeWithContentDescription("Ana's score").assertExists()
    }
}
