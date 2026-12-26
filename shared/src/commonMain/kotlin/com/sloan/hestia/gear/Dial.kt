package com.sloan.hestia.gear

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay

/** Told faster than this, a Hue bridge can turn a room back on seconds after its slider reached zero. */
private val LIGHT_GAP = 300.milliseconds

/** How long to wait after this call before sending the next one from the same dial. */
val ServiceCall.gap: Duration get() = if (domain == "light") LIGHT_GAP else Duration.ZERO

/** Passes each value a dial [turns] to on to [send], at least [gap] apart. */
suspend fun <T> followDial(turns: ReceiveChannel<T>, gap: Duration, send: suspend (T) -> Unit) {
    for (turn in turns) {
        send(turn)
        delay(gap)
    }
}
