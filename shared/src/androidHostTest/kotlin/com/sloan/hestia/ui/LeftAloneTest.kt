package com.sloan.hestia.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LeftAloneTest {
    @get:Rule val compose = createComposeRule()
    private var touches by mutableIntStateOf(0)
    private var playing by mutableStateOf(false)
    private var leftAlone = false

    @Before
    fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent { LeftAlone(touches, playing) { leftAlone = it } }
    }

    /** Lets the last change show, which takes a frame or two, before the [time] passes. */
    private fun pass(time: Duration) {
        Snapshot.sendApplyNotifications()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.advanceTimeBy(time.inWholeMilliseconds)
    }

    @Test
    fun `starts half an hour after the last touch`() {
        pass(20.minutes)
        touches++
        pass(20.minutes)
        leftAlone shouldBe false

        pass(11.minutes)
        leftAlone shouldBe true
    }

    @Test
    fun `ends at a touch`() {
        pass(31.minutes)

        touches++
        pass(1.minutes)

        leftAlone shouldBe false
    }

    @Test
    fun `waits for what is playing to end`() {
        playing = true
        pass(120.minutes)
        leftAlone shouldBe false

        playing = false
        pass(31.minutes)
        leftAlone shouldBe true
    }
}
