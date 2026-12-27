package com.sloan.hestia.gear

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSessionAuthChallengeUseCredential
import platform.Foundation.create
import platform.Foundation.serverTrust

@OptIn(ExperimentalForeignApi::class)
internal actual fun uncheckedHttp(): HttpClient = HttpClient(Darwin) {
    engine {
        handleChallenge { _, _, challenge, answer ->
            answer(NSURLSessionAuthChallengeUseCredential, NSURLCredential.create(trust = challenge.protectionSpace.serverTrust))
        }
    }
}
