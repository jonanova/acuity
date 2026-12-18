package com.upmixtrainer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.Palette
import com.upmixtrainer.training.TrainingMode

/**
 * Surfaces used by the shell.
 *
 * Kept next to each other because the whole point of the layout is that the
 * bar, the rail and the working area read as three distinct planes. Scattering
 * these values makes that drift.
 */
object ShellColours {
    val Background = Color(Palette.BACKGROUND)
    val Chrome = Color(Palette.CHROME)
    val Sunken = Color(Palette.SUNKEN)
    val Divider = Color(Palette.DIVIDER)
    val Outline = Color(Palette.OUTLINE)
    val Selected = Color(Palette.SELECTED)
    val Dim = Color(Palette.DIM)
    val Body = Color(Palette.BODY)

    /** Assessment is deliberately not the accent colour: a recorded run
     *  should not look like every other control on the screen. */
    val Recording = Color(Palette.RECORDING)

    /**
     * Ending a run.
     *
     * Given the same weight as Start but a different hue, so the two corner
     * buttons are never mistaken for each other. Red rather than amber because
     * amber already means "this one is being recorded" in the title bar.
     */
    val Stop = Color(Palette.STOP)
    val OnStop = Color(Palette.ON_STOP)
}

/** Sizes shared by the start and training action bars, so they line up. */
object ShellMetrics {
    /** One height for every control in an action bar. */
    val ControlHeight = 32.dp

    /** The bar itself, with room so nothing touches its edges. */
    val ActionBarHeight = 52.dp
}

/** Where the main area is pointing. */
enum class Destination(val label: String) {
    TRAIN("Train"),
    PROGRESS("Progress"),
    MANUAL("Manual"),
}

/**
 * The application mark: a spectrum, drawn rather than shipped as an asset.
 *
 * Five bars scale with the requested size, so the same code serves the title
 * bar and anywhere else it is needed without a second file to keep in step.
 */
@Composable
fun BrandMark(modifier: Modifier = Modifier, colour: Color = TrainerColours.Accent) {
    androidx.compose.foundation.Canvas(modifier) {
        drawSpectrum(colour)
    }
}

private fun DrawScope.drawSpectrum(colour: Color) {
    val heights = listOf(0.32f, 0.60f, 1.0f, 0.71f, 0.39f)
    val gap = size.width * 0.075f
    val barWidth = (size.width - gap * (heights.size - 1)) / heights.size
    var x = 0f
    for (fraction in heights) {
        val barHeight = size.height * fraction
        drawRoundRect(
            color = colour,
            topLeft = androidx.compose.ui.geometry.Offset(x, size.height - barHeight),
            size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.3f),
        )
        x += barWidth + gap
    }
}

/**
 * The title bar.
 *
 * Carries the two things that are true for the whole application rather than
 * for one screen: which name it goes by, and whether what you do next is
 * recorded. Practice and assessment used to be a panel halfway down the start
 * screen, where it was possible to start a recorded run without noticing.
 */
@Composable
fun AcuityTopBar(
    mode: TrainingMode,
    onModeChange: (TrainingMode) -> Unit,
    modeChangeEnabled: Boolean,
    onOpenPreferences: () -> Unit,
    onOpenManual: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(ShellColours.Chrome)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The name doubles as the way back to the work, which is the other
        // half of dropping Train from the rail.
        Row(
            Modifier.clickable(onClick = onGoHome),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandMark(Modifier.size(30.dp, 28.dp))
            Spacer(Modifier.width(11.dp))
            Text(
                AppInfo.NAME.uppercase(),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.5.sp,
                color = Color.White,
            )
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.width(1.dp).height(24.dp).background(Color(0xFF323A45)))
        Spacer(Modifier.width(14.dp))
        Text(
            AppInfo.TAGLINE.uppercase(),
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            color = TrainerColours.Muted,
        )

        Spacer(Modifier.weight(1f))

        ModeSwitch(mode, onModeChange, modeChangeEnabled)
        Spacer(Modifier.width(8.dp))
        ShellIconButton(onClick = onOpenPreferences, description = "Preferences") {
            GearGlyph()
        }
        Spacer(Modifier.width(8.dp))
        ShellIconButton(onClick = onOpenManual, description = "Manual") {
            Text("?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ShellColours.Body)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(ShellColours.Divider))
}

/**
 * Practice against assessment.
 *
 * A segmented control rather than two buttons, because these are two states of
 * one setting and only one can be true.
 */
@Composable
private fun ModeSwitch(
    mode: TrainingMode,
    onModeChange: (TrainingMode) -> Unit,
    enabled: Boolean,
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(ShellColours.Sunken)
            .border(1.dp, ShellColours.Outline, RoundedCornerShape(7.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (option in listOf(TrainingMode.PRACTICE, TrainingMode.TEST)) {
            val selected = option == mode
            val fill = when {
                !selected -> Color.Transparent
                option == TrainingMode.TEST -> ShellColours.Recording
                else -> TrainerColours.Accent
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(fill)
                    .clickable(enabled = enabled && !selected) { onModeChange(option) }
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    option.displayName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) Color(0xFF08121A) else TrainerColours.Muted,
                )
            }
        }
    }
}

@Composable
private fun ShellIconButton(
    onClick: () -> Unit,
    description: String,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(ShellColours.Sunken)
            .border(1.dp, ShellColours.Outline, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

@Composable
private fun GearGlyph() {
    androidx.compose.foundation.Canvas(Modifier.size(19.dp)) {
        val centre = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension * 0.36f
        drawCircle(
            color = ShellColours.Body,
            radius = radius,
            center = centre,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * 0.09f),
        )
        drawCircle(color = ShellColours.Body, radius = radius * 0.34f, center = centre)
        repeat(8) { index ->
            val angle = Math.toRadians(index * 45.0)
            val inner = radius * 1.05f
            val outer = radius * 1.52f
            drawLine(
                color = ShellColours.Body,
                start = androidx.compose.ui.geometry.Offset(
                    centre.x + (inner * kotlin.math.cos(angle)).toFloat(),
                    centre.y + (inner * kotlin.math.sin(angle)).toFloat(),
                ),
                end = androidx.compose.ui.geometry.Offset(
                    centre.x + (outer * kotlin.math.cos(angle)).toFloat(),
                    centre.y + (outer * kotlin.math.sin(angle)).toFloat(),
                ),
                strokeWidth = size.minDimension * 0.09f,
            )
        }
    }
}

/**
 * The navigation rail.
 *
 * Three destinations. Train is the work; Progress and Manual are the places
 * you step away to. Clicking whichever is already open returns to Train, as
 * does the name in the title bar.
 */
@Composable
fun NavRail(
    current: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxHeight()) {
        Column(
            Modifier
                .width(74.dp)
                .fillMaxHeight()
                .background(ShellColours.Chrome)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (destination in Destination.entries) {
                val active = destination == current
                RailItem(
                    destination = destination,
                    active = active,
                    onClick = {
                        onSelect(if (active) Destination.TRAIN else destination)
                    },
                )
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(ShellColours.Divider))
    }
}

@Composable
private fun RailItem(
    destination: Destination,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colour = if (active) TrainerColours.Accent else Color(0xFF7C8692)
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier
            .width(60.dp)
            .clip(shape)
            .background(if (active) ShellColours.Sunken else Color.Transparent)
            // The selected marker is painted rather than laid out. As a child
            // with fillMaxHeight it took the rail's whole height, which
            // stretched this item over the ones below it and hid them.
            .drawBehind {
                if (active) {
                    drawRect(
                        color = accentForMarker,
                        size = Size(3.dp.toPx(), size.height),
                    )
                }
            }
            .clickable(onClick = onClick)
            .padding(top = 11.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RailGlyph(destination, colour)
        Spacer(Modifier.height(5.dp))
        Text(
            destination.label.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = colour,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Held outside the draw lambda so it is not re-read on every frame. */
private val accentForMarker = TrainerColours.Accent

@Composable
private fun RailGlyph(destination: Destination, colour: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
        when (destination) {
            Destination.TRAIN -> {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * 0.22f, 0f)
                    lineTo(size.width * 0.22f, size.height)
                    lineTo(size.width * 0.9f, size.height / 2)
                    close()
                }
                drawPath(path, colour)
            }

            Destination.PROGRESS -> {
                val bars = listOf(0.42f, 0.78f, 0.6f, 1.0f)
                val barWidth = size.width * 0.17f
                val gap = (size.width - barWidth * bars.size) / (bars.size - 1)
                var x = 0f
                for (fraction in bars) {
                    val h = size.height * fraction
                    drawRoundRect(
                        color = colour,
                        topLeft = androidx.compose.ui.geometry.Offset(x, size.height - h),
                        size = androidx.compose.ui.geometry.Size(barWidth, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.3f),
                    )
                    x += barWidth + gap
                }
            }

            Destination.MANUAL -> {
                val lineHeight = size.height * 0.15f
                repeat(3) { index ->
                    drawRoundRect(
                        color = colour,
                        topLeft = androidx.compose.ui.geometry.Offset(
                            0f,
                            index * (size.height - lineHeight) / 2,
                        ),
                        size = androidx.compose.ui.geometry.Size(size.width, lineHeight),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(lineHeight / 2),
                    )
                }
            }
        }
    }
}




