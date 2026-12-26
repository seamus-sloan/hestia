package com.sloan.hestia

import com.sloan.hestia.library.JellyfinClient
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private val CHECK_EVERY = 2.seconds
private const val THIS_DEVICE =
    """MediaBrowser Client="Hestia", Device="Hestia", DeviceId="hestia", Version="0.1.0""""

/** A code to approve in Jellyfin under Quick Connect. */
class PairingCode(val digits: String, internal val secret: String)

/** Signs in without a password. Every call may throw [IOException]. */
interface SignIn {
    suspend fun begin(): PairingCode

    /** Waits until [code] is approved and returns the credential to keep. */
    suspend fun finish(code: PairingCode): String
}

/** Gets a Jellyfin access token. */
class JellyfinSignIn(
    private val http: HttpClient,
    private val server: String,
    private val checkEvery: Duration = CHECK_EVERY,
) : SignIn {
    override suspend fun begin(): PairingCode {
        val answer = http.send(server) {
            method = HttpMethod.Post
            url { appendPathSegments("QuickConnect", "Initiate") }
            header(HttpHeaders.Authorization, THIS_DEVICE)
        }.bodyAsText().asObject()
        return PairingCode(answer.text("Code"), answer.text("Secret"))
    }

    override suspend fun finish(code: PairingCode): String {
        waitFor(checkEvery) {
            http.send(server) {
                url {
                    appendPathSegments("QuickConnect", "Connect")
                    parameters.append("secret", code.secret)
                }
            }.bodyAsText().asObject().flag("Authenticated")
        }
        return http.send(server) {
            method = HttpMethod.Post
            url { appendPathSegments("Users", "AuthenticateWithQuickConnect") }
            header(HttpHeaders.Authorization, THIS_DEVICE)
            json(buildJsonObject { put("Secret", code.secret) })
        }.bodyAsText().asObject().text("AccessToken")
    }
}

/** Gets a Seerr session cookie. Seerr passes the code on to Jellyfin. */
class SeerrSignIn(
    private val http: HttpClient,
    private val server: String,
    private val checkEvery: Duration = CHECK_EVERY,
) : SignIn {
    override suspend fun begin(): PairingCode {
        val answer = http.send(server) {
            method = HttpMethod.Post
            url { quickConnect("initiate") }
        }.bodyAsText().asObject()
        return PairingCode(answer.text("code"), answer.text("secret"))
    }

    override suspend fun finish(code: PairingCode): String {
        waitFor(checkEvery) {
            http.send(server) {
                url {
                    quickConnect("check")
                    parameters.append("secret", code.secret)
                }
            }.bodyAsText().asObject().flag("authenticated")
        }
        val session = http.send(server) {
            method = HttpMethod.Post
            url { quickConnect("authenticate") }
            json(buildJsonObject { put("secret", code.secret) })
        }
        return session.headers[HttpHeaders.SetCookie]?.substringBefore(';') ?: throw IOException("Seerr sent no session")
    }

    private fun URLBuilder.quickConnect(step: String) =
        appendPathSegments("api", "v1", "auth", "jellyfin", "quickconnect", step)
}

/** Signs in without anyone typing the code, by having [jellyfin] approve it. */
suspend fun SignIn.approvedBy(jellyfin: JellyfinClient): String {
    val code = begin()
    jellyfin.approve(code.digits)
    return finish(code)
}

private suspend fun waitFor(checkEvery: Duration, isApproved: suspend () -> Boolean) {
    while (!isApproved()) delay(checkEvery)
}

private fun String.asObject() = Json.parseToJsonElement(this).jsonObject
private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content
private fun JsonObject.flag(name: String) = this[name]?.jsonPrimitive?.booleanOrNull == true
