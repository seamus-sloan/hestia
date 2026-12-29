package com.sloan.hestia

import com.sloan.hestia.library.NowPlaying
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A film can leave the screen for a moment, and the next episode takes its time to start by itself. */
private val FILM_GONE_AFTER = 6.seconds
private val EPISODE_GONE_AFTER = 20.seconds

/** After a longer pause between two looks, such as a phone in a pocket, what changed is old news. */
private val AWAY_AFTER = 1.minutes

/** A moment a movie theater would touch its lights. */
sealed interface Cue {
    data object Start : Cue

    /** The credits of [film] have started, or it has left the screen. */
    data class End(val film: NowPlaying) : Cue
}

/** Tells when films start and end from regular looks at the screen. Episodes that follow each other count as one film. */
class FilmWatch {
    private var film: NowPlaying? = null
    private var lastLook: Instant? = null
    private var lastSeen = Instant.DISTANT_PAST
    private var ended = false

    /** Looks at what is on the screen [now]. Credits start at [creditsAt], which is null when unknown or when another episode follows. */
    fun see(now: NowPlaying?, creditsAt: Duration?, at: Instant): Cue? {
        val before = film
        val wasAway = lastLook?.let { at - it > AWAY_AFTER } ?: true
        lastLook = at
        if (now != null) lastSeen = at
        if (wasAway) {
            film = now
            ended = false
            return null
        }
        if (now == null) {
            if (before == null || at - lastSeen < if (before.isEpisode) EPISODE_GONE_AFTER else FILM_GONE_AFTER) return null
            film = null
            return Cue.End(before).takeIf { !ended }
        }
        film = now
        val inCredits = creditsAt != null && now.position >= creditsAt
        val startsOver = ended && (now.itemId != before?.itemId || (creditsAt != null && !inCredits))
        if (before?.artId != now.artId || startsOver) {
            ended = false
            return Cue.Start
        }
        if (!inCredits || ended) return null
        ended = true
        return Cue.End(now)
    }
}
