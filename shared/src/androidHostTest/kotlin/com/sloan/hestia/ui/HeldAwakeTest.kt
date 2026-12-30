package com.sloan.hestia.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HeldAwakeTest {
    @get:Rule val compose = createComposeRule()
    private var touches by mutableIntStateOf(0)
    private var held = false

    @Before
    fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent { HeldAwake(touches) { held = it } }
    }

    /** Lets the last change show, which takes a frame or two, before the [time] passes. */
    private fun pass(time: Duration) {
        Snapshot.sendApplyNotifications()
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.advanceTimeBy(time.inWholeMilliseconds)
    }

    @Test
    fun `lets go 45 seconds after the last touch`() {
        pass(30.seconds)
        touches++
        pass(30.seconds)
        held shouldBe true

        pass(16.seconds)
        held shouldBe false
    }

    @Test
    fun `holds again at a touch`() {
        pass(46.seconds)

        touches++
        pass(1.seconds)

        held shouldBe true
    }
}
