package com.upmixtrainer.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.app.ui.Destination
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.app.ui.theme.AcuityMetrics
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.AppLogo
import com.upmixtrainer.training.TrainingMode

/** The logo without its square, which would be a dark patch on the dark bar. */
@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        for (step in AppLogo.stepsIn(size.width.toInt(), size.height.toInt())) {
            drawRect(
                Color(step.colour),
                Offset(step.x.toFloat(), step.y.toFloat()),
                Size(step.width.toFloat(), step.height.toFloat()),
            )
        }
    }
}

/**
 * The title bar.
 *
 * Carries what is true for the whole application rather than for one screen:
 * the name, and whether what happens next is recorded. The mode switch lives
 * here, permanently visible, because starting a recorded run by accident is
 * exactly the mistake worth designing out.
 */
@Composable
fun AcuityTopBar(
    mode: TrainingMode,
    onModeChange: (TrainingMode) -> Unit,
    modeChangeEnabled: Boolean,
    onOpenPreferences: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().background(AcuityColours.Chrome)) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            // Gets what the way to the settings leaves, however large the letters are.
            Row(Modifier.weight(1f).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                BrandMark(Modifier.size(26.dp, 24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    AppInfo.NAME.uppercase(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ModeSwitch(mode, onModeChange, modeChangeEnabled)
            }
            val name = tr("Preferences", "Einstellungen")
            Box(
                Modifier
                    .size(AcuityMetrics.TouchTarget)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenPreferences)
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                GearGlyph()
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AcuityColours.Divider))
    }
}

/**
 * Practice against assessment.
 *
 * A segmented control rather than two buttons: these are two states of one
 * setting, and only one can be true.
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
            .background(AcuityColours.Sunken)
            .border(1.dp, AcuityColours.Outline, RoundedCornerShape(7.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (option in listOf(TrainingMode.PRACTICE, TrainingMode.TEST)) {
            val selected = option == mode
            val fill = when {
                !selected -> Color.Transparent
                option == TrainingMode.TEST -> AcuityColours.Recording
                else -> AcuityColours.Accent
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(fill)
                    .clickable(enabled = enabled && !selected) { onModeChange(option) }
                    .padding(horizontal = 9.dp, vertical = 11.dp),
            ) {
                Text(
                    option.displayName.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) AcuityColours.OnAccent else AcuityColours.Muted,
                )
            }
        }
    }
}

@Composable
private fun GearGlyph() {
    Canvas(Modifier.size(20.dp)) {
        val centre = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension * 0.34f
        drawCircle(
            color = AcuityColours.Body,
            radius = radius,
            center = centre,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * 0.09f),
        )
        drawCircle(color = AcuityColours.Body, radius = radius * 0.34f, center = centre)
        repeat(8) { index ->
            val angle = Math.toRadians(index * 45.0)
            drawLine(
                color = AcuityColours.Body,
                start = Offset(
                    centre.x + (radius * 1.05f * kotlin.math.cos(angle)).toFloat(),
                    centre.y + (radius * 1.05f * kotlin.math.sin(angle)).toFloat(),
                ),
                end = Offset(
                    centre.x + (radius * 1.5f * kotlin.math.cos(angle)).toFloat(),
                    centre.y + (radius * 1.5f * kotlin.math.sin(angle)).toFloat(),
                ),
                strokeWidth = size.minDimension * 0.09f,
            )
        }
    }
}

/**
 * Navigation across the bottom.
 *
 * The desktop uses a rail down the left because a mouse can reach anywhere
 * cheaply. A thumb cannot: on a handheld the reachable area is the bottom of
 * the screen, which is why Android puts navigation there.
 */
@Composable
fun AcuityBottomBar(
    current: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(AcuityColours.Divider))
        Row(
            Modifier.fillMaxWidth().background(AcuityColours.Chrome),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            for (destination in Destination.entries) {
                val active = destination == current
                val colour = if (active) AcuityColours.Accent else AcuityColours.Dim
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { onSelect(destination) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NavGlyph(destination, colour)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        destination.label.text.uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = colour,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun NavGlyph(destination: Destination, colour: Color) {
    Canvas(Modifier.size(22.dp)) {
        when (destination) {
            Destination.TRAIN -> {
                val path = Path().apply {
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
                        topLeft = Offset(x, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth * 0.3f),
                    )
                    x += barWidth + gap
                }
            }

            Destination.MANUAL -> {
                val lineHeight = size.height * 0.15f
                repeat(3) { index ->
                    drawRoundRect(
                        color = colour,
                        topLeft = Offset(0f, index * (size.height - lineHeight) / 2),
                        size = Size(size.width, lineHeight),
                        cornerRadius = CornerRadius(lineHeight / 2),
                    )
                }
            }
        }
    }
}
