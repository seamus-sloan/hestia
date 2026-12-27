package com.sloan.hestia.gear

import android.annotation.SuppressLint
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

internal actual fun uncheckedHttp(): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            sslSocketFactory(SSLContext.getInstance("TLS").apply { init(null, arrayOf(Anyone), null) }.socketFactory, Anyone)
            hostnameVerifier { _, _ -> true }
        }
    }
}

@SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
private object Anyone : X509TrustManager {
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
    override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
}
