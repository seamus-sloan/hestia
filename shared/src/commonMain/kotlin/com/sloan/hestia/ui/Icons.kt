package com.sloan.hestia.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val STAR = "M12,3.5l2.6,5.3 5.9,0.9 -4.2,4.1 1,5.8 -5.3,-2.7 -5.3,2.7 1,-5.8 -4.2,-4.1 5.9,-0.9z"

/** The app's icons, drawn in code so no platform has to bundle them. */
internal object Icons {
    val Back = icon("M9,5l-5,5 5,5M4,10h11a4.5,4.5 0 0 1 0,9h-3")
    val Bulb = icon(
        "M9,18h6M10,21h4M12,3a6,6 0 0 0 -3.5,10.9c0.6,0.5 1,1.2 1,2.1h5c0,-0.9 0.4,-1.6 1,-2.1a6,6 0 0 0 -3.5,-10.9z",
    )
    val Captions = icon(
        "M5,5h14a2,2 0 0 1 2,2v10a2,2 0 0 1 -2,2h-14a2,2 0 0 1 -2,-2v-10a2,2 0 0 1 2,-2z" +
            "M7,11h4M14,11h3M7,15h2M12,15h5",
    )
    val Check = icon("M5,12l5,5 9,-10")
    val Clap = icon("M4,9h16v11H4zM4,9l2,-4 14,-1 -1,4M10,5l-2,4M15,4.5l-2,4.5")
    val Door = icon("M6,21v-17h12v17M3,21h18M14.5,12.5h0.01")
    val Down = icon("M6,9l6,6 6,-6")
    val Forward = icon("M20,5v5h-5M19.5,10a8,8 0 1 0 0.3,4")
    val Frame = icon("M3,5h18v15H3zM7,9h10v7H7zM9,5l3,-3 3,3")
    val Gamepad = icon(
        "M7,8h10a4,4 0 0 1 4,4l0.5,4a2,2 0 0 1 -3.6,1.3l-1.4,-2.3h-9l-1.4,2.3a2,2 0 0 1 -3.6,-1.3l0.5,-4a4,4 0 0 1 4,-4z" +
            "M8,10.5v3M6.5,12h3M16,12h0.01",
    )
    val Home = icon("M4,11l8,-7 8,7v9H4z")
    val Leave = icon("M14,4h6v6M20,4l-9,9M18,14v6h-14v-14h6")
    val Left = icon("M15,6l-6,6 6,6")
    val Minus = icon("M5,12h14")
    val More = icon("M12,4.5a0.7,0.7 0 1 0 0.01,0M12,11.3a0.7,0.7 0 1 0 0.01,0M12,18.1a0.7,0.7 0 1 0 0.01,0")
    val Music = icon("M9,18v-12l11,-2v12M9,18a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 1 1 5,0M20,16a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 1 1 5,0")
    val Muted = icon("M4,9v6h4l5,4V5L8,9zM17,9l5,6M22,9l-5,6")
    val Next = icon("M6,6v12l9,-6zM18.5,6v12")
    val Pause = icon("M8,5v14M16,5v14")
    val Play = icon("M8,5v14l11,-7z", filled = true)
    val PlayPause = icon("M5,6v12l8,-6zM17,6v12M21,6v12")
    val Plus = icon("M12,5v14M5,12h14")
    val Power = icon("M12,3v8M6.6,7a8,8 0 1 0 10.8,0")
    val Remote = icon("M8,3h8v18H8zM12,6.5a2,2 0 1 0 0.01,0M11,14h2M11,17h2")
    val Right = icon("M9,6l6,6 -6,6")
    val Rewind = icon("M4,5v5h5M4.5,10a8,8 0 1 1 -0.3,4")
    val Roll = icon("M12,3a9,9 0 1 0 0.01,0M12,12.5a1.5,1.5 0 0 1 2.5,1a3,3 0 0 1 -5.5,0.5a4.5,4.5 0 0 1 7,-5")
    val Search = icon("M10.5,4a6.5,6.5 0 1 0 0.01,0M15.5,15.5l5,5")
    val Shuffle = icon("M4,7h3l9,10h4M4,17h3l2.5,-2.8M13.5,9.8l2.5,-2.8h4M18,5l2,2 -2,2M18,15l2,2 -2,2")
    val Sound = icon("M4,9v6h4l5,4V5L8,9zM17,9a4,4 0 0 1 0,6")
    val Sparkle = icon("M12,3c1,5 4,8 9,9c-5,1 -8,4 -9,9c-1,-5 -4,-8 -9,-9c5,-1 8,-4 9,-9z")
    val Star = icon(STAR)
    val StarFull = icon(STAR, filled = true)
    val Stop = icon("M6,6h12v12H6z")
    val Tv = icon("M4,7h16v11H4zM9,21h6M9,3l3,4 3,-4")
    val Up = icon("M6,15l6,-6 6,6")
    val Video = icon("M4,6h16v12h-16zM10,9.5v5l4.5,-2.5z")

    private fun icon(path: String, filled: Boolean = false) = ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(path),
        fill = if (filled) SolidColor(Color.White) else null,
        stroke = SolidColor(Color.White),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}
