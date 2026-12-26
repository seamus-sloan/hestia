package com.sloan.hestia.gear

/** What the projector's YouTube app is showing. */
sealed interface YouTube {
    data class Video(val title: String, val channel: String, val paused: Boolean) : YouTube

    /** The profile chooser. A video opened behind it starts once someone is picked. */
    data object WhoIsWatching : YouTube
}

/** Reads the projector's Google Cast entity, or returns null when it is showing anything but YouTube. */
fun Entity.toYouTube(): YouTube? {
    if (text("app_name") != "YouTube" || state !in setOf("playing", "paused", "buffering")) return null
    val title = text("media_title").orEmpty()
    if (title.isEmpty()) return YouTube.WhoIsWatching
    return YouTube.Video(title, text("media_artist").orEmpty(), paused = state == "paused")
}
