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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.CategoryEntry
import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.CategoryFamily
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.Palette
import com.upmixtrainer.training.RotationMode

/** The colour that identifies each family in the picker. */
fun familyColour(family: CategoryFamily): Color = Color(Palette.familyColour(family))


/**
 * Building a session.
 *
 * Everything needed to start, and nothing else. What used to live here as well
 * — files, calibration, the channel check — moved into Preferences, because
 * those are set once and then never touched, while this screen is crossed
 * every single time.
 *
 * The whole screen is fixed height with no scrolling. If a control cannot be
 * seen without scrolling, it may as well not exist, and the one that suffered
 * most from that was the start button.
 */
@Composable
fun StartScreen(
    state: DesktopUiState,
    model: DesktopTrainerModel,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        // The content takes the remaining height so the action bar stays
        // pinned to the bottom edge. Select all, Clear and Start are the
        // controls you reach for most, and they should be in the same place
        // regardless of how many categories a family happens to have.
        Column(
            Modifier
                .weight(1f)
                .padding(start = 26.dp, end = 26.dp, top = 20.dp, bottom = 16.dp),
        ) {
            StartHeader(state)
            Spacer(Modifier.height(24.dp))
            SectionLabel(tr("One exercise or several?", "Eine Übung oder mehrere?"))
            Spacer(Modifier.height(8.dp))
            RotationCards(state, model)
            Spacer(Modifier.height(18.dp))
            CategoryPickerHeading(state)
            Spacer(Modifier.height(8.dp))
            CategoryPicker(state, model)
        }
        ActionBar(state, model)
    }
}

@Composable
private fun StartHeader(state: DesktopUiState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(tr("Build a session", "Training zusammenstellen"), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "${state.sessionMode.displayName.text}: ${state.sessionMode.consequence.text}.",
                fontSize = 12.sp,
                color = TrainerColours.Muted,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            val trackCount = state.tracks.size
            val source = if (trackCount == 0) {
                tr("the built-in set", "die eingebauten Lieder")
            } else {
                if (trackCount == 1) tr("your own track", "dein eigenes Lied")
                else tr("$trackCount of your own tracks", "$trackCount eigene Lieder")
            }
            FactLine(tr("Music: ", "Musik: "), source)
            Spacer(Modifier.height(3.dp))
            if (state.profile.isCalibrated) {
                FactLine(tr("You hear: ", "Du hörst: "), state.profile.usableRangeLabel.text)
            } else {
                FactLine(tr("Hearing: ", "Gehör: "), tr("not measured yet", "noch nicht gemessen"), warn = true)
            }
        }
    }
}

/** A muted label with one emphasised value, used for the at-a-glance facts. */
@Composable
private fun FactLine(label: String, value: String, warn: Boolean = false) {
    Row {
        Text(label, fontSize = 11.sp, color = ShellColours.Dim)
        Text(
            value,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (warn) ShellColours.Recording else ShellColours.Body,
        )
    }
}

@Composable
private fun SectionLabel(text: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            color = ShellColours.Dim,
        )
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                trailing.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = TrainerColours.Accent,
            )
        }
    }
}

@Composable
private fun RotationCards(state: DesktopUiState, model: DesktopTrainerModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        RotationCard(
            modifier = Modifier.weight(1f),
            selected = state.rotationMode == RotationMode.MIXED,
            title = RotationMode.MIXED.title.text,
            description = RotationMode.MIXED.description.text,
            onClick = { model.setRotationMode(RotationMode.MIXED) },
        )
        RotationCard(
            modifier = Modifier.weight(1f),
            selected = state.rotationMode == RotationMode.FOCUS,
            title = RotationMode.FOCUS.title.text,
            description = RotationMode.FOCUS.description.text,
            onClick = { model.setRotationMode(RotationMode.FOCUS) },
        )
    }
}

@Composable
private fun RotationCard(
    modifier: Modifier,
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color(0xFF15222B) else ShellColours.Chrome)
            .border(
                1.dp,
                if (selected) TrainerColours.Accent else Color(0xFF2A313B),
                RoundedCornerShape(9.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioDot(selected)
        Spacer(Modifier.width(11.dp))
        Column {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(description, fontSize = 11.sp, color = TrainerColours.Muted)
        }
    }
}

@Composable
private fun RadioDot(selected: Boolean) {
    Box(
        Modifier
            .padding(top = 2.dp)
            .size(13.dp)
            .clip(RoundedCornerShape(7.dp))
            .border(
                2.dp,
                if (selected) TrainerColours.Accent else Color(0xFF4A535F),
                RoundedCornerShape(7.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(5.dp).clip(RoundedCornerShape(3.dp)).background(TrainerColours.Accent))
        }
    }
}

@Composable
private fun CategoryPickerHeading(state: DesktopUiState) {
    val selected = if (state.rotationMode == RotationMode.FOCUS) 1 else state.mixedCategoryIds.size
    SectionLabel(tr("Exercises", "Übungen"), tr("$selected selected", "$selected ausgewählt"))
}

/**
 * The category picker.
 *
 * Grouped by family and laid out side by side rather than as one long list.
 * Four short columns fit without scrolling where fourteen rows would not, and
 * the grouping is itself useful: it is how an engineer thinks about what they
 * are weak at.
 *
 * Each row carries its level and accuracy, because choosing what to train is
 * exactly the moment that information is worth having.
 */
@Composable
private fun CategoryPicker(state: DesktopUiState, model: DesktopTrainerModel) {
    val families = CategoryRegistry.playableByFamily()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        for ((family, members) in families) {
            FamilyCard(
                modifier = Modifier.weight(1f),
                family = family,
                members = members,
                state = state,
                model = model,
            )
        }
    }
}

@Composable
private fun FamilyCard(
    modifier: Modifier,
    family: CategoryFamily,
    members: List<CategoryEntry>,
    state: DesktopUiState,
    model: DesktopTrainerModel,
) {
    val colour = familyColour(family)
    val focus = state.rotationMode == RotationMode.FOCUS
    val selectedCount = members.count { isChosen(state, it.id) }

    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ShellColours.Chrome)
            .border(1.dp, ShellColours.Divider, RoundedCornerShape(10.dp)),
    ) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(colour))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                family.displayName.text.uppercase(),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = colour,
                modifier = Modifier.weight(1f),
            )
            Text("$selectedCount / ${members.size}", fontSize = 10.sp, color = ShellColours.Dim)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF232A33)))

        for ((index, entry) in members.withIndex()) {
            if (index > 0) {
                Box(
                    Modifier
                        .padding(horizontal = 10.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFF1D232B)),
                )
            }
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

/** Whether a category is in the session as currently configured. */
private fun isChosen(state: DesktopUiState, id: String): Boolean =
    if (state.rotationMode == RotationMode.FOCUS) {
        state.categoryId == id
    } else {
        id in state.mixedCategoryIds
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
            .background(if (chosen) ShellColours.Selected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionBox(chosen, round = focus)
        Spacer(Modifier.width(9.dp))
        Text(
            entry.workingTitle.text,
            fontSize = 11.5.sp,
            color = if (chosen) MaterialTheme.colorScheme.onSurface else Color(0xFF97A0AB),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        AccuracyBar(stats?.accuracy)
        Spacer(Modifier.width(8.dp))
        LevelBadge(stats?.lastLevel)
    }
}

/**
 * A checkbox in mixed mode and a radio in focus mode.
 *
 * The shape carries the rule: focus allows one category, mixed allows many.
 * Saying so with the control itself avoids having to explain it in text that
 * nobody reads.
 */
@Composable
private fun SelectionBox(chosen: Boolean, round: Boolean) {
    val shape = RoundedCornerShape(if (round) 8.dp else 4.dp)
    Box(
        Modifier
            .size(15.dp)
            .clip(shape)
            .background(if (chosen) TrainerColours.Accent else Color.Transparent)
            .border(if (chosen) 0.dp else 1.5.dp, Color(0xFF454E5A), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (chosen) {
            Text(
                "\u2713",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF08121A),
            )
        }
    }
}

/** Lifetime accuracy, or an empty track for a category never played. */
@Composable
private fun AccuracyBar(accuracy: Double?) {
    Box(
        Modifier
            .width(34.dp)
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF232A33)),
    ) {
        if (accuracy != null && accuracy > 0.0) {
            Box(
                Modifier
                    .fillMaxWidth(accuracy.toFloat().coerceIn(0f, 1f))
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (accuracy >= 0.6) TrainerColours.Correct else ShellColours.Recording,
                    ),
            )
        }
    }
}

/**
 * The level reached, or a dash.
 *
 * A category never played shows a dash rather than "L1", because claiming a
 * level that was never earned makes the badge meaningless everywhere else.
 */
@Composable
private fun LevelBadge(level: Int?) {
    val known = level != null && level > 0
    Box(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(ShellColours.Sunken)
            .border(
                1.dp,
                if (known) Color(0xFF2A3D49) else Color(0xFF2A313B),
                RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            if (known) tr("L$level", "S$level") else "\u2014",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (known) TrainerColours.Accent else Color(0xFF5E6772),
        )
    }
}

/**
 * The action bar.
 *
 * Pinned to the bottom edge so the controls are always in the same place. The
 * whole bar is kept low and light: it is the frame around the choice, not the
 * choice itself, and a heavy bar competes with the categories above it.
 */
@Composable
private fun ActionBar(state: DesktopUiState, model: DesktopTrainerModel) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(ShellColours.Divider))
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(ShellColours.Chrome)
            .padding(horizontal = 26.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val focus = state.rotationMode == RotationMode.FOCUS
        GhostButton(tr("Select all", "Alle auswählen"), enabled = !focus) { model.selectAllCategories() }
        GhostButton(tr("Select none", "Keine auswählen"), enabled = !focus) { model.clearCategorySelection() }
        GhostButton(
            tr("Drill my weak spots", "Meine Schwächen üben"),
            enabled = state.hasWeakSpots,
            accent = true,
        ) { model.selectWeakestCategories() }

        Spacer(Modifier.width(8.dp))
        Text(tr("Questions", "Fragen"), fontSize = 11.sp, color = TrainerColours.Muted)
        Spacer(Modifier.width(2.dp))
        TrialStepper(state.questionCount, model::setQuestionCount)

        Spacer(Modifier.weight(1f))
        StartButton(
            enabled = state.canStart,
            onClick = model::startSession,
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
        !enabled -> Color(0xFF4A535F)
        accent -> TrainerColours.Accent
        else -> ShellColours.Body
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(7.dp))
            .border(
                1.dp,
                if (accent && enabled) Color(0xFF4A6470) else ShellColours.Outline,
                RoundedCornerShape(7.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .height(CONTROL_HEIGHT)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 11.sp, color = colour)
    }
}

/**
 * Session length.
 *
 * Stepped rather than a slider: the engine only accepts 10 to 50, and a
 * stepper cannot land on a value that will be rejected.
 */
@Composable
private fun TrialStepper(value: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .height(CONTROL_HEIGHT)
            .clip(RoundedCornerShape(7.dp))
            .background(ShellColours.Sunken)
            .border(1.dp, ShellColours.Outline, RoundedCornerShape(7.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperKey("\u2212", value > MIN_TRIALS) { onChange((value - 5).coerceAtLeast(MIN_TRIALS)) }
        Box(Modifier.width(1.dp).height(16.dp).background(ShellColours.Outline))
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            Text("$value", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.width(1.dp).height(16.dp).background(ShellColours.Outline))
        StepperKey("+", value < MAX_TRIALS) { onChange((value + 5).coerceAtMost(MAX_TRIALS)) }
    }
}

@Composable
private fun StepperKey(glyph: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .width(30.dp)
            .fillMaxHeight()
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            fontSize = 13.sp,
            color = if (enabled) ShellColours.Body else Color(0xFF4A535F),
        )
    }
}

@Composable
private fun StartButton(enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) TrainerColours.Accent else Color(0xFF2A313B))
            .clickable(enabled = enabled, onClick = onClick)
            .height(CONTROL_HEIGHT)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(11.dp)) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, 0f)
                lineTo(0f, size.height)
                lineTo(size.width, size.height / 2)
                close()
            }
            drawPath(path, if (enabled) Color(0xFF08121A) else Color(0xFF6E7884))
        }
        Text(
            tr("Start session", "Training starten"),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color(0xFF08121A) else Color(0xFF6E7884),
        )
    }
}

/**
 * One height for every control in the action bar.
 *
 * Buttons sized by their own padding and font end up all slightly different,
 * which reads as sloppy next to each other. The Start button was the worst of
 * it: a larger font and more padding made it noticeably taller than the rest
 * and left it touching the top and bottom of the bar.
 */
private val CONTROL_HEIGHT = 32.dp

private const val MIN_TRIALS = 10
private const val MAX_TRIALS = 50









