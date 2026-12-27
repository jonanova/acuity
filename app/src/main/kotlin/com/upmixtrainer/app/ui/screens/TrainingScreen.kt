package com.upmixtrainer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
 * scrolls; the verdict and the controls below it always stay in view.
 */
@Composable
fun TrainingScreen(
    viewModel: TrainingViewModel,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Title and the way out, on one line. Leaving a session was previously
        // impossible without finishing all its trials or killing the
        // application: onFinished existed but only fired on completion, and
        // there was no back handling at all.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.categoryTitle.text.uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onFinished) { Text(tr("End session", "Training beenden")) }
        }

        val hasQuestion = state.trial > 0
        if (hasQuestion) {
            Question(state, viewModel, Modifier.weight(1f, fill = false))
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

        state.feedback?.let { feedback ->
            Text(
                text = feedback.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (state.referenceHidden) {
            Text(
                text = Instructions.REFERENCE_HIDDEN.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.clock?.let { ClockBar(it, startsWith = state.processedLabel.text) }
        state.sweep?.let { NotchSweep(it, enabled = !state.revealAnswer, viewModel::sweepTo) }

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
            )
        }
    }
}

/** What is asked, and the answers to choose from. */
@Composable
private fun Question(state: TrainingUiState, model: TrainingViewModel, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.trial) { scroll.scrollTo(0) }
    Column(
        modifier.verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(state.instruction.text, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = state.materialTitle.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.curves.isNotEmpty()) {
            val sweep = state.sweep
            ResponsePlot(
                curves = state.curves,
                // The plot of a sweep is the listener's notch, then the ringing.
                selectedIndex = if (sweep != null) 0.takeUnless { sweep.correct } else state.selectedIndex,
                correctIndex = if (sweep != null) 1 else state.correctIndex,
                revealAnswer = state.revealAnswer,
                onSelect = model::select,
                modifier = Modifier.fillMaxWidth(),
            )
        }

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
        contentPadding = NarrowPadding,
        colors = if (active) {
            ButtonDefaults.buttonColors(containerColor = colour, contentColor = AcuityColours.OnAccent)
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Level, trial and score, always visible, as on the desktop trainers. */
@Composable
private fun StatusStrip(
    level: Int,
    trial: Int,
    totalTrials: Int,
    scorePercent: Double,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        StatusItem(tr("Level", "Stufe"), level.toString())
        StatusItem(tr("Question", "Frage"), "$trial / $totalTrials")
        StatusItem(tr("Score", "Ergebnis"), Words.percent(scorePercent / 100.0).text)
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

