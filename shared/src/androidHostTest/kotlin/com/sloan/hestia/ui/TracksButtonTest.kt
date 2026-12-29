package com.sloan.hestia.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TracksButtonTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `picks the track that is tapped`() {
        val picked = mutableListOf<Int>()
        compose.setContent {
            TracksButton(Icons.Music, "Sound track", 52.dp, listOf(1 to "English - 7.1", 2 to "English - 5.1"), active = 1) { picked += it }
        }

        compose.onNodeWithContentDescription("Sound track").performClick()
        compose.onNodeWithText("English - 5.1").performClick()

        compose.runOnIdle { picked shouldBe listOf(2) }
    }
}
