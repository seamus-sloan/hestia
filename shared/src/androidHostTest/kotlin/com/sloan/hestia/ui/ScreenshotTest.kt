package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0f))

@Config(qualifiers = "w874dp-h402dp-land-xhdpi")
class PhoneScreenshotTest : ScreenshotTest("phone")

@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class TabletScreenshotTest : ScreenshotTest("tablet")

/** Compares screens with their pictures in `screenshots/`. Record new ones with `recordRoborazziAndroidHostTest`. */
@RunWith(RobolectricTestRunner::class)
abstract class ScreenshotTest(private val device: String) {
    @get:Rule val compose = createComposeRule()

    private fun compare(name: String, screen: @Composable () -> Unit) {
        compose.setContent {
            TheaterTheme { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { screen() } }
        }
        compose.onRoot().captureRoboImage("src/androidHostTest/screenshots/$name-$device.png", options)
    }

    @Test
    fun `Home Assistant sign-in looks the same`() = compare("home-assistant-setup") { HomeAssistantSetup {} }
}
