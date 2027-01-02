package com.sloan.hestia.gear

import com.sloan.hestia.Env
import kotlin.math.roundToInt

/** The picture [mode] a screen is in, and all it offers for what it is showing, by its own names. */
data class Picture(val mode: String, val choices: List<String>)

/** Reads the projector's picture mode entity, or returns null while the projector is off. */
fun Entity.toPicture(): Picture? = Picture(state, texts("options")).takeIf { state in it.choices }

/** How bright a screen is, out of the [most] it can be. */
data class Brightness(val level: Int, val most: Int)

/** Reads the projector's laser level entity, or returns null while the projector is off. */
fun Entity.toBrightness(): Brightness? {
    val level = state.toDoubleOrNull() ?: return null
    val most = number("max") ?: return null
    return Brightness(level.roundToInt(), most.roundToInt())
}

fun setProjectorBrightness(level: Int) = ServiceCall("number", "set_value", Env.PROJECTOR_BRIGHTNESS, mapOf("value" to level))

fun setProjectorPicture(mode: String) = ServiceCall("select", "select_option", Env.PROJECTOR_PICTURE, mapOf("option" to mode))

/** Writes a mode the way people say it. The projector shouts one of its own. */
internal fun pictureLabel(mode: String) = if (mode == "FILMMAKER MODE") "Filmmaker" else mode
