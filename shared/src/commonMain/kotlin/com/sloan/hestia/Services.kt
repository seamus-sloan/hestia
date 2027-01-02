package com.sloan.hestia

import com.sloan.hestia.gear.HomeAssistantClient
import com.sloan.hestia.gear.Room
import com.sloan.hestia.gear.SamsungTv
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.gear.TvPicture
import com.sloan.hestia.gear.uncheckedHttp
import com.sloan.hestia.library.JellyfinClient
import com.sloan.hestia.requests.TMDB
import com.sloan.hestia.requests.TmdbClient
import com.sloan.hestia.youtube.Person
import io.ktor.client.HttpClient
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val HOME_ASSISTANT = Env.HOME_ASSISTANT_URL
const val JELLYFIN = Env.JELLYFIN_URL
const val SEERR = Env.SEERR_URL

/** The address outside the home of each server that has one, by its address at home. */
internal val EXTERNAL = mapOf(
    HOME_ASSISTANT to Env.HOME_ASSISTANT_EXTERNAL_URL,
    JELLYFIN to Env.JELLYFIN_EXTERNAL_URL,
    SEERR to Env.SEERR_EXTERNAL_URL,
).filterValues(String::isNotEmpty)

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

/** The clients behind a room's screen, which plays on [tv]. */
class Services(http: HttpClient, homeAssistantToken: String, jellyfinToken: String, val tv: Tv = Tv.Theater) {
    val home = HomeAssistantClient(http, HOME_ASSISTANT, homeAssistantToken)
    val jellyfin = JellyfinClient(http, JELLYFIN, jellyfinToken, tv.jellyfinName, controllable = tv != Tv.LivingRoom)
    /** Where the household's scores are kept, or null when the app was built without a TMDB account. */
    val scores = if (Env.TMDB_TOKEN.isNotEmpty() && Env.TMDB_SESSION.isNotEmpty()) TmdbClient(http, TMDB, Env.TMDB_TOKEN, Env.TMDB_SESSION) else null
    val picture = if (tv == Tv.Bedroom && Env.BEDROOM_TV_TOKEN.isNotEmpty()) {
        TvPicture(uncheckedHttp(), "${Env.BEDROOM_TV_URL.replaceFirst("http:", "https:")}:1516", Env.BEDROOM_TV_TOKEN)
    } else null
    val stage: Stage = when (tv) {
        Tv.Theater -> Theater(home, jellyfin)
        Tv.Bedroom -> Bedroom(home, SamsungTv(http, apps = "${Env.BEDROOM_TV_URL}:8001", casting = "${Env.BEDROOM_TV_URL}:8080"), jellyfin)
        Tv.LivingRoom -> LivingRoom(home, jellyfin)
    }
}
