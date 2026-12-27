package com.sloan.hestia.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    private fun show(state: String, vararg options: String) {
        val projector = Entity(state, JsonObject(mapOf("options" to JsonArray(options.map(::JsonPrimitive)))))
        compose.setContent { PictureMenu(TheaterState(entities = mapOf(Env.PROJECTOR_PICTURE to projector))) { picked += it } }
    }

    @Test
    fun `picks a mode by the projector's own name`() {
        show("Standard", "Standard", "FILMMAKER MODE")
        compose.onNodeWithContentDescription("Picture, Standard").performClick()
        compose.onNodeWithText("Filmmaker").performClick()
        compose.runOnIdle { picked shouldBe listOf("FILMMAKER MODE") }
    }

    @Test
    fun `stays and says what to do while the projector is off`() {
        show("unavailable")
        compose.onNodeWithContentDescription("Picture").performClick()
        compose.onNodeWithText("Turn it on to change the picture").assertIsDisplayed()
    }
}
