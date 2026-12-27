package com.upmixtrainer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upmixtrainer.app.ui.components.ResponsePlot
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.app.ui.theme.AcuityMetrics
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.CORRECT_ANSWER
import com.upmixtrainer.training.Instructions
import com.upmixtrainer.training.ListeningHint
import com.upmixtrainer.training.SessionProgress
import com.upmixtrainer.training.Verdicts
import com.upmixtrainer.training.YOUR_ANSWER

/**
 * The training screen.
 *
 * Layout follows the desktop trainers that listeners already know: instructions
 * on the left, the candidate response plot dominating the screen, the A/B pair
 * and a commit button along the bottom, and a persistent status strip showing
 * level, trial and score.
 *
 * On a phone the same elements stack vertically, with the plot still given the
 * most space, because the plot is where the answer is chosen. What does not fit
 * scrolls; the controls always stay in view.
 */
@Composable
fun TrainingScreen(
    viewModel: TrainingViewModel,
    /** Opens the page of the manual about an exercise. */
    onHelp: (categoryId: String) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Without this, the back gesture closed the whole application rather than
    // leaving the session, which is not what it means anywhere else on the
    // platform.
    BackHandler(onBack = onFinished)

    // Next after the last question ends the session, so it also leaves it.
    LaunchedEffect(state.summary) { if (state.summary != null) onFinished() }

    val scroll = rememberScrollState()
    LaunchedEffect(state.trial, state.revealAnswer) { scroll.scrollTo(0) }
    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // On a phone lying on its side the controls alone fill the height. Then all of it scrolls.
        val low = maxHeight < 400.dp
        Column(
            modifier = (if (low) Modifier.verticalScroll(scroll) else Modifier).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The title has a line of its own. Beside a button there is no room for
            // the long words of German, which were cut in two there.
            Column {
                Text(
                    text = state.categoryTitle.text.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { state.categoryId?.let(onHelp) },
                        // Its text lines up with the title, the glow of a tap goes a little beyond.
                        modifier = Modifier.offset(x = (-8).dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text(tr("What should I listen for?", "Worauf soll ich achten?"), fontSize = 13.sp)
                    }
                    OutlinedButton(onClick = onFinished, contentPadding = PaddingValues(horizontal = 14.dp)) {
                        Text(tr("End session", "Training beenden"), fontSize = 13.sp)
                    }
                }
            }

            val hasQuestion = state.trial > 0
            if (hasQuestion) {
                Question(state, viewModel, scroll.takeUnless { low }, if (low) Modifier else Modifier.weight(1f, fill = false))
            } else if (state.loading) {
                LoadingSign(tr("Loading the first question\u2026", "Die erste Frage wird geladen\u2026"))
            }

            state.warning?.let { warning ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(warning.text, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = viewModel::dismissWarning) { Text("OK") }
                    }
                }
            }

            if (state.referenceHidden) {
                Text(
                    text = Instructions.REFERENCE_HIDDEN.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.clock?.let { ClockBar(it, startsWith = state.processedLabel.text) }
            if (!state.revealAnswer) state.sweep?.let { NotchSweep(it, enabled = true, viewModel::sweepTo) }

            // A mix has nothing to be compared with until it is handed in.
            if (hasQuestion && (state.faders == null || state.revealAnswer)) {
                ComparisonControls(state, viewModel)
            }

            // A question that failed to load cannot be answered, only skipped.
            val canContinue = state.revealAnswer || state.loadFailed
            if (hasQuestion && state.loading) {
                LoadingSign(tr("Loading the next question\u2026", "Die nächste Frage wird geladen\u2026"))
            } else if (hasQuestion || canContinue) {
                Button(
                    onClick = if (canContinue) viewModel::nextQuestion else viewModel::submit,
                    enabled = canContinue || state.selectedIndex != null ||
                        state.sweep != null || state.faders != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (canContinue) tr("Next question", "Nächste Frage") else tr("Confirm answer", "Antwort bestätigen"))
                }
            }

            if (hasQuestion) {
                StatusStrip(
                    level = state.level,
                    trial = state.trial,
                    totalTrials = state.totalTrials,
                    scorePercent = state.scorePercent,
                    progress = state.progress,
                )
            }
        }
    }
}

/** What to listen for next time, set apart from the verdict. */
@Composable
private fun Hint(hint: ListeningHint) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(tr("LISTEN FOR", "ACHTE AUF"), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(hint.listenFor.text, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
        hint.why?.let { Text(it.text, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** What is asked, or how it was answered, and the answers to choose from. */
@Composable
private fun Question(
    state: TrainingUiState,
    model: TrainingViewModel,
    /** How far it is scrolled, if it does that by itself and not with the whole screen. */
    scroll: ScrollState?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val room = maxHeight
        Column(if (scroll != null) Modifier.verticalScroll(scroll) else Modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.curves.isEmpty()) {
                Task(state)
            } else {
                // The first of the answers below shows its top edge: otherwise nobody would look for them there.
                val more = if (state.revealAnswer || state.optionLabels.isNotEmpty()) 40.dp else 0.dp
                TextAndPlot(room - more, text = { Task(state) }) {
                    val sweep = state.sweep
                    ResponsePlot(
                        curves = state.curves,
                        // The plot of a sweep is the listener's notch, then the ringing.
                        selectedIndex = if (sweep != null) 0.takeUnless { sweep.correct } else state.selectedIndex,
                        correctIndex = if (sweep != null) 1 else state.correctIndex,
                        revealAnswer = state.revealAnswer,
                        onSelect = model::select,
                    )
                }
            }

            // Once it is only there to be looked at, it leaves its place to the plot.
            if (state.revealAnswer) state.sweep?.let { NotchSweep(it, enabled = false, onSweep = {}) }
            state.faders?.let { FaderBank(it, enabled = !state.revealAnswer, model::moveFader) }

            // The option grid is always present, even when a plot is shown: the plot
            // is the fast path for people who think in curves, the grid is the
            // accessible path and the only path for non-spectral categories.
            AnswerGrid(
                labels = state.optionLabels.map { it.text },
                badges = state.optionBadges,
                selectedIndex = state.selectedIndex,
                correctIndex = state.correctIndex,
                revealAnswer = state.revealAnswer,
                onSelect = model::select,
            )
        }
    }
}

/** The question and what plays, and after the answer the verdict in their place. */
@Composable
private fun Task(state: TrainingUiState) {
    val feedback = state.feedback
    Column(verticalArrangement = Arrangement.spacedBy(if (feedback == null) 12.dp else 8.dp)) {
        Text((feedback ?: state.instruction).text, style = MaterialTheme.typography.bodyMedium)
        if (feedback == null) {
            Text(
                text = state.materialTitle.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.levelChange?.let {
            Text(it.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
        state.hint?.let { Hint(it) }
    }
}

/** The [plot] below the [text], as high as [room] allows, so that both can be seen without scrolling. */
@Composable
private fun TextAndPlot(room: Dp, text: @Composable () -> Unit, plot: @Composable () -> Unit) {
    Layout({
        Box { text() }
        Box { plot() }
    }) { (textBox, plotBox), constraints ->
        val above = textBox.measure(constraints.copy(minHeight = 0))
        val top = above.height + 12.dp.roundToPx()
        val height = (room - top.toDp()).coerceIn(100.dp, 260.dp).roundToPx()
        val below = plotBox.measure(Constraints.fixed(constraints.maxWidth, height))
        layout(constraints.maxWidth, top + height) {
            above.place(0, 0)
            below.place(0, top)
        }
    }
}

/** As high as the main button, whose place it takes. */
@Composable
private fun LoadingSign(text: String) {
    Row(
        Modifier.fillMaxWidth().height(AcuityMetrics.TouchTarget),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AnswerGrid(
    labels: List<String>,
    badges: List<String>,
    selectedIndex: Int?,
    correctIndex: Int?,
    revealAnswer: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = 8.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = ((maxWidth + gap) / (130.dp + gap)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in labels.indices.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (index in row) {
                        AnswerButton(
                            label = labels[index],
                            badge = badges.getOrNull(index).orEmpty(),
                            fill = when {
                                revealAnswer && index == correctIndex -> AcuityColours.Correct
                                revealAnswer && index == selectedIndex -> AcuityColours.Wrong
                                index == selectedIndex -> AcuityColours.Accent
                                else -> null
                            },
                            enabled = !revealAnswer,
                            onClick = { onSelect(index) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // A last row that is not full keeps the width of the others.
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun AnswerButton(
    label: String,
    badge: String,
    /** The colour of a choice or a verdict; null for an answer without either. */
    fill: Color?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = fill ?: MaterialTheme.colorScheme.surfaceVariant
    val content = if (fill != null) AcuityColours.OnAccent else MaterialTheme.colorScheme.onSurfaceVariant
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = NarrowPadding,
        // Disabled is when the colours matter most: they are the verdict.
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container,
            disabledContentColor = content,
        ),
    ) {
        if (badge.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge, fontSize = 11.sp)
            }
        }
        Text(
            text = label,
            modifier = Modifier.padding(start = 6.dp),
            fontSize = 13.sp,
        )
    }
}

/** For buttons that share a row: Material's own 24 dp leave no room for a word. */
private val NarrowPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)

/**
 * The versions to compare.
 *
 * These are the most used controls in the app, so they get the largest touch
 * targets and the clearest state. They are labelled with the category's own
 * words ("Flat" / "EQ"), except in two-interval questions: there they are "1"
 * and "2", because the words would give the answer away.
 *
 * After the answer the changed version is called "Correct", and a wrong answer
 * is there to be heard beside it. A right one would sound the same, except
 * for a notch: that is right if it is near enough. A mix is compared with the
 * reference, which is one good balance and not the only correct one.
 */
@Composable
private fun ComparisonControls(
    state: TrainingUiState,
    model: TrainingViewModel,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.activeSlot != null) {
            for (slot in 0..1) {
                ComparisonButton(
                    label = "${slot + 1}",
                    active = state.activeSlot == slot,
                    onClick = { model.selectPresentation(slot) },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            ComparisonButton(
                label = state.referenceLabel.text,
                active = state.isPlaying && state.activePath == ComparisonPath.A,
                onClick = { model.switchTo(ComparisonPath.A) },
                enabled = !state.referenceHidden,
                modifier = Modifier.weight(1f),
            )
            ComparisonButton(
                label = (if (state.revealAnswer && state.faders == null) CORRECT_ANSWER else state.processedLabel).text,
                active = state.isPlaying && state.activePath == ComparisonPath.B &&
                    state.audition != Audition.YOURS,
                onClick = { model.switchTo(ComparisonPath.B) },
                modifier = Modifier.weight(1f),
                colour = if (state.revealAnswer) AcuityColours.Correct else AcuityColours.Accent,
            )
            val sweep = state.sweep
            val yoursDiffers = if (sweep != null) {
                sweep.valueHz != sweep.targetHz
            } else {
                state.selectedIndex != state.correctIndex
            }
            if (state.revealAnswer && yoursDiffers) {
                ComparisonButton(
                    label = YOUR_ANSWER.text,
                    active = state.audition == Audition.YOURS,
                    onClick = model::auditionChosen,
                    modifier = Modifier.weight(1f),
                    colour = AcuityColours.Wrong,
                )
            }
        }
    }
}

@Composable
private fun ComparisonButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** The colour while it plays. */
    colour: Color = AcuityColours.Accent,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        contentPadding = PaddingValues(4.dp),
        colors = if (active) {
            ButtonDefaults.buttonColors(containerColor = colour, contentColor = AcuityColours.OnAccent)
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(label, fontSize = 13.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
    }
}

/** Level, trial, score and the way to the next level, always visible, as on the desktop trainers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusStrip(
    level: Int,
    trial: Int,
    totalTrials: Int,
    scorePercent: Double,
    progress: SessionProgress?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            StatusItem(tr("Level", "Stufe"), level.toString())
            StatusItem(tr("Question", "Frage"), "$trial / $totalTrials")
            StatusItem(tr("Score", "Ergebnis"), Words.percent(scorePercent / 100.0).text)
        }
        progress?.let { NextLevel(it) }
    }
}

/** A bar that is full when the next level is reached. */
@Composable
private fun NextLevel(progress: SessionProgress) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(progress.correctToAdvance) { index ->
            Box(
                Modifier
                    .size(width = 18.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (index < progress.correctStreak || progress.atTopLevel) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
            )
        }
        Text(
            if (progress.atTopLevel) tr("Top level", "Höchste Stufe") else Verdicts.correctInARow(progress.correctStreak, progress.correctToAdvance).text,
            modifier = Modifier.padding(start = 4.dp),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusItem(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

