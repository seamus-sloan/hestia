package com.sloan.hestia

import com.sloan.hestia.gear.HomeAssistantClient
import com.sloan.hestia.gear.Room
import com.sloan.hestia.library.JellyfinClient
import com.sloan.hestia.youtube.Person
import io.ktor.client.HttpClient
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val HOME_ASSISTANT = Env.HOME_ASSISTANT_URL
const val JELLYFIN = Env.JELLYFIN_URL
const val SEERR = Env.SEERR_URL

/** What this device remembers: what it signs in with, null until it has, and the [room] it is used in. */
@Serializable
data class Credentials(
    val homeAssistantToken: String? = null,
    val jellyfinToken: String? = null,
    val seerrCookie: String? = null,
    val youTube: List<Person> = emptyList(),
    val room: Room = Room.Theater,
)

/** Keeps [Credentials] in whatever private storage the platform hands it. */
class CredentialStore(private val read: () -> String?, private val write: (String) -> Unit) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun load(): Credentials = read()?.let { json.decodeFromString<Credentials>(it) } ?: Credentials()

    fun save(credentials: Credentials) = write(json.encodeToString(credentials))
}

/** The clients behind the theater screen. */
class Services(http: HttpClient, homeAssistantToken: String, jellyfinToken: String) {
    val home = HomeAssistantClient(http, HOME_ASSISTANT, homeAssistantToken)
    val jellyfin = JellyfinClient(http, JELLYFIN, jellyfinToken)
    val theater = Theater(home, jellyfin)
}
