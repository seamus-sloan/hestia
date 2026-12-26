package com.sloan.hestia.youtube

import com.sloan.hestia.Env
import com.sloan.hestia.PairingCode
import com.sloan.hestia.SignIn
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ParametersBuilder
import io.ktor.http.parameters
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val GOOGLE_ACCOUNTS = "https://oauth2.googleapis.com"
private const val READ_YOUTUBE = "https://www.googleapis.com/auth/youtube.readonly"
private const val DEVICE_GRANT = "urn:ietf:params:oauth:grant-type:device_code"
private val STILL_WAITING = setOf("authorization_pending", "slow_down")

/** This app's identity at Google. */
class GoogleClient(val id: String, val secret: String)

internal val GOOGLE_CLIENT = GoogleClient(Env.GOOGLE_CLIENT_ID, Env.GOOGLE_CLIENT_SECRET)

/** Gets a Google refresh token that can read one person's YouTube. The code is entered at google.com/device. */
class GoogleSignIn(
    private val http: HttpClient,
    private val client: GoogleClient,
    private val server: String = GOOGLE_ACCOUNTS,
    private val checkEvery: Duration = 5.seconds,
) : SignIn {
    override suspend fun begin(): PairingCode {
        val answer = post("device/code") {
            append("client_id", client.id)
            append("scope", READ_YOUTUBE)
        }
        return PairingCode(answer.userCode ?: throw answer.failure(), answer.deviceCode ?: throw answer.failure())
    }

    override suspend fun finish(code: PairingCode): String {
        while (true) {
            val answer = post("token") {
                append("client_id", client.id)
                append("client_secret", client.secret)
                append("device_code", code.secret)
                append("grant_type", DEVICE_GRANT)
            }
            answer.refreshToken?.let { return it }
            if (answer.error !in STILL_WAITING) throw answer.failure()
            delay(checkEvery)
        }
    }

    /** Exchanges [refreshToken] for an access token that lasts about an hour. */
    suspend fun accessToken(refreshToken: String): String {
        val answer = post("token") {
            append("client_id", client.id)
            append("client_secret", client.secret)
            append("refresh_token", refreshToken)
            append("grant_type", "refresh_token")
        }
        return answer.accessToken ?: throw answer.failure()
    }

    private suspend fun post(path: String, fields: ParametersBuilder.() -> Unit): Answer {
        val body = http.submitForm("${server.trimEnd('/')}/$path", parameters(fields)).bodyAsText()
        return JSON.decodeFromString(body)
    }

    private fun Answer.failure() = if (error == "invalid_grant") SignedOutException() else IOException("Google said $error")

    @Serializable
    private class Answer(
        @SerialName("user_code") val userCode: String? = null,
        @SerialName("device_code") val deviceCode: String? = null,
        @SerialName("access_token") val accessToken: String? = null,
        @SerialName("refresh_token") val refreshToken: String? = null,
        val error: String? = null,
    )

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

/** Google no longer accepts this person's sign-in, so they have to sign in again. */
class SignedOutException : IOException("Signed out of Google")
