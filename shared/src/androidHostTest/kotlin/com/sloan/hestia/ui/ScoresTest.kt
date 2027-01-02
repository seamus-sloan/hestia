package com.sloan.hestia.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sloan.hestia.requests.Ratings
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScoresTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `shows TMDB's score beside IMDb's`() {
        compose.setContent { Scores(Ratings(imdb = 6.6, tmdb = 6.5), imdbId = null) }

        compose.onNodeWithText("TMDB").assertIsDisplayed()
    }

    @Test
    fun `shows our score where nobody else has one and lets a tap change it`() {
        var asked = 0
        compose.setContent { Scores(Ratings(), imdbId = null, ours = 7.5) { asked++ } }

        compose.onNodeWithText("7.5").performClick()

        compose.runOnIdle { asked shouldBe 1 }
    }
}
