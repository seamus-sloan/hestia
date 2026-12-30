package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.sloan.hestia.AboutViewModel
import com.sloan.hestia.CredentialStore
import com.sloan.hestia.Credentials
import com.sloan.hestia.JELLYFIN
import com.sloan.hestia.JellyfinSignIn
import com.sloan.hestia.SEERR
import com.sloan.hestia.SeerrSignIn
import com.sloan.hestia.Services
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.approvedBy
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.library.FilmingPlaces
import com.sloan.hestia.library.JellyfinClient
import com.sloan.hestia.requests.RequestsViewModel
import com.sloan.hestia.requests.SeerrClient
import com.sloan.hestia.theaterHttp

/**
 * The whole app. Asks for whatever sign-in [store] is missing, then shows the theater. [onLeftAlone] learns when nobody
 * needs the screen any more, and when somebody does again. [onHeldAwake] learns when a touch should keep the screen from
 * dimming, and when that has worn off.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun HestiaApp(
    store: CredentialStore,
    volumeButtons: VolumeButtons = VolumeButtons(),
    onLeftAlone: (Boolean) -> Unit = {},
    onHeldAwake: (Boolean) -> Unit = {},
) = TheaterTheme {
    val http = remember { theaterHttp() }
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context).components { add(KtorNetworkFetcherFactory(http)) }.build()
    }
    var credentials by remember { mutableStateOf(store.load()) }
    fun keep(change: Credentials.() -> Credentials) {
        credentials = store.load().change().also(store::save)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val homeToken = credentials.homeAssistantToken
        val jellyfinToken = credentials.jellyfinToken
        if (homeToken == null || jellyfinToken == null) Glow(loudness = 0.3f)
        when {
            homeToken == null -> HomeAssistantSetup { keep { copy(homeAssistantToken = it) } }
            jellyfinToken == null -> QuickConnectSetup("Jellyfin", remember { JellyfinSignIn(http, JELLYFIN) }) {
                keep { copy(jellyfinToken = it) }
            }
            else -> {
                // Seerr takes Jellyfin's word for who this is, so nobody ever signs in to it by hand.
                val seerr = remember(jellyfinToken) {
                    SeerrClient(http, SEERR, credentials.seerrCookie) {
                        SeerrSignIn(http, SEERR).approvedBy(JellyfinClient(http, JELLYFIN, jellyfinToken)).also { keep { copy(seerrCookie = it) } }
                    }
                }
                TheaterScreen(
                    room = credentials.room,
                    goToRoom = { keep { copy(room = it) } },
                    // shortcut: a room left behind keeps listening until the app closes, clear it once there are more than a few
                    viewModel = viewModel(key = "${credentials.tv}$homeToken$jellyfinToken".hashCode().toString()) {
                        TheaterViewModel(Services(http, homeToken, jellyfinToken, credentials.tv))
                    },
                    aboutViewModel = viewModel(key = "about${jellyfinToken.hashCode()}") {
                        AboutViewModel(JellyfinClient(http, JELLYFIN, jellyfinToken), seerr, FilmingPlaces(http))
                    },
                    requestsViewModel = viewModel(key = "requests${jellyfinToken.hashCode()}") { RequestsViewModel(seerr) },
                    signIn = SignInAgain(
                        homeAssistant = { keep { copy(homeAssistantToken = null) } },
                        jellyfin = { keep { copy(jellyfinToken = null) } },
                    ),
                    volumeButtons = volumeButtons,
                    onLeftAlone = onLeftAlone,
                    onHeldAwake = onHeldAwake,
                    youTube = { onPlay ->
                        YouTubePage(http, credentials.youTube, { keep { copy(youTube = it) } }, onPlay)
                    },
                )
            }
        }
    }
}

/** The screen this device controls. A room without one still needs the lights. */
private val Credentials.tv get() = room.tv ?: Tv.Theater
