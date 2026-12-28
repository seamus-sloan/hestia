package com.sloan.hestia

import io.ktor.client.HttpClient
import io.ktor.client.request.head
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSecure
import io.ktor.http.isWebsocket
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

/** Leaving the house shows only when an address stops answering, so an answer counts for a short while. */
private val TRUSTED_FOR = 10.seconds
private val ANSWER_TIMEOUT = 5.seconds

/** One server with an address at [home] and an [external] one. Whichever answers [http] first is used. */
internal class TwoAddresses(private val http: HttpClient, private val home: Url, private val external: Url) {
    private class Answer(val address: Url) {
        private val at = TimeSource.Monotonic.markNow()
        val isFresh get() = at.elapsedNow() < TRUSTED_FOR
    }

    private val lock = Mutex()
    private var last: Answer? = null

    /** Returns the address to use now, which is [home] when neither answers. */
    suspend fun pick(): Url = lock.withLock {
        val answer = last?.takeIf { it.isFresh } ?: firstToAnswer()?.let(::Answer)
        last = answer
        answer?.address ?: home
    }

    /** Makes the next [pick] ask again. */
    fun forget() {
        last = null
    }

    private suspend fun firstToAnswer(): Url? = withTimeoutOrNull(ANSWER_TIMEOUT) {
        channelFlow {
            for (address in listOf(home, external)) launch { if (answers(address)) send(address) }
        }.firstOrNull()
    }

    private suspend fun answers(address: Url) = try {
        http.head(address)
        true
    } catch (_: IOException) {
        false
    }
}

/** Points this at the server at [address] and keeps the rest, a WebSocket included. */
internal fun URLBuilder.moveTo(address: Url) {
    protocol = when {
        !protocol.isWebsocket() -> address.protocol
        address.protocol.isSecure() -> URLProtocol.WSS
        else -> URLProtocol.WS
    }
    host = address.host
    port = address.port
}
