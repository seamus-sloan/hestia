package com.sloan.hestia.gear

import com.sloan.hestia.Env

/** The picture [mode] a screen is in, and all it offers for what it is showing, by its own names. */
data class Picture(val mode: String, val choices: List<String>)

/** Reads the projector's picture mode entity, or returns null while the projector is off. */
fun Entity.toPicture(): Picture? = Picture(state, texts("options")).takeIf { state in it.choices }

fun setProjectorPicture(mode: String) = ServiceCall("select", "select_option", Env.PROJECTOR_PICTURE, mapOf("option" to mode))

/** Writes a mode the way people say it. The projector shouts one of its own. */
internal fun pictureLabel(mode: String) = if (mode == "FILMMAKER MODE") "Filmmaker" else mode
