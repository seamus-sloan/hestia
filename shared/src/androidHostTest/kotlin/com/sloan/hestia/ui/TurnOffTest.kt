package com.sloan.hestia.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TurnOffTest {
    @get:Rule val compose = createComposeRule()
    private var timesOff = 0

    @Test
    fun `turns off on the second tap and not the first`() {
        compose.setContent { TurnOff({ timesOff++ }) { open -> PillButton("Turn off", open) } }

        compose.onNodeWithText("Turn off").performClick()
        compose.runOnIdle { timesOff shouldBe 0 }
        compose.onNodeWithText("Turn everything off").performClick()

        compose.runOnIdle { timesOff shouldBe 1 }
    }
}
