package com.sloan.hestia.gear

import com.sloan.hestia.json
import com.sloan.hestia.send
import io.ktor.client.HttpClient
import io.ktor.client.request.accept
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private val ANSWER_TIMEOUT = 5.seconds

/** How a TV shows a picture. [id] is Samsung's name for it. */
enum class PictureMode(internal val id: String) {
    Filmmaker("FilmmakerMode"),
    Movie("Movie"),
    Standard("Standard"),
    Dynamic("Dynamic"),
}

/**
 * Makes a client that doesn't check who it talks to. A Samsung TV signs its own certificate and changes it now and then.
 * shortcut: only for a TV on the home network, never give it an address outside
 */
internal expect fun uncheckedHttp(): HttpClient

/** Reads and changes a Samsung TV's picture mode. The owner of [token] was let in on the TV's own screen. */
class TvPicture(private val http: HttpClient, private val address: String, private val token: String) {
    /** Returns the mode it is in, or null when the TV is off or in one the app doesn't know. */
    suspend fun mode(): PictureMode? = withTimeoutOrNull(ANSWER_TIMEOUT) {
        try {
            ask(null)
        } catch (_: IOException) {
            null
        }
    }

    suspend fun switchTo(mode: PictureMode) {
        if (withTimeoutOrNull(ANSWER_TIMEOUT) { ask(mode) } != mode) throw GearException("The TV didn't change its picture")
    }

    private suspend fun ask(mode: PictureMode?): PictureMode? {
        val question = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", "pictureModeControl")
            putJsonObject("params") {
                put("AccessToken", token)
                mode?.let { put("pictureMode", it.id) }
            }
        }
        val answer = http.send(address) {
            method = HttpMethod.Post
            accept(ContentType.Application.Json)
            json(question)
        }.bodyAsText()
        val id = Json.parseToJsonElement(answer).jsonObject["result"]?.jsonObject?.get("pictureMode")?.jsonPrimitive?.contentOrNull
        return PictureMode.entries.find { it.id == id }
    }
}
