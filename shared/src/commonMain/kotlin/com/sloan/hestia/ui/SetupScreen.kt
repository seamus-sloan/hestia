package com.sloan.hestia.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.SignIn
import kotlinx.coroutines.launch
import kotlinx.io.IOException

/** Asks for a Home Assistant token. */
@Composable
internal fun HomeAssistantSetup(onToken: (String) -> Unit) {
    var token by remember { mutableStateOf("") }
    fun finish() {
        if (token.isNotBlank()) onToken(token.trim())
    }
    SetupStep(
        "Connect Home Assistant",
        "In Home Assistant, open your profile, then Security, and create a long-lived access token. Paste it here.",
    ) {
        Field(token, { token = it }, "Access token", secret = true, onDone = ::finish)
        PillButton("Connect", ::finish)
    }
}

/** Signs in to [service] with a code entered somewhere else. [help] says where. */
@Composable
internal fun QuickConnectSetup(
    service: String,
    signIn: SignIn,
    help: String = "In Jellyfin, open your profile, choose Quick Connect, and enter the code shown here.",
    onSignedIn: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var digits by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    fun start() {
        scope.launch {
            try {
                problem = null
                val code = signIn.begin()
                digits = code.digits
                onSignedIn(signIn.finish(code))
            } catch (_: IOException) {
                digits = null
                problem = "$service didn't finish signing in. Try again."
            }
        }
    }
    SetupStep("Sign in to $service", help) {
        val code = digits
        if (code == null) PillButton("Get a code", ::start)
        else Heading(code, 56.sp)
        problem?.let { Label(it, maxLines = 3) }
    }
}

@Composable
private fun SetupStep(title: String, help: String, content: @Composable () -> Unit) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
    Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    Heading(title, 34.sp)
    StoryText(help, Modifier.widthIn(max = 480.dp), align = TextAlign.Center)
    Column(Modifier.widthIn(max = 480.dp), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) { content() }
}
