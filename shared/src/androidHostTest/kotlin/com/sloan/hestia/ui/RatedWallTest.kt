package com.sloan.hestia.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sloan.hestia.Verdict
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.Wanted
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RatedWallTest {
    @get:Rule val compose = createComposeRule()
    private val dune = Wanted(1, false, "Dune", 2021, "", null, null, Availability.Missing)
    private val opened = mutableListOf<Wanted>()

    private fun show(rated: List<Verdict>) = compose.setContent { RatedWall(rated) { opened += it } }

    @Test
    fun `opens a title from its poster`() {
        show(listOf(Verdict(dune, 8.5)))
        compose.onNodeWithText("Dune").performClick()
        compose.runOnIdle { opened shouldBe listOf(dune) }
    }

    @Test
    fun `shows the score on the poster`() {
        show(listOf(Verdict(dune, 8.5)))
        compose.onNodeWithText("8.5").assertIsDisplayed()
    }

    @Test
    fun `says so while nothing is rated`() {
        show(emptyList())
        compose.onNodeWithText("Nothing rated yet").assertIsDisplayed()
    }
}
