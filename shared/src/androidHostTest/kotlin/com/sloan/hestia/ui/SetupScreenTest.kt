package com.sloan.hestia.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.sloan.hestia.PairingCode
import com.sloan.hestia.SignIn
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.io.IOException
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Approves a code on the first try. */
private val approvingSignIn = object : SignIn {
    override suspend fun begin() = PairingCode("123456", secret = "s3")
    override suspend fun finish(code: PairingCode) = "token for ${code.digits}"
}

private val unreachableSignIn = object : SignIn {
    override suspend fun begin() = throw IOException("no route to host")
    override suspend fun finish(code: PairingCode) = error("never begun")
}

@RunWith(RobolectricTestRunner::class)
class HomeAssistantSetupTest {
    @get:Rule val compose = createComposeRule()
    private val tokens = mutableListOf<String>()

    @Test
    fun `hands over a pasted token without the spaces around it`() {
        compose.setContent { HomeAssistantSetup { tokens += it } }

        compose.onNodeWithContentDescription("Access token").performTextInput("  abc.def\t")
        compose.onNodeWithText("Connect").performClick()

        tokens.shouldContainExactly("abc.def")
    }

    @Test
    fun `ignores a blank token`() {
        compose.setContent { HomeAssistantSetup { tokens += it } }

        compose.onNodeWithContentDescription("Access token").performTextInput("   ")
        compose.onNodeWithText("Connect").performClick()

        tokens.shouldBeEmpty()
    }
}

@RunWith(RobolectricTestRunner::class)
class QuickConnectSetupTest {
    @get:Rule val compose = createComposeRule()
    private val credentials = mutableListOf<String>()

    @Test
    fun `hands over the credential once the code is approved`() {
        compose.setContent { QuickConnectSetup("Jellyfin", approvingSignIn) { credentials += it } }

        compose.onNodeWithText("Get a code").performClick()

        compose.onNodeWithText("123456").assertExists()
        credentials.shouldContainExactly("token for 123456")
    }

    @Test
    fun `offers another try when the service can't be reached`() {
        compose.setContent { QuickConnectSetup("Jellyfin", unreachableSignIn) { credentials += it } }

        compose.onNodeWithText("Get a code").performClick()

        compose.onNodeWithText("Get a code").assertExists()
        compose.onNodeWithText("Jellyfin didn't finish signing in. Try again.").assertExists()
    }
}
