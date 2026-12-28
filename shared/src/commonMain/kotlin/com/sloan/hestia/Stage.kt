package com.sloan.hestia

import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Mode
import kotlin.time.Duration

/** A room's screen and everything around it, run as one thing. */
interface Stage {
    suspend fun switchTo(mode: Mode)

    /** Turns off everything but the lights. */
    suspend fun turnScreenOff() = switchTo(Mode.Off)

    /** Gets the room ready, starts an item from the library [from] into it, and returns once it is playing. */
    suspend fun play(itemId: String, from: Duration = Duration.ZERO)

    /** Gets the room ready, opens a video's [address], and returns once it is on the screen. */
    suspend fun watch(address: String)

    suspend fun open(app: App)
}
