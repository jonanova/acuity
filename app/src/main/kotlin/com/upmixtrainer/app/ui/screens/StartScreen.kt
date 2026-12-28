package com.upmixtrainer.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.app.ui.AppUiState
import com.upmixtrainer.app.ui.AppViewModel
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.CategoryEntry
import com.upmixtrainer.training.CategoryFamily
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.RotationMode
import com.upmixtrainer.training.resultLine
import com.upmixtrainer.training.resultTitle

/**
 * Building a session.
 *
 * The same content as the desktop start screen, stacked rather than laid out
 * in columns: a handheld has height to scroll and no width to spare, so the
 * category families run down the screen instead of side by side.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartScreen(
    state: AppUiState,
    model: AppViewModel,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Spacer(Modifier.height(14.dp))
                Text(tr("Build a session", "Training zusammenstellen"), fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${state.sessionMode.displayName.text}: ${state.sessionMode.consequence.text}.",
                    fontSize = 12.sp,
                    color = AcuityColours.Muted,
                )
                Spacer(Modifier.height(4.dp))
                val own = when (val count = state.ownTracks.size) {
                    0 -> ""
                    1 -> tr(" and your own track", " und dein eigenes Lied")
                    else -> tr(" and $count of your own tracks", " und $count eigene Lieder")
                }
                Text(tr("Music: the built-in set", "Musik: die eingebauten Lieder") + own, fontSize = 11.sp, color = AcuityColours.Dim)
                Text(
                    if (state.profile.isCalibrated) tr("You hear: ", "Du hörst: ") + state.profile.usableRangeLabel.text
                    else tr("Hearing: not measured yet", "Gehör: noch nicht gemessen"),
                    fontSize = 11.sp,
                    color = AcuityColours.Dim,
                )
            }

            if (state.lastSession.isNotEmpty()) {
                item { InfoNote((listOf(state.lastSession.resultTitle) + state.lastSession.map { it.resultLine }).joinToString("\n") { it.text }) }
            }

            item { SectionLabel(tr("One exercise or several?", "Eine Übung oder mehrere?")) }
            item {
                RotationCard(
                    selected = state.rotationMode == RotationMode.MIXED,
                    title = RotationMode.MIXED.title.text,
                    description = RotationMode.MIXED.description.text,
                    onClick = { model.setRotationMode(RotationMode.MIXED) },
                )
            }
            item {
                RotationCard(
                    selected = state.rotationMode == RotationMode.FOCUS,
                    title = RotationMode.FOCUS.title.text,
                    description = RotationMode.FOCUS.description.text,
                    onClick = { model.setRotationMode(RotationMode.FOCUS) },
                )
            }

            item {
                val count = if (state.rotationMode == RotationMode.FOCUS) 1 else state.selectedCategories.size
                SectionLabel(tr("Exercises", "Übungen"), tr("$count selected", "$count ausgewählt"))
            }

            items(CategoryRegistry.playableByFamily()) { (family, members) ->
                FamilyCard(family, members, state, model)
            }

            item { SectionLabel(tr("How many questions?", "Wie viele Fragen?")) }
            item { TrialStepper(state.questionCount, model::setQuestionCount) }

            item {
                // In German they are too long for one row.
                FlowRow(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val focus = state.rotationMode == RotationMode.FOCUS
                    GhostButton(tr("Select all", "Alle auswählen"), enabled = !focus) { model.selectAllCategories() }
                    GhostButton(tr("Select none", "Keine auswählen"), enabled = !focus) { model.clearCategorySelection() }
                    GhostButton(tr("Weak spots", "Schwächen"), enabled = state.hasWeakSpots, accent = true) {
                        model.selectWeakestCategories()
                    }
                }
            }
        }

        StartBar(onStart)
    }
}

@Composable
private fun SectionLabel(text: String, trailing: String? = null) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = AcuityColours.Dim,
        )
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                trailing.uppercase(),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = AcuityColours.Accent,
            )
        }
    }
}

@Composable
private fun RotationCard(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AcuityColours.Selected else AcuityColours.Chrome)
            .border(
                1.dp,
                if (selected) AcuityColours.Accent else AcuityColours.Divider,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(top = 2.dp)
                .size(15.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(
                    2.dp,
                    if (selected) AcuityColours.Accent else AcuityColours.Disabled,
                    RoundedCornerShape(8.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier.size(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(AcuityColours.Accent),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(description, fontSize = 11.sp, color = AcuityColours.Muted)
        }
    }
}

@Composable
private fun FamilyCard(
    family: CategoryFamily,
    members: List<CategoryEntry>,
    state: AppUiState,
    model: AppViewModel,
) {
    val colour = AcuityColours.family(family)
    val focus = state.rotationMode == RotationMode.FOCUS
    val selectedCount = members.count { isChosen(state, it.id) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AcuityColours.Chrome)
            .border(1.dp, AcuityColours.Divider, RoundedCornerShape(10.dp)),
    ) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(colour))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                family.displayName.text.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = colour,
                modifier = Modifier.weight(1f),
            )
            Text("$selectedCount / ${members.size}", fontSize = 10.sp, color = AcuityColours.Dim)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AcuityColours.Divider))

        for (entry in members) {
            CategoryRow(
                entry = entry,
                chosen = isChosen(state, entry.id),
                focus = focus,
                stats = state.statistics.forCategory(entry.id),
                onClick = { model.chooseCategory(entry.id) },
            )
        }
    }
}

private fun isChosen(state: AppUiState, id: String): Boolean =
    if (state.rotationMode == RotationMode.FOCUS) {
        state.focusCategory == id
    } else {
        id in state.selectedCategories
    }

@Composable
private fun CategoryRow(
    entry: CategoryEntry,
    chosen: Boolean,
    focus: Boolean,
    stats: CategoryStatistics?,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (chosen) AcuityColours.Selected else Color.Transparent)
            .clickable(onClick = onClick)
            // Comfortably past the 48dp minimum touch target: these rows are
            // tapped repeatedly while building a session.
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionBox(chosen, round = focus)
        Spacer(Modifier.width(12.dp))
        Text(
            entry.workingTitle.text,
            fontSize = 13.sp,
            color = if (chosen) AcuityColours.Text else Color(0xFF97A0AB),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        AccuracyBar(stats?.accuracy, stats?.questions ?: 0)
        Spacer(Modifier.width(8.dp))
        LevelBadge(stats?.lastLevel, stats?.questions ?: 0)
    }
}

/**
 * A checkbox in mixed mode and a radio in focus mode.
 *
 * The shape carries the rule: focus allows one category, mixed allows many.
 * Saying it with the control avoids explaining it in text nobody reads.
 */
@Composable
private fun SelectionBox(chosen: Boolean, round: Boolean) {
    val shape = RoundedCornerShape(if (round) 9.dp else 4.dp)
    Box(
        Modifier
            .size(18.dp)
            .clip(shape)
            .background(if (chosen) AcuityColours.Accent else Color.Transparent)
            .border(if (chosen) 0.dp else 1.5.dp, AcuityColours.Disabled, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (chosen) {
            Text(
                "\u2713",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AcuityColours.OnAccent,
            )
        }
    }
}

/** Lifetime accuracy, or an empty track for a category never played. */
@Composable
private fun AccuracyBar(accuracy: Double?, questions: Int) {
    Box(
        Modifier
            .width(34.dp)
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(AcuityColours.Divider),
    ) {
        if (accuracy != null && questions > 0) {
            Box(
                Modifier
                    .fillMaxWidth(accuracy.toFloat().coerceIn(0f, 1f))
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (accuracy >= 0.6) AcuityColours.Correct else AcuityColours.Recording,
                    ),
            )
        }
    }
}

/**
 * The level reached, or a dash.
 *
 * A category never played shows a dash rather than "L1": claiming a level that
 * was never earned makes the badge meaningless everywhere else.
 */
@Composable
private fun LevelBadge(level: Int?, questions: Int) {
    val known = questions > 0 && level != null && level > 0
    Box(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(AcuityColours.Sunken)
            .border(
                1.dp,
                if (known) Color(0xFF2A3D49) else AcuityColours.Divider,
                RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            if (known) tr("L$level", "S$level") else "\u2014",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (known) AcuityColours.Accent else AcuityColours.Disabled,
        )
    }
}

@Composable
private fun GhostButton(
    label: String,
    enabled: Boolean = true,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val colour = when {
        !enabled -> AcuityColours.Disabled
        accent -> AcuityColours.Accent
        else -> AcuityColours.Body
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(
                1.dp,
                if (accent && enabled) Color(0xFF4A6470) else AcuityColours.Outline,
                RoundedCornerShape(8.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, fontSize = 12.sp, color = colour)
    }
}

/**
 * Session length.
 *
 * Stepped rather than a slider: the engine accepts 10 to 50, and a stepper
 * cannot land on a value that would be rejected.
 */
@Composable
private fun TrialStepper(value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Questions", "Fragen"), fontSize = 12.sp, color = AcuityColours.Muted)
        Spacer(Modifier.width(12.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(AcuityColours.Sunken)
                .border(1.dp, AcuityColours.Outline, RoundedCornerShape(8.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperKey("\u2212", value > AppViewModel.MIN_TRIALS) { onChange(value - 5) }
            Box(Modifier.width(1.dp).height(22.dp).background(AcuityColours.Outline))
            Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                Text("$value", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(Modifier.width(1.dp).height(22.dp).background(AcuityColours.Outline))
            StepperKey("+", value < AppViewModel.MAX_TRIALS) { onChange(value + 5) }
        }
    }
}

@Composable
private fun StepperKey(glyph: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            fontSize = 16.sp,
            color = if (enabled) AcuityColours.Body else AcuityColours.Disabled,
        )
    }
}

/** The start action, pinned so it never scrolls out of reach. */
@Composable
private fun StartBar(onStart: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(AcuityColours.Divider))
        Box(
            Modifier
                .fillMaxWidth()
                .background(AcuityColours.Chrome)
                .padding(16.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AcuityColours.Accent)
                    .clickable(onClick = onStart)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tr("Start session", "Training starten"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AcuityColours.OnAccent,
                )
            }
        }
    }
}

