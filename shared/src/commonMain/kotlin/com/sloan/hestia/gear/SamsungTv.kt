package com.sloan.hestia.gear

import com.sloan.hestia.send
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.appendPathSegments
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A TV that is off may never answer. */
private val ANSWER_TIMEOUT = 3.seconds

/** A TV that opens apps. Opening may throw [IOException], which a TV that has just woken does for a while. */
interface SmartTv {
    suspend fun isOn(): Boolean
    suspend fun isShowing(app: App): Boolean
    suspend fun open(app: App)

    /** Opens YouTube on the video with [id]. */
    suspend fun openVideo(id: String)
}

/** Talks to a Samsung TV itself, because Home Assistant can't open its apps. [apps] and [casting] are two of its ports. */
class SamsungTv(private val http: HttpClient, private val apps: String, private val casting: String) : SmartTv {
    private val App.id get() = when (this) {
        App.Jellyfin -> "AprZAARz4r.Jellyfin"
        App.YouTube -> "111299001912"
        App.Crunchyroll -> "3202302030097"
    }

    override suspend fun isOn() = ask("")?.get("device")?.jsonObject?.get("PowerState")?.jsonPrimitive?.contentOrNull == "on"

    override suspend fun isShowing(app: App) = ask("applications", app.id)?.get("visible")?.jsonPrimitive?.booleanOrNull == true

    override suspend fun open(app: App) {
        http.send(apps) {
            method = HttpMethod.Post
            url.appendPathSegments("api", "v2", "applications", app.id)
        }
    }

    override suspend fun openVideo(id: String) {
        http.send(casting) {
            method = HttpMethod.Post
            url.appendPathSegments("ws", "apps", "YouTube")
            header(HttpHeaders.Origin, "package:com.sloan.hestia")
            setBody("v=$id")
        }
    }

    private suspend fun ask(vararg path: String): JsonObject? = withTimeoutOrNull(ANSWER_TIMEOUT) {
        try {
            Json.parseToJsonElement(http.send(apps) { url.appendPathSegments("api", "v2", *path) }.bodyAsText()).jsonObject
        } catch (_: IOException) {
            null
        }
    }
}
