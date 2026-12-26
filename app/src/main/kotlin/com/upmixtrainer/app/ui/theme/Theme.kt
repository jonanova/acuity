package com.upmixtrainer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em

/**
 * Dark by default (FR-33).
 *
 * Critical listening happens in dim rooms and often with eyes closed between
 * comparisons; a bright screen is both a distraction and an adaptation problem.
 */
private val DarkColours = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF00243A),
    secondary = Color(0xFF80CBC4),
    background = Color(0xFF121619),
    onBackground = Color(0xFFE3E6E9),
    surface = Color(0xFF1B2126),
    onSurface = Color(0xFFE3E6E9),
    surfaceVariant = Color(0xFF2A323A),
    onSurfaceVariant = Color(0xFFB4BDC6),
    error = Color(0xFFEF5350),
)

private val LightColours = lightColorScheme(
    primary = Color(0xFF00629E),
    background = Color(0xFFF7F9FB),
    surface = Color(0xFFFFFFFF),
)

/**
 * The lines are as high as their own letters need.
 *
 * Most texts set only a size of their own. The line height they inherit was a
 * fixed one, for 16 sp: small letters sat at the bottom of it, too low in every
 * button and cut off where the space was tight. More than this puts the extra
 * space above the letters, so only paragraphs ask for more.
 */
private fun TextStyle.withFittingLines() = copy(lineHeight = 1.2.em)

private val AcuityTypography = Typography().run {
    // What a plain text and the text of a button inherit.
    copy(bodyLarge = bodyLarge.withFittingLines(), labelLarge = labelLarge.withFittingLines())
}

@Composable
fun UpmixTrainerTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme() || true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (useDarkTheme) DarkColours else LightColours,
        typography = AcuityTypography,
    ) {
        // Outside a Surface, text that states no colour of its own is black.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }
}
