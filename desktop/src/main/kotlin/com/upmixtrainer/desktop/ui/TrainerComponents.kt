package com.upmixtrainer.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.training.CORRECT_ANSWER
import com.upmixtrainer.training.FIRST
import com.upmixtrainer.training.Instructions
import com.upmixtrainer.training.Palette
import com.upmixtrainer.training.SECOND
import com.upmixtrainer.training.YOUR_ANSWER
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.tr
import java.util.Locale

/** Shared accent colours, kept in one place so verdicts read consistently. */
object TrainerColours {
    val Correct = Color(Palette.CORRECT)
    val Wrong = Color(Palette.WRONG)
    val Accent = Color(Palette.ACCENT)
    val Muted = Color(Palette.MUTED)
}

/**
 * The verdict banner.
 *
 * Answering is the moment the listener learns something, so the outcome gets a
 * full-width, colour-coded banner rather than a line of grey text. Colour alone
 * is never the signal: the words "Correct" and "Not quite" carry the same
 * meaning for anyone who cannot distinguish the two hues.
 */
@Composable
fun VerdictBanner(
    verdict: Verdict,
    feedback: Words?,
    hint: com.upmixtrainer.training.ListeningHint?,
    levelChangeMessage: Words?,
    modifier: Modifier = Modifier,
) {
    if (verdict == Verdict.NONE) return

    val colour = if (verdict == Verdict.CORRECT) TrainerColours.Correct else TrainerColours.Wrong
    val headline = if (verdict == Verdict.CORRECT) tr("Correct", "Richtig") else tr("Not quite", "Nicht ganz")
    val mark = if (verdict == Verdict.CORRECT) "OK" else "X"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colour.copy(alpha = 0.16f))
            .border(2.dp, colour, RoundedCornerShape(10.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(colour),
                contentAlignment = Alignment.Center,
            ) {
                Text(mark, color = Color(0xFF10151A), fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
            Text(headline, color = colour, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        feedback?.let {
            Text(it.text, style = MaterialTheme.typography.bodyMedium)
        }

        // Coaching only appears on a wrong answer, and is visually separated so
        // it reads as advice for next time rather than as part of the verdict.
        hint?.let {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF10151A).copy(alpha = 0.55f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        tr("LISTEN FOR", "ACHTE AUF"),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = TrainerColours.Accent,
                    )
                }
                Text(
                    it.listenFor.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                it.why?.let { why ->
                    Text(why.text, fontSize = 12.sp, color = TrainerColours.Muted)
                }
            }
        }

        levelChangeMessage?.let {
            Text(
                it.text,
                color = colour,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Running record of the session so far, newest last.
 *
 * A row of dots makes a run of mistakes visible at a glance, which a running
 * percentage hides: 70 % looks the same whether the misses were spread out or
 * all in the last five trials.
 */
@Composable
fun TrialHistory(outcomes: List<Boolean>, modifier: Modifier = Modifier) {
    if (outcomes.isEmpty()) return
    val size = 9.dp
    val gap = 3.dp
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterEnd) {
        // Only the recent tail is shown: as many as there is room for, or the
        // line would push the text beside it away and cut a dot in half.
        val room = ((maxWidth + gap) / (size + gap)).toInt()
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (correct in outcomes.takeLast(room.coerceAtMost(24))) {
                Box(
                    Modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(if (correct) TrainerColours.Correct else TrainerColours.Wrong),
                )
            }
        }
    }
}

/**
 * The A/B comparison control.
 *
 * This is the most used control in the app, so it is given the most weight: a
 * tall pair of buttons with the category's own words, the currently audible
 * side filled and outlined, and the inaudible side visibly recessed. Without
 * that contrast it is genuinely hard to remember which one you are hearing.
 */
@Composable
fun ComparisonControl(
    referenceLabel: Words,
    processedLabel: Words,
    activePath: ComparisonPath,
    isPaused: Boolean,
    enabled: Boolean,
    /** False while the other side is still hidden, when Space does nothing. */
    canSwitch: Boolean,
    onSelect: (ComparisonPath) -> Unit,
    modifier: Modifier = Modifier,
    /** After answering, B splits into the correct answer and the listener's, if that is another one. */
    revealAnswer: Boolean = false,
    correctAnswerLabel: Words? = null,
    chosenAnswerLabel: Words? = null,
    audition: AuditionTarget = AuditionTarget.NONE,
    onAuditionCorrect: () -> Unit = {},
    onAuditionChosen: () -> Unit = {},
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().height(74.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PathButton(
                title = "A",
                subtitle = referenceLabel.text,
                active = activePath == ComparisonPath.A,
                accent = TrainerColours.Accent,
                enabled = enabled,
                onClick = { onSelect(ComparisonPath.A) },
                modifier = Modifier.weight(1f),
            )

            if (revealAnswer && correctAnswerLabel != null) {
                // Comparing your answer against the right one, both against the
                // reference, is the single most useful thing to do after
                // getting it wrong, so it becomes the main control rather than
                // a pair of secondary buttons.
                PathButton(
                    title = CORRECT_ANSWER.text,
                    subtitle = correctAnswerLabel.text,
                    active = audition == AuditionTarget.CORRECT,
                    accent = TrainerColours.Correct,
                    enabled = enabled,
                    onClick = onAuditionCorrect,
                    modifier = Modifier.weight(1f),
                )
                if (chosenAnswerLabel != null) {
                    PathButton(
                        title = YOUR_ANSWER.text,
                        subtitle = chosenAnswerLabel.text,
                        active = audition == AuditionTarget.CHOSEN,
                        accent = TrainerColours.Wrong,
                        enabled = enabled,
                        onClick = onAuditionChosen,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                PathButton(
                    title = "B",
                    subtitle = processedLabel.text,
                    active = activePath == ComparisonPath.B,
                    accent = TrainerColours.Accent,
                    enabled = enabled,
                    onClick = { onSelect(ComparisonPath.B) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val (colour, version) = when {
            activePath == ComparisonPath.A -> TrainerColours.Accent to "A - ${referenceLabel.text}"
            revealAnswer && audition == AuditionTarget.CORRECT -> TrainerColours.Correct to tr("the correct answer", "die richtige Antwort")
            revealAnswer && audition == AuditionTarget.CHOSEN -> TrainerColours.Wrong to tr("your answer", "deine Antwort")
            else -> TrainerColours.Accent to "B - ${processedLabel.text}"
        }
        HearingLine(version, isPaused, canSwitch, colour)
    }
}

/** Which version is heard, or would be if it were not paused. */
@Composable
private fun HearingLine(version: String, isPaused: Boolean, canSwitch: Boolean, colour: Color) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (isPaused) TrainerColours.Muted else colour))
        Spacer(Modifier.width(8.dp))
        Text(
            (if (isPaused) tr("Paused on ", "Pause bei ") else tr("Now hearing ", "Du hörst: ")) + version +
                if (canSwitch) tr("   (Space to switch)", "   (Leertaste schaltet um)") else "",
            fontSize = 12.sp,
            color = TrainerColours.Muted,
        )
    }
}

/** One version in the row. It fills the row, so that no strip below it ignores a click. */
@Composable
private fun PathButton(
    title: String,
    subtitle: String,
    active: Boolean,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxSize()
            .then(
                if (active) Modifier.border(2.dp, accent, RoundedCornerShape(12.dp)) else Modifier,
            ),
        shape = RoundedCornerShape(12.dp),
        colors = if (active) {
            ButtonDefaults.buttonColors(
                containerColor = accent.copy(alpha = 0.22f),
                contentColor = accent,
                // Still the version that plays, even while the other one is locked.
                disabledContainerColor = accent.copy(alpha = 0.22f),
                disabledContentColor = accent,
            )
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                contentColor = TrainerColours.Muted,
            )
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Play / pause.
 *
 * Playback holds its position rather than stopping, so an interruption does not
 * cost the listener the passage they were part-way through judging.
 */
@Composable
fun TransportButton(
    isPaused: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onToggle,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(74.dp).width(72.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isPaused) {
                TrainerColours.Accent
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            },
            contentColor = if (isPaused) Color(0xFF10151A) else TrainerColours.Accent,
        ),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Drawn rather than glyphs, so the control looks identical on every
            // machine regardless of which fonts are installed.
            if (isPaused) PlayIcon() else PauseIcon()
            Text(if (isPaused) tr("Play", "Weiter") else "Pause", fontSize = 9.sp)
        }
    }
}

@Composable
private fun PlayIcon() {
    Canvas(Modifier.size(18.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.15f, 0f)
            lineTo(size.width * 0.95f, size.height / 2f)
            lineTo(size.width * 0.15f, size.height)
            close()
        }
        drawPath(path, Color(0xFF10151A))
    }
}

@Composable
private fun PauseIcon() {
    Canvas(Modifier.size(18.dp)) {
        val barWidth = size.width * 0.28f
        drawRect(TrainerColours.Accent, topLeft = Offset(size.width * 0.12f, 0f), size = Size(barWidth, size.height))
        drawRect(TrainerColours.Accent, topLeft = Offset(size.width * 0.60f, 0f), size = Size(barWidth, size.height))
    }
}

/**
 * Progress toward the next rung of the ladder.
 *
 * "3 correct in a row" is the whole promotion rule, and showing it removes the
 * mystery about why the exercise suddenly got harder.
 */
@Composable
fun LadderProgress(
    correctStreak: Int,
    correctToAdvance: Int,
    atTopLevel: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (atTopLevel) tr("Top level:", "Höchste Stufe:") else tr("Next level:", "Nächste Stufe:"),
            fontSize = 11.sp,
            color = TrainerColours.Muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(correctToAdvance) { index ->
                Box(
                    Modifier
                        .width(22.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (index < correctStreak) TrainerColours.Accent
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                )
            }
        }
        Text(
            if (atTopLevel) {
                tr("it does not get harder", "schwerer wird es nicht")
            } else {
                tr("$correctStreak of $correctToAdvance correct in a row", "$correctStreak von $correctToAdvance richtig nacheinander")
            },
            fontSize = 11.sp,
            color = TrainerColours.Muted,
        )
    }
}

/**
 * Per-question countdown.
 *
 * Only drawn where the exercise sets a limit. It turns amber and then red as
 * the time runs out, so the pressure is felt peripherally rather than needing
 * to be read.
 */
@Composable
fun CountdownBar(
    secondsRemaining: Int?,
    limitSeconds: Int?,
    modifier: Modifier = Modifier,
) {
    if (secondsRemaining == null || limitSeconds == null || limitSeconds <= 0) return

    val fraction = (secondsRemaining.toFloat() / limitSeconds).coerceIn(0f, 1f)
    val colour = when {
        fraction > 0.5f -> TrainerColours.Accent
        fraction > 0.25f -> Color(0xFFFFB74D)
        else -> TrainerColours.Wrong
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(tr("TIME", "ZEIT"), fontSize = 9.sp, color = TrainerColours.Muted)
            Text(
                "$secondsRemaining s",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colour,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colour),
            )
        }
    }
}

/**
 * Two-interval comparison: the listener picks which presentation differs.
 *
 * Neither side is labelled as the reference, because in this task neither is:
 * that is the whole point. Which slot carries the processing was randomised
 * when the question was built.
 */
@Composable
fun DiscriminationControl(
    activeSlot: Int,
    isPaused: Boolean,
    enabled: Boolean,
    onSelectSlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().height(74.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SlotButton("1", FIRST.text, activeSlot == 0, enabled, { onSelectSlot(0) }, Modifier.weight(1f))
            SlotButton("2", SECOND.text, activeSlot == 1, enabled, { onSelectSlot(1) }, Modifier.weight(1f))
        }
        HearingLine(if (activeSlot == 0) "1 - ${FIRST.text}" else "2 - ${SECOND.text}", isPaused, canSwitch = true, TrainerColours.Accent)
    }
}

/** One presentation in the row, which it fills like a [PathButton]. */
@Composable
private fun SlotButton(
    title: String,
    subtitle: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxSize()
            .then(
                if (active) {
                    Modifier.border(2.dp, TrainerColours.Accent, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(12.dp),
        colors = if (active) {
            ButtonDefaults.buttonColors(
                containerColor = TrainerColours.Accent.copy(alpha = 0.22f),
                contentColor = TrainerColours.Accent,
            )
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                contentColor = TrainerColours.Muted,
            )
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

/**
 * The notch sweep control.
 *
 * Logarithmic, because frequency is perceived that way and a linear sweep
 * would spend most of its travel above 10 kHz where almost nothing happens.
 * The control is the answer: moving it changes what you hear immediately, and
 * you commit when the ringing stops.
 */
@Composable
fun NotchSweep(
    valueHz: Double,
    range: ClosedFloatingPointRange<Double>,
    enabled: Boolean,
    targetHz: Double?,
    /** Null until the answer is in. */
    correct: Boolean?,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val logMin = kotlin.math.ln(range.start)
    val logMax = kotlin.math.ln(range.endInclusive)
    val position = ((kotlin.math.ln(valueHz) - logMin) / (logMax - logMin)).toFloat()

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(tr("NOTCH FILTER", "KERBFILTER"), fontSize = 9.sp, color = TrainerColours.Muted)
            Text(
                ThirdOctave.format(valueHz).text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = when (correct) {
                    null -> TrainerColours.Accent
                    true -> TrainerColours.Correct
                    false -> TrainerColours.Wrong
                },
            )
        }

        Slider(
            value = position.coerceIn(0f, 1f),
            onValueChange = { fraction ->
                onValueChange(kotlin.math.exp(logMin + fraction * (logMax - logMin)))
            },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(ThirdOctave.format(range.start).text, fontSize = 9.sp, color = TrainerColours.Muted)
            Text(
                if (targetHz != null) {
                    (Words("It was whistling at ", "Gepfiffen hat es bei ") + ThirdOctave.format(targetHz)).text
                } else {
                    tr("Slide until the whistling stops", "Schieb, bis das Pfeifen aufhört")
                },
                fontSize = 10.sp,
                color = if (targetHz != null) TrainerColours.Correct else TrainerColours.Muted,
            )
            Text(ThirdOctave.format(range.endInclusive).text, fontSize = 9.sp, color = TrainerColours.Muted)
        }
    }
}

/**
 * Channel faders.
 *
 * One per channel, as on a console. Several start out of place and the
 * listener balances the lot: the task is to make every instrument clearly
 * audible in context, not to hunt for one buried channel and not to match a
 * target loudness.
 *
 * The scale is deliberately unitless. Showing each channel's error in decibels
 * put the answer on the screen — every fader read 0.0 when the mix was right,
 * so dragging them all to zero passed without listening to anything. A
 * position between 0 and 100 carries no such hint: the correct settings are an
 * uneven set of numbers that mean nothing on their own, and they move from one
 * question to the next.
 *
 * After committing, each channel shows how far it ended from the reference
 * balance, measured in dB against an anchor channel, or against the others if
 * the anchor is the one that is out. Absolute level is not
 * scored — a mix that is right but louder everywhere is a right mix, and only
 * the relationships between channels are the engineer's work.
 */
@Composable
fun FaderBank(
    names: List<Words>,
    positions: List<Double>,
    enabled: Boolean,
    deviationsDb: List<Double>?,
    referencePositions: List<Double>?,
    anchorChannel: Int?,
    anchorName: Words,
    toleranceDb: Double,
    /** Added to the 2 dp between two rows. */
    extraSpacing: Dp,
    onFaderChange: (Int, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val revealed = deviationsDb != null
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                tr("CHANNEL FADERS", "FADER DER KANÄLE"),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = TrainerColours.Accent,
            )
            if (revealed) {
                Text(
                    tr("dB, compared with ${anchorName.en}", "dB, verglichen mit: ${anchorName.de}"),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TrainerColours.Muted,
                )
            }
        }
        for ((index, name) in names.withIndex()) {
            val position = positions.getOrElse(index) { 50.0 }
            val deviation = deviationsDb?.getOrElse(index) { 0.0 }
            val isAnchor = revealed && index == anchorChannel
            val withinTolerance = revealed && kotlin.math.abs(deviation ?: 0.0) <= toleranceDb
            Row(
                Modifier.fillMaxWidth().padding(top = if (index == 0) 0.dp else extraSpacing),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    name.text,
                    fontSize = 11.sp,
                    fontWeight = if (isAnchor) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        !revealed -> TrainerColours.Muted
                        isAnchor -> TrainerColours.Accent
                        withinTolerance -> TrainerColours.Correct
                        else -> TrainerColours.Wrong
                    },
                    modifier = Modifier.width(92.dp),
                )
                Box(Modifier.weight(1f)) {
                    Slider(
                        value = position.toFloat().coerceIn(0f, 100f),
                        onValueChange = { onFaderChange(index, it.toDouble()) },
                        valueRange = 0f..100f,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Where it should have been, drawn on the same track so the
                    // gap is visible rather than needing arithmetic. It takes the
                    // height of the fader, so nothing moves when it appears.
                    val target = referencePositions?.getOrElse(index) { null }
                    if (target != null) {
                        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                            val usable = size.width - 20.dp.toPx()
                            val x = 10.dp.toPx() + usable * (target / 100.0).toFloat()
                            drawLine(
                                color = TrainerColours.Correct,
                                start = androidx.compose.ui.geometry.Offset(x, 0f),
                                end = androidx.compose.ui.geometry.Offset(x, size.height),
                                strokeWidth = 2.dp.toPx(),
                            )
                        }
                    }
                }
                Text(
                    "${position.toInt()}",
                    fontSize = 10.sp,
                    color = TrainerColours.Muted,
                    modifier = Modifier.width(26.dp),
                )
                Text(
                    when {
                        // Its room is taken from the start, or the faders would
                        // get shorter when the figures appear.
                        !revealed -> ""
                        isAnchor -> "0"
                        withinTolerance -> "ok"
                        else -> {
                            val d = deviation ?: 0.0
                            Words.figure("${if (d > 0) "+" else ""}${"%.1f".format(Locale.ROOT, d)}").text
                        }
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isAnchor -> TrainerColours.Accent
                        withinTolerance -> TrainerColours.Correct
                        else -> TrainerColours.Wrong
                    },
                    modifier = Modifier.width(42.dp),
                )
            }
        }
        Text(
            (if (revealed) Instructions.FADER_MARKS else Instructions.FADERS).text,
            fontSize = 10.sp,
            color = if (!revealed) TrainerColours.Muted else TrainerColours.Accent,
        )
    }
}


