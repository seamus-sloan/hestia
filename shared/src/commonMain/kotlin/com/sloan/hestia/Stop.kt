package com.sloan.hestia

import kotlinx.serialization.Serializable

/** A page about one title or person. A trail of them leads from one to the next. */
@Serializable
sealed interface Stop {
    /** A title in the library, or one of its episodes, by its Jellyfin id. */
    @Serializable
    data class Title(val id: String) : Stop

    /** A title the library may not have. */
    @Serializable
    data class Request(val tmdbId: Int, val isSeries: Boolean) : Stop

    /** Someone in the cast of a title in the library, by their Jellyfin id. */
    @Serializable
    data class Actor(val id: String) : Stop

    /** Someone in the cast of a title outside it. */
    @Serializable
    data class Person(val tmdbId: Int) : Stop
}
