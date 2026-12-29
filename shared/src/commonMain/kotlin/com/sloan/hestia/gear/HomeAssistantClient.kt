package com.sloan.hestia.gear

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.http.takeFrom
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Longest a call may take. */
private val CALL_TIMEOUT = 30.seconds

/** The gear did not do what it was asked. The message is safe to show. */
class GearException(message: String) : Exception(message)

/** Whether Home Assistant can be reached. */
enum class Link { Connecting, Connected, TokenRejected }

/** Something that carries out [ServiceCall]s. */
interface Gear {
    /** Runs [call] and returns once it is done, or throws [GearException]. */
    suspend fun call(call: ServiceCall)

    /** Returns what [entityId] was when last heard from, or null when there is no such thing. */
    fun entity(entityId: String): Entity?
}

/** The last known state of one Home Assistant entity. [changedAt] is when [state] last became something else. */
class Entity(val state: String, private val attributes: JsonObject, val changedAt: Instant? = null) {
    fun number(name: String): Double? = primitive(name)?.doubleOrNull
    fun text(name: String): String? = primitive(name)?.contentOrNull
    fun flag(name: String): Boolean = primitive(name)?.booleanOrNull == true
    fun texts(name: String): List<String> = (attributes[name] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }

    private fun primitive(name: String) = attributes[name] as? JsonPrimitive
}

/** Keeps one WebSocket open to Home Assistant, mirrors its entities, and reconnects when it drops. */
class HomeAssistantClient(
    private val http: HttpClient,
    baseUrl: String,
    private val token: String,
    private val retryDelay: Duration = 3.seconds,
) : Gear {
    private val address = "${baseUrl.trimEnd('/').replaceFirst("http", "ws")}/api/websocket"
    private val lock = Mutex()
    private val waiting = mutableMapOf<Int, CompletableDeferred<JsonObject>>()
    private var lastId = 0
    private var socket: WebSocketSession? = null
    private var snapshotId = 0

    private val _entities = MutableStateFlow<Map<String, Entity>>(emptyMap())
    val entities: StateFlow<Map<String, Entity>> = _entities.asStateFlow()

    private val _link = MutableStateFlow(Link.Connecting)
    val link: StateFlow<Link> = _link.asStateFlow()

    /** Stays connected until [scope] ends or the token is rejected. */
    fun start(scope: CoroutineScope): Job = scope.launch {
        while (_link.value != Link.TokenRejected) {
            runConnection()
            delay(retryDelay)
        }
    }

    override fun entity(entityId: String) = _entities.value[entityId]

    override suspend fun call(call: ServiceCall) {
        if (changesNothing(call)) return
        ask("call_service") {
            put("domain", call.domain)
            put("service", call.service)
            call.entityId?.let { putJsonObject("target") { put("entity_id", it) } }
            putJsonObject("service_data") { call.data.forEach { (name, value) -> put(name, value.toJson()) } }
        }
    }

    /** Returns what any device has saved under [key], or null when there is nothing. */
    suspend fun load(key: String): JsonElement? =
        ask("frontend/get_system_data") { put("key", key) }?.jsonObject?.get("value").takeIf { it != JsonNull }

    /** Saves [value] under [key] for every device. */
    suspend fun save(key: String, value: JsonElement) {
        ask("frontend/set_system_data") {
            put("key", key)
            put("value", value)
        }
    }

    /** Sends a message of [type] and returns its result, or throws [GearException]. */
    private suspend fun ask(type: String, body: JsonObjectBuilder.() -> Unit): JsonElement? {
        val answer = CompletableDeferred<JsonObject>()
        val id = send(type, answer, body)
        try {
            val result = withTimeoutOrNull(CALL_TIMEOUT) { answer.await() }
                ?: throw GearException("Home Assistant took too long to answer")
            if (result["success"]?.jsonPrimitive?.booleanOrNull != true) {
                val reason = result["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                throw GearException(reason ?: "Home Assistant refused the request")
            }
            return result["result"]
        } finally {
            withContext(NonCancellable) { lock.withLock { waiting.remove(id) } }
        }
    }

    /**
     * The receiver stalls for 5 seconds when told to do what it already does. The projector gets every call,
     * because Home Assistant only polls it and what it says can be out of date.
     */
    private fun changesNothing(call: ServiceCall): Boolean {
        val entity = _entities.value[call.entityId] ?: return false
        return when {
            call.entityId != RECEIVER -> false
            call.service == "turn_on" -> entity.state == "on"
            call.service == "select_source" -> entity.text("source") == call.data["source"]
            call.service == "volume_set" -> entity.number("volume_level") == call.data["volume_level"]
            else -> false
        }
    }

    private suspend fun runConnection() {
        try {
            http.webSocket({ url.takeFrom(address) }) {
                for (frame in incoming) if (frame is Frame.Text) handle(this, frame.readText())
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        } finally {
            withContext(NonCancellable) { disconnected() }
        }
    }

    private suspend fun disconnected() = lock.withLock {
        socket = null
        if (_link.value != Link.TokenRejected) _link.value = Link.Connecting
        waiting.values.forEach { it.completeExceptionally(GearException("Lost the connection to Home Assistant")) }
    }

    private suspend fun handle(connection: WebSocketSession, frame: String) {
        val message = Json.parseToJsonElement(frame).jsonObject
        when (message["type"]?.jsonPrimitive?.content) {
            "auth_required" -> connection.send(
                buildJsonObject {
                    put("type", "auth")
                    put("access_token", token)
                }.toString(),
            )
            "auth_ok" -> {
                lock.withLock { socket = connection }
                send("subscribe_events") { put("event_type", "state_changed") }
                snapshotId = send("get_states")
            }
            "auth_invalid" -> {
                _link.value = Link.TokenRejected
                connection.close()
            }
            "event" -> message["event"]?.jsonObject?.get("data")?.jsonObject?.let(::applyChange)
            "result" -> {
                val id = message["id"]?.jsonPrimitive?.intOrNull ?: return
                if (id == snapshotId) applySnapshot(message) else lock.withLock { waiting[id] }?.complete(message)
            }
        }
    }

    private fun applySnapshot(message: JsonObject) {
        _entities.value = message.getValue("result").jsonArray.associate {
            it.jsonObject.getValue("entity_id").jsonPrimitive.content to it.jsonObject.toEntity()
        }
        _link.value = Link.Connected
    }

    private fun applyChange(change: JsonObject) {
        val id = change["entity_id"]?.jsonPrimitive?.content ?: return
        val entity = (change["new_state"] as? JsonObject)?.toEntity()
        _entities.update { if (entity == null) it - id else it + (id to entity) }
    }

    /** Home Assistant requires ids to arrive in rising order, so numbering and sending share a lock. */
    private suspend fun send(
        type: String,
        answer: CompletableDeferred<JsonObject>? = null,
        body: JsonObjectBuilder.() -> Unit = {},
    ): Int = lock.withLock {
        val open = socket ?: throw GearException("Home Assistant is not connected")
        val id = ++lastId
        if (answer != null) waiting[id] = answer
        open.send(
            buildJsonObject {
                put("id", id)
                put("type", type)
                body()
            }.toString(),
        )
        id
    }
}

private fun JsonObject.toEntity() = Entity(
    state = getValue("state").jsonPrimitive.content,
    attributes = this["attributes"] as? JsonObject ?: JsonObject(emptyMap()),
    changedAt = this["last_changed"]?.jsonPrimitive?.contentOrNull?.let(Instant::parseOrNull),
)

private fun Any?.toJson(): JsonElement = when (this) {
    is Number -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is List<*> -> JsonArray(map { it.toJson() })
    is Map<*, *> -> JsonObject(entries.associate { (name, value) -> name.toString() to value.toJson() })
    else -> JsonPrimitive(toString())
}
