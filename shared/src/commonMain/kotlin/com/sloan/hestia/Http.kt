package com.sloan.hestia

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.URLBuilder
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration.Companion.seconds

/** The HTTP client every server is reached through. Pings notice a dead WebSocket within seconds. */
fun theaterHttp() = HttpClient {
    install(WebSockets) { pingIntervalMillis = 15.seconds.inWholeMilliseconds }
}

/** A server answered, but not with a success. */
class StatusException(server: String, val status: Int) : IOException("$server answered $status")

/** Sends a request to [server] and returns the answer, or throws [StatusException] when it is not a success. */
internal suspend fun HttpClient.send(
    server: String,
    configure: HttpRequestBuilder.() -> Unit,
): HttpResponse {
    val response = request {
        url.takeFrom(server)
        configure()
    }
    if (!response.status.isSuccess()) throw StatusException(server, response.status.value)
    return response
}

internal fun HttpRequestBuilder.json(body: JsonObject) {
    contentType(ContentType.Application.Json)
    setBody(body.toString())
}

internal fun buildUrl(server: String, address: URLBuilder.() -> Unit) = URLBuilder(server).apply(address).buildString()
