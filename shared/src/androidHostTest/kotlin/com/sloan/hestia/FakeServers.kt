package com.sloan.hestia

import com.sloan.hestia.gear.FakeHomeAssistant
import com.sloan.hestia.gear.GOOGLE_TV_REMOTE
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest

/** One local server that plays Home Assistant and Jellyfin, each under its own path. */
internal class FakeServers : Dispatcher(), AutoCloseable {
    private val server = MockWebServer().also {
        it.dispatcher = this
        it.start()
    }
    val homeAssistant = server.url("/home").toString()
    val jellyfin = server.url("/jellyfin").toString()
    val home = FakeHomeAssistant("on", others = """,{"entity_id":"$GOOGLE_TV_REMOTE","state":"on"}""")

    /** The item the projector's Jellyfin app is playing. */
    @Volatile var playing: String? = null
        private set

    override fun close() = server.close()

    override fun dispatch(request: RecordedRequest): MockResponse = when (request.url.encodedPath) {
        "/home/api/websocket" -> MockResponse.Builder().webSocketUpgrade(home).build()
        "/jellyfin/Sessions" -> MockResponse(body = """[{"Id":"projector","DeviceName":"${Env.JELLYFIN_PROJECTOR}",
            "SupportsRemoteControl":true${playing?.let { ""","NowPlayingItem":{"Id":"$it","Name":"Ray Gunn"}""" }.orEmpty()}}]""")
        "/jellyfin/Sessions/projector/Playing" -> {
            playing = request.url.queryParameter("itemIds")
            MockResponse()
        }
        else -> MockResponse(code = 404)
    }
}
