package com.sloan.hestia.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.library.Title
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1152dp-h688dp-land-186dpi")
class TitlesPageTest {
    @get:Rule val compose = createComposeRule()
    private val movies = List(60) { Title("m$it", "Movie $it", isSeries = false) }

    private fun show() = compose.setContent {
        Box(Modifier.padding(horizontal = Space.Roomy.margin)) { TitlesPage(Shelf.Movies, movies, { "" }, Tuck()) {} }
    }

    private val wall get() = compose.onNode(hasScrollToIndexAction())
    private val search get() = compose.onNodeWithContentDescription("Search movies")

    @Test
    fun `fits seven posters across on the tablet`() {
        show()
        val tops = compose.onAllNodes(hasClickAction() and hasText("Movie", substring = true)).fetchSemanticsNodes().map { it.boundsInRoot.top }

        tops.count { it == tops.first() } shouldBe 7
    }

    @Test
    fun `tucks the search away on a scroll down the wall`() {
        show()
        wall.performTouchInput { swipeUp() }

        search.assertIsNotDisplayed()
    }

    @Test
    fun `brings the search back on a scroll up`() {
        show()
        wall.performTouchInput { swipeUp() }
        wall.performTouchInput { swipeDown(startY = centerY, endY = centerY + 60) }

        search.assertIsDisplayed()
    }
}
