package com.upmixtrainer.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.Instructions
import com.upmixtrainer.training.Verdicts
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/**
 * The time a question has left.
 *
 * It changes colour as it runs out, so that it can be felt from the corner of
 * the eye while the ears are busy.
 */
@Composable
internal fun ClockBar(clock: Clock, startsWith: String) {
    val left = clock.secondsLeft.toFloat() / clock.limitSeconds
    val colour = when {
        left > 0.5f -> AcuityColours.Accent
        left > 0.25f -> AcuityColours.Recording
        else -> AcuityColours.Wrong
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (clock.running) {
                    tr("Time left", "Zeit übrig")
                } else {
                    tr("The clock starts when you hear \"$startsWith\".", "Die Uhr läuft los, wenn du „$startsWith“ hörst.")
                },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${clock.secondsLeft} s",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colour,
            )
        }
        val shape = RoundedCornerShape(3.dp)
        Box(Modifier.fillMaxWidth().height(5.dp).clip(shape).background(AcuityColours.Selected)) {
            Box(Modifier.fillMaxWidth(left).height(5.dp).clip(shape).background(colour))
        }
    }
}

/** The notch of a ring-out question. It moves in octaves, as hearing does. */
@Composable
internal fun NotchSweep(sweep: Sweep, enabled: Boolean, onSweep: (Double) -> Unit) {
    val low = ln(sweep.range.start)
    val span = ln(sweep.range.endInclusive) - low
    fun placeOf(hz: Double) = ((ln(hz) - low) / span).toFloat()
    val notchName = tr("Notch filter", "Kerbfilter")

    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                notchName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                ThirdOctave.format(sweep.valueHz).text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    sweep.targetHz == null -> AcuityColours.Accent
                    sweep.correct -> AcuityColours.Correct
                    else -> AcuityColours.Wrong
                },
            )
        }
        MarkedSlider(
            name = notchName,
            value = placeOf(sweep.valueHz),
            valueText = ThirdOctave.format(sweep.valueHz).text,
            mark = sweep.targetHz?.let(::placeOf),
            enabled = enabled,
            onChange = { onSweep(exp(low + it * span)) },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (end in listOf(sweep.range.start, sweep.range.endInclusive)) {
                Text(
                    ThirdOctave.format(end).text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The faders of a mix balance question, one for each channel.
 *
 * They stand on a scale without a unit. In decibels every fader would read
 * zero once the mix is right, and nobody would have to listen.
 */
@Composable
internal fun FaderBank(faders: Faders, enabled: Boolean, onMove: (Int, Double) -> Unit) {
    val verdict = faders.verdict
    Column {
        if (verdict != null) {
            Text(
                Verdicts.comparedWith(verdict.measuredAgainst?.let(faders.names::get)).text,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        for ((index, name) in faders.names.withIndex()) {
            val position = faders.positions[index]
            val outBy = verdict?.outByDb?.get(index)
            val colour = when {
                verdict == null || outBy == null -> MaterialTheme.colorScheme.onSurface
                index == verdict.measuredAgainst -> AcuityColours.Accent
                abs(outBy) <= verdict.toleranceDb -> AcuityColours.Correct
                else -> AcuityColours.Wrong
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    name.text,
                    modifier = Modifier.width(100.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colour,
                )
                Box(Modifier.weight(1f)) {
                    MarkedSlider(
                        name = name.text,
                        value = (position / FULL_SCALE).toFloat(),
                        valueText = "${position.toInt()}",
                        mark = verdict?.belongsAt?.get(index)?.let { (it / FULL_SCALE).toFloat() },
                        enabled = enabled,
                        onChange = { onMove(index, it * FULL_SCALE) },
                    )
                }
                Text(
                    when {
                        verdict == null || outBy == null -> "${position.toInt()}"
                        index == verdict.measuredAgainst -> "0"
                        abs(outBy) <= verdict.toleranceDb -> "ok"
                        else -> Words.figure("%+.1f".format(Locale.ROOT, outBy)).text
                    },
                    modifier = Modifier.widthIn(min = 40.dp),
                    softWrap = false,
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (verdict == null) MaterialTheme.colorScheme.onSurfaceVariant else colour,
                )
            }
        }
        Text(
            (if (verdict == null) Instructions.FADERS else Instructions.FADER_MARKS).text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A slider from 0 to 1, with a [mark] at the place that would have been right. */
@Composable
private fun MarkedSlider(
    name: String,
    value: Float,
    valueText: String,
    mark: Float?,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Box {
        Slider(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            // A screen reader would otherwise read a percentage without a name.
            modifier = Modifier.semantics {
                contentDescription = name
                stateDescription = valueText
            },
        )
        if (mark != null) {
            Canvas(Modifier.matchParentSize()) {
                // The thumb is 20 dp wide and its centre never leaves the track.
                val edge = 10.dp.toPx()
                val x = edge + (size.width - 2 * edge) * mark
                drawLine(
                    AcuityColours.Correct,
                    Offset(x, size.height * 0.2f),
                    Offset(x, size.height * 0.8f),
                    strokeWidth = 3.dp.toPx(),
                )
            }
        }
    }
}

private const val FULL_SCALE = 100.0
