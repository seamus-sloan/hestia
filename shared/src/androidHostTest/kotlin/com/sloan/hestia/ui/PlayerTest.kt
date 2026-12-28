package com.sloan.hestia.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.sloan.hestia.library.NowPlaying
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.comparables.shouldBeGreaterThan
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlayheadTest {
    @get:Rule val compose = createComposeRule()
    private var film by mutableStateOf(NowPlaying("cat", "cat", "The Cat Returns", position = 0.minutes, length = 100.minutes))
    private val seeks = mutableListOf<Duration>()
    private lateinit var playhead: Playhead

    private fun show(movable: Boolean = true) = compose.setContent {
        playhead = rememberPlayhead(film) { seeks += it }
        SeekBar(film, playhead, Modifier.width(300.dp), movable)
    }

    @Test
    fun `stays put under a finger when it only shows the place`() {
        show(movable = false)

        compose.onNodeWithContentDescription("Place in the film").performTouchInput { swipeRight() }

        compose.runOnIdle { seeks.shouldBeEmpty() }
    }

    @Test
    fun `keeps the whole drag when the film moves on during it`() {
        show()
        val bar = compose.onNodeWithContentDescription("Place in the film")

        bar.performTouchInput { down(Offset(0f, centerY)); moveBy(Offset(width * 0.5f, 0f)) }
        film = film.copy(position = 3.seconds)
        compose.waitForIdle()
        bar.performTouchInput { moveBy(Offset(width * 0.25f, 0f)); up() }

        compose.runOnIdle { seeks.single() shouldBeGreaterThan 60.minutes }
    }

    @Test
    fun `skips again from where the last press went`() {
        film = film.copy(position = 60.seconds)
        show()

        compose.runOnIdle { playhead.skip((-10).seconds) }
        compose.runOnIdle { playhead.skip((-10).seconds) }

        compose.runOnIdle { seeks.shouldContainExactly(50.seconds, 40.seconds) }
    }
}
