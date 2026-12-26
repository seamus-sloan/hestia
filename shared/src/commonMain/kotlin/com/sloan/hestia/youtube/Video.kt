package com.sloan.hestia.youtube

import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.Serializable

data class Video(
    val id: String,
    val title: String,
    val channel: String,
    val published: Instant,
    val length: Duration,
    val thumbnailUrl: String?,
    /** The largest picture there is, for filling a screen. */
    val artUrl: String?,
) {
    val address get() = "https://www.youtube.com/watch?v=$id"
}

data class Profile(val name: String, val pictureUrl: String?)

/** Someone who signed in to YouTube on this device. */
@Serializable
data class Person(val name: String, val pictureUrl: String?, val refreshToken: String)

/** Says how long ago a video came out, the way YouTube does. */
fun age(published: Instant, now: Instant): String {
    val passed = now - published
    val (count, unit) = when {
        passed.inWholeDays >= 365 -> passed.inWholeDays / 365 to "year"
        passed.inWholeDays >= 30 -> passed.inWholeDays / 30 to "month"
        passed.inWholeDays >= 7 -> passed.inWholeDays / 7 to "week"
        passed.inWholeDays >= 1 -> passed.inWholeDays to "day"
        passed.inWholeHours >= 1 -> passed.inWholeHours to "hour"
        else -> return "Just now"
    }
    return "$count $unit${if (count == 1L) "" else "s"} ago"
}
