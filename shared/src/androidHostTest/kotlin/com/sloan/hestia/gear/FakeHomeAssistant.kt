package com.sloan.hestia.gear

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * Speaks Home Assistant's WebSocket protocol for a receiver, a projector and whatever [others] adds, as the JSON
 * `get_states` returns. It refuses to turn anything off.
 */
internal class FakeHomeAssistant(private val receiverState: String, private val others: String = "") : WebSocketListener() {
    val calls = CopyOnWriteArrayList<JsonObject>()
    private val kept = ConcurrentHashMap<JsonElement, JsonElement>()
    lateinit var socket: WebSocket

    override fun onOpen(webSocket: WebSocket, response: Response) {
        socket = webSocket
        webSocket.send("""{"type":"auth_required"}""")
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        val message = Json.parseToJsonElement(text).jsonObject
        val id = message["id"]
        when (message.getValue("type").jsonPrimitive.content) {
            "auth" -> {
                val accepted = message["access_token"]?.jsonPrimitive?.content == "good-token"
                webSocket.send(if (accepted) """{"type":"auth_ok"}""" else """{"type":"auth_invalid"}""")
            }
            "get_states" -> webSocket.send(
                """{"id":$id,"type":"result","success":true,"result":[
                    {"entity_id":"$RECEIVER","state":"$receiverState",
                        "attributes":{"volume_level":0.41,"source":"TV Audio"}},
                    {"entity_id":"$PROJECTOR","state":"on","attributes":{"source":"Home"},
                        "last_changed":"2026-12-25T21:00:00+00:00"}$others]}""",
            )
            "call_service" -> {
                calls += message
                val service = message.getValue("service").jsonPrimitive.content
                webSocket.send(
                    if (service != "turn_off") """{"id":$id,"type":"result","success":true,"result":null}"""
                    else """{"id":$id,"type":"result","success":false,"error":{"message":"projector_asleep"}}""",
                )
            }
            "frontend/get_system_data" ->
                webSocket.send("""{"id":$id,"type":"result","success":true,"result":{"value":${kept[message["key"]] ?: "null"}}}""")
            "frontend/set_system_data" -> {
                kept[message.getValue("key")] = message.getValue("value")
                webSocket.send("""{"id":$id,"type":"result","success":true,"result":null}""")
            }
            else -> webSocket.send("""{"id":$id,"type":"result","success":true,"result":null}""")
        }
    }

    fun reportReceiver(state: String) {
        socket.send(
            """{"id":1,"type":"event","event":{"data":{"entity_id":"$RECEIVER",
                "new_state":{"entity_id":"$RECEIVER","state":"$state","attributes":{}}}}}""",
        )
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        webSocket.close(code, null)
    }
}
