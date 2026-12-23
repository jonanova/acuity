package com.upmixtrainer.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upmixtrainer.app.ui.components.ResponsePlot
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.dsp.ComparisonPath

/**
 * The training screen.
 *
 * Layout follows the desktop trainers that listeners already know: instructions
 * on the left, the candidate response plot dominating the screen, the A/B pair
 * and a commit button along the bottom, and a persistent status strip showing
 * level, trial and score.
 *
 * On a phone the same elements stack vertically, with the plot still given the
 * most space, because the plot is where the answer is chosen.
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
                text = state.categoryTitle.uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onFinished) { Text("End session") }
        }

        state.warning?.let { warning ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(warning, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = viewModel::dismissWarning) { Text("Dismiss") }
                }
            }
        }

        Text(
            text = state.materialTitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.curves.isNotEmpty()) {
            ResponsePlot(
                curves = state.curves,
                selectedIndex = state.selectedIndex,
                correctIndex = state.correctIndex,
                revealAnswer = state.revealAnswer,
                onSelect = viewModel::select,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // The option grid is always present, even when a plot is shown: the plot
        // is the fast path for people who think in curves, the grid is the
        // accessible path and the only path for non-spectral categories.
        AnswerGrid(
            labels = state.optionLabels,
            badges = state.optionBadges,
            selectedIndex = state.selectedIndex,
            correctIndex = state.correctIndex,
            revealAnswer = state.revealAnswer,
            onSelect = viewModel::select,
            modifier = Modifier.weight(1f, fill = false),
        )

        state.feedback?.let { feedback ->
            Text(
                text = feedback,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (state.referenceHidden) {
            Text(
                text = "The balanced mix stays hidden until you answer.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ComparisonControls(state, viewModel)

        // A question that failed to load cannot be answered, only skipped.
        val canContinue = state.revealAnswer || state.loadFailed
        Button(
            onClick = if (canContinue) viewModel::nextQuestion else viewModel::submit,
            enabled = canContinue || state.selectedIndex != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (canContinue) "Next" else "Done")
        }

        StatusStrip(
            level = state.level,
            trial = state.trial,
            totalTrials = state.totalTrials,
            scorePercent = state.scorePercent,
        )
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
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(count = labels.size) { index ->
            val fill = when {
                revealAnswer && index == correctIndex -> AcuityColours.Correct
                revealAnswer && index == selectedIndex -> AcuityColours.Wrong
                index == selectedIndex -> AcuityColours.Accent
                else -> null
            }
            val container = fill ?: MaterialTheme.colorScheme.surfaceVariant
            val content = if (fill != null) AcuityColours.OnAccent else MaterialTheme.colorScheme.onSurfaceVariant

            Button(
                onClick = { onSelect(index) },
                enabled = !revealAnswer,
                // Disabled is when the colours matter most: they are the verdict.
                colors = ButtonDefaults.buttonColors(
                    containerColor = container,
                    contentColor = content,
                    disabledContainerColor = container,
                    disabledContentColor = content,
                ),
            ) {
                badges.getOrNull(index)?.takeIf { it.isNotEmpty() }?.let { badge ->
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
                    text = labels[index],
                    modifier = Modifier.padding(start = 6.dp),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

/**
 * The versions to compare.
 *
 * These are the most used controls in the app, so they get the largest touch
 * targets and the clearest state. They are labelled with the category's own
 * words ("Flat" / "EQ"), except in two-interval questions: there they are "1"
 * and "2", because the words would give the answer away.
 *
 * After the answer the changed version is called "Correct", and a wrong answer
 * is there to be heard beside it. A right one would sound the same.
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
                label = state.referenceLabel,
                active = state.activePath == ComparisonPath.A,
                onClick = { model.switchTo(ComparisonPath.A) },
                enabled = !state.referenceHidden,
                modifier = Modifier.weight(1f),
            )
            ComparisonButton(
                label = if (state.revealAnswer) "Correct" else state.processedLabel,
                active = state.activePath == ComparisonPath.B && state.audition != Audition.YOURS,
                onClick = { model.switchTo(ComparisonPath.B) },
                modifier = Modifier.weight(1f),
                colour = if (state.revealAnswer) AcuityColours.Correct else AcuityColours.Accent,
            )
            if (state.revealAnswer && state.selectedIndex != state.correctIndex) {
                ComparisonButton(
                    label = "Yours",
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
        colors = if (active) {
            ButtonDefaults.buttonColors(containerColor = colour, contentColor = AcuityColours.OnAccent)
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(label)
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
        StatusItem("Skill level", level.toString())
        StatusItem("Trial", "$trial / $totalTrials")
        StatusItem("Score", String.format("%.0f %%", scorePercent))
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

