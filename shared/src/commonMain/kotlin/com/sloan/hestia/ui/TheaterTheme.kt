package com.sloan.hestia.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.sloan.hestia.resources.Res
import com.sloan.hestia.resources.gabarito_500
import com.sloan.hestia.resources.gabarito_600
import com.sloan.hestia.resources.gabarito_700
import org.jetbrains.compose.resources.Font

/** What Material's colour roles don't cover. */
internal object Hearth {
    /** Text on anything lit. */
    val Ink = Color(0xFF3D0A12)
    val Cream = Color(0xFFFFF0DA)

    /** The dark glass most controls sit on, and its opaque twin for menus. */
    val Well = Color(0xD1260713)
    val SolidWell = Color(0xFF2B0815)
    val Raised = Color(0xFF4A1522)
    val Highlight = Color(0xFFFFB469)

    /** Marks whatever is lit, picked, or the one thing to press. */
    val Ember = Brush.linearGradient(0f to Color(0xFFFFC27A), 0.6f to Color(0xFFFF9446), 1f to Color(0xFFF06A35))
}

private val Colors = darkColorScheme(
    primary = Color(0xFFFF9446),
    onPrimary = Hearth.Ink,
    background = Color(0xFF2B0913),
    onBackground = Hearth.Cream,
    surface = Color(0xFF2B0913),
    onSurface = Hearth.Cream,
    surfaceContainer = Hearth.Well,
    onSurfaceVariant = Color(0xFFFFD0A6),
    outlineVariant = Color(0xFF57202C),
)

@Composable
fun TheaterTheme(content: @Composable () -> Unit) {
    val gabarito = FontFamily(
        Font(Res.font.gabarito_500, FontWeight.Medium),
        Font(Res.font.gabarito_600, FontWeight.SemiBold),
        Font(Res.font.gabarito_700, FontWeight.Bold),
    )
    val plain = Typography()
    val typography = plain.copy(
        bodyLarge = plain.bodyLarge.copy(fontFamily = gabarito, fontWeight = FontWeight.Medium),
        labelLarge = plain.labelLarge.copy(fontFamily = gabarito),
    )
    MaterialTheme(colorScheme = Colors, typography = typography) {
        CompositionLocalProvider(LocalContentColor provides Hearth.Cream, content = content)
    }
}
