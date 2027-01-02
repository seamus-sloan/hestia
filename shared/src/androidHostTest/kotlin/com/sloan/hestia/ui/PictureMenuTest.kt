package com.sloan.hestia.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.sloan.hestia.Env
import com.sloan.hestia.TheaterState
import com.sloan.hestia.gear.Entity
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PictureMenuTest {
    @get:Rule val compose = createComposeRule()
    private val picked = mutableListOf<String>()
    private val dimmedTo = mutableListOf<Int>()

    private fun show(state: String, vararg options: String, laser: String = "unavailable") {
        val entities = mapOf(
            Env.PROJECTOR_PICTURE to Entity(state, JsonObject(mapOf("options" to JsonArray(options.map(::JsonPrimitive))))),
            Env.PROJECTOR_BRIGHTNESS to Entity(laser, JsonObject(mapOf("max" to JsonPrimitive(10)))),
        )
        compose.setContent { PictureMenu(TheaterState(entities = entities), { picked += it }) { dimmedTo += it } }
    }

    @Test
    fun `picks a mode by the projector's own name`() {
        show("Standard", "Standard", "FILMMAKER MODE")
        compose.onNodeWithContentDescription("Picture, Standard").performClick()
        compose.onNodeWithText("Filmmaker").performClick()
        compose.runOnIdle { picked shouldBe listOf("FILMMAKER MODE") }
    }

    @Test
    fun `dims the projector from its brightness slider`() {
        show("Standard", "Standard", laser = "8")
        compose.onNodeWithContentDescription("Picture, Standard").performClick()
        compose.onNodeWithContentDescription("Brightness").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        compose.runOnIdle { dimmedTo shouldBe listOf(0) }
    }

    @Test
    fun `stays and says what to do while the projector is off`() {
        show("unavailable")
        compose.onNodeWithContentDescription("Picture").performClick()
        compose.onNodeWithText("Turn it on to change the picture").assertIsDisplayed()
    }
}
