package com.sloan.hestia.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.sloan.hestia.library.Title
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TitlePosterTest {
    @get:Rule val compose = createComposeRule()
    private val marked = mutableListOf<Pair<String, Boolean>>()
    private var opened = 0

    private fun show(watched: Boolean) = compose.setContent {
        CompositionLocalProvider(LocalMarkWatched provides { id, now -> marked += id to now }) {
            TitlePoster(Title("m1", "Gifted", isSeries = false, watched = watched), null, Modifier.size(120.dp, 180.dp)) { opened++ }
        }
    }

    private fun hold() = compose.onNode(hasClickAction()).performTouchInput { longClick() }

    @Test
    fun `marks a title as watched after a hold`() {
        show(watched = false)
        hold()
        compose.onNodeWithText("Mark as watched").performClick()
        compose.runOnIdle { marked shouldBe listOf("m1" to true) }
    }

    @Test
    fun `offers to undo it on a watched title`() {
        show(watched = true)
        hold()
        compose.onNodeWithText("Mark as not watched").performClick()
        compose.runOnIdle { marked shouldBe listOf("m1" to false) }
    }

    @Test
    fun `opens nothing on a hold`() {
        show(watched = false)
        hold()
        compose.runOnIdle { opened shouldBe 0 }
    }
}
