package com.upmixtrainer.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em

/**
 * Same dark palette as the Android app: critical listening happens in dim
 * rooms, and matching the two makes visual comparisons between platforms fair.
 */
private val DarkColours = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF00243A),
    secondary = Color(0xFF66BB6A),
    background = Color(0xFF121619),
    onBackground = Color(0xFFE3E6E9),
    surface = Color(0xFF1B2126),
    onSurface = Color(0xFFE3E6E9),
    surfaceVariant = Color(0xFF2A323A),
    onSurfaceVariant = Color(0xFFB4BDC6),
    error = Color(0xFFEF5350),
)

/**
 * The lines are as high as their own letters need.
 *
 * Most texts set only a size of their own. The line height they inherit was a
 * fixed one, for 16 sp: small letters sat at the bottom of it, too low in every
 * button and cut off where the space was tight. More than this puts the extra
 * space above the letters, so only paragraphs ask for more.
 *
 * It has to be a number: left open, the font decides, and the one of Windows
 * takes an eighth more than the one of the Mac. What fits here is cut off there.
 */
private fun TextStyle.withFittingLines() = copy(lineHeight = 1.2.em)

private val AcuityTypography = Typography().run {
    // What a plain text and the text of a button inherit.
    copy(bodyLarge = bodyLarge.withFittingLines(), labelLarge = labelLarge.withFittingLines())
}

/** The look of the whole app. The tests draw the screens with it, too. */
@Composable
fun AcuityTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = DarkColours, typography = AcuityTypography, content = content)
