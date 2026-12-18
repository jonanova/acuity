package com.upmixtrainer.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.upmixtrainer.training.CategoryFamily
import com.upmixtrainer.training.Palette

/**
 * The palette, wrapped for Compose.
 *
 * Every value comes from [Palette] in the shared module, so the Android and
 * desktop builds cannot drift apart. Adding a colour here without adding it
 * there is the mistake this arrangement is meant to make obvious.
 */
object AcuityColours {
    val Background = Color(Palette.BACKGROUND)
    val Chrome = Color(Palette.CHROME)
    val Sunken = Color(Palette.SUNKEN)
    val Selected = Color(Palette.SELECTED)
    val Divider = Color(Palette.DIVIDER)
    val Outline = Color(Palette.OUTLINE)

    val Text = Color(Palette.TEXT)
    val Body = Color(Palette.BODY)
    val Muted = Color(Palette.MUTED)
    val Dim = Color(Palette.DIM)
    val Disabled = Color(Palette.DISABLED)

    val Accent = Color(Palette.ACCENT)
    val OnAccent = Color(Palette.ON_ACCENT)
    val Correct = Color(Palette.CORRECT)
    val Wrong = Color(Palette.WRONG)
    val Recording = Color(Palette.RECORDING)
    val Stop = Color(Palette.STOP)
    val OnStop = Color(Palette.ON_STOP)

    fun family(family: CategoryFamily): Color = Color(Palette.familyColour(family))
}

/**
 * Sizes shared across the Android screens.
 *
 * Larger than the desktop equivalents: a finger is a blunter instrument than a
 * mouse, and Android's own guidance puts the minimum touch target at 48dp.
 */
object AcuityMetrics {
    val TouchTarget = 48.dp
    val BarHeight = 56.dp
    val CornerRadius = 10.dp
    val ScreenPadding = 16.dp
}
