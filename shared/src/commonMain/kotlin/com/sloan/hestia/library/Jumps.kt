package com.sloan.hestia.library

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

/** Jellyfin on the projector ignores whatever it is told while it makes a jump. */
private val JUMP_TIME = 1.5.seconds
private val PAUSE_TIME = 500.milliseconds

/** Moves the film to where a finger asks. The projector plays a paused film once it has jumped, so this pauses it again. */
class Jumps(private val jellyfin: ProjectorPlayer) {
    private val targets = Channel<Duration>(Channel.CONFLATED)
    private var staysPaused = false

    var underWay = false
        private set

    fun jumpTo(position: Duration) {
        targets.trySend(position)
    }

    /** Changes whether the film is paused after the jump under way. Returns false when there is none. */
    fun togglePause(): Boolean {
        if (underWay) staysPaused = !staysPaused
        return underWay
    }

    /** Makes each jump inside [attempt], skipping places that newer ones have replaced. */
    suspend fun follow(attempt: suspend (suspend () -> Unit) -> Unit) {
        for (target in targets) {
            attempt { jellyfin.projector()?.let { jump(it, target) } }
            underWay = false
        }
    }

    private suspend fun jump(player: Player, first: Duration) {
        staysPaused = player.nowPlaying?.paused == true
        underWay = true
        var target: Duration? = first
        while (target != null) {
            jellyfin.seek(player, target)
            delay(JUMP_TIME)
            target = targets.tryReceive().getOrNull()
        }
        if (staysPaused) {
            jellyfin.pause(player)
            delay(PAUSE_TIME)
        }
    }
}
