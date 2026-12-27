package com.upmixtrainer.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.PartScore
import com.upmixtrainer.training.SavedLabels
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TrainingStatistics
import com.upmixtrainer.training.resultLine
import com.upmixtrainer.training.resultTitle

/**
 * Lifetime training history.
 *
 * The headline numbers answer "how am I doing", and the per-category breakdown
 * answers "at what". The confusion list is the most useful part of all: it
 * turns "62 % correct" into "you keep hearing 250 Hz as 315 Hz", which is
 * something a listener can actually work on.
 */
@Composable
fun StatisticsScreen(
    statistics: TrainingStatistics,
    lastSession: List<SessionSummary>,
    mixCheckScores: List<PartScore>,
    storeLocation: String,
    onClearAll: () -> Unit,
    onClearCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Progress", "Fortschritt"), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            if (statistics.totalQuestions > 0) {
                OutlinedButton(onClick = onClearAll) { Text(tr("Delete everything", "Alles löschen")) }
            }
        }

        // Above the early return: a practice run has a score to show here and
        // still leaves the recorded count at zero.
        if (lastSession.isNotEmpty()) {
            ResultCard(lastSession.resultTitle, lastSession.map { it.resultLine })
        }
        if (mixCheckScores.isNotEmpty()) ResultCard(Words("Last mix check", "Letzter Mix-Check"), mixCheckScores.map { it.text })

        if (statistics.totalQuestions == 0) {
            Text(
                AppInfo.NO_RESULTS.text,
                color = TrainerColours.Muted,
            )
            StoreFooter(storeLocation)
            return@Column
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeadlineCard(tr("Questions", "Fragen"), statistics.totalQuestions.toString(), Modifier.weight(1f))
            HeadlineCard(
                tr("Correct", "Richtig"),
                statistics.totalCorrect.toString(),
                Modifier.weight(1f),
                TrainerColours.Correct,
            )
            HeadlineCard(
                tr("Wrong", "Falsch"),
                statistics.totalWrong.toString(),
                Modifier.weight(1f),
                TrainerColours.Wrong,
            )
            HeadlineCard(
                tr("Hit rate", "Trefferquote"),
                Words.percent(statistics.overallAccuracy).text,
                Modifier.weight(1f),
                TrainerColours.Accent,
            )
            HeadlineCard(tr("Sessions", "Trainings"), statistics.totalSessions.toString(), Modifier.weight(1f))
        }

        Text(tr("By exercise", "Nach Übung"), style = MaterialTheme.typography.titleMedium)

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val ordered = statistics.categories.sortedByDescending { it.lastPlayedEpochMs }
            items(ordered.size) { index ->
                CategoryCard(ordered[index], onClearCategory)
            }
        }

        StoreFooter(storeLocation)
    }
}

/** Score per part of the last session that asked mix check questions. */
@Composable
private fun ResultCard(title: Words, lines: List<Words>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title.text, style = MaterialTheme.typography.titleSmall)
            for (line in lines) Text(line.text, fontSize = 12.sp)
        }
    }
}

@Composable
private fun StoreFooter(storeLocation: String) {
    Text(
        tr("Saved in ", "Gespeichert in ") + storeLocation,
        fontSize = 11.sp,
        color = TrainerColours.Muted,
    )
}

@Composable
private fun HeadlineCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColour: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label.uppercase(), fontSize = 10.sp, color = TrainerColours.Muted)
            Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = valueColour)
        }
    }
}

@Composable
private fun CategoryCard(
    statistics: CategoryStatistics,
    onClearCategory: (String) -> Unit,
) {
    val title = runCatching { CategoryRegistry.entry(statistics.categoryId).workingTitle.text }
        .getOrDefault(statistics.categoryId)

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                OutlinedButton(onClick = { onClearCategory(statistics.categoryId) }) {
                    Text(tr("Delete", "Löschen"), fontSize = 11.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Stat(tr("Questions", "Fragen"), statistics.questions.toString())
                Stat(tr("Correct", "Richtig"), statistics.correct.toString(), TrainerColours.Correct)
                Stat(tr("Wrong", "Falsch"), statistics.wrong.toString(), TrainerColours.Wrong)
                Stat(tr("Hit rate", "Trefferquote"), Words.percent(statistics.accuracy).text, TrainerColours.Accent)
                Stat(tr("Best level", "Beste Stufe"), statistics.bestLevel.toString())
                Stat(tr("Current level", "Stufe jetzt"), statistics.lastLevel.toString())
                Stat(tr("Time per answer", "Zeit pro Antwort"), "${statistics.meanResponseTimeMs / 1000} s")
                Stat(tr("Sessions", "Trainings"), statistics.sessions.toString())
                if (statistics.practiceQuestions > 0) {
                    // Effort, kept separate from ability on purpose.
                    Stat(tr("Practised", "Geübt"), statistics.practiceQuestions.toString(), TrainerColours.Muted)
                }
            }

            AccuracyBar(statistics.correct, statistics.wrong)

            if (statistics.levels.isNotEmpty()) {
                Text(tr("Hit rate on every level", "Trefferquote auf jeder Stufe"), fontSize = 11.sp, color = TrainerColours.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (level in statistics.levels.sortedBy { it.level }) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("L${level.level}", "S${level.level}"), fontSize = 10.sp, color = TrainerColours.Muted)
                            Text(
                                Words.percent(level.accuracy).text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text("${level.questions}", fontSize = 9.sp, color = TrainerColours.Muted)
                        }
                    }
                }
            }

            val confusions = statistics.topConfusions(5)
            if (confusions.isNotEmpty()) {
                Text(tr("Most common mistakes", "Häufigste Fehler"), fontSize = 11.sp, color = TrainerColours.Muted)
                for (entry in confusions) {
                    val chosen = SavedLabels.of(statistics.categoryId, entry.chosenLabel)
                    val correct = SavedLabels.of(statistics.categoryId, entry.correctLabel)
                    Text(
                        "${entry.count} \u00d7 " + tr("${chosen.en} instead of ${correct.en}", "${chosen.de} statt ${correct.de}"),
                        fontSize = 12.sp,
                        color = TrainerColours.Wrong,
                    )
                }
            }
        }
    }
}

/** Proportional bar; far faster to read than two numbers side by side. */
@Composable
private fun AccuracyBar(correct: Int, wrong: Int) {
    val total = (correct + wrong).coerceAtLeast(1)
    Row(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (correct > 0) {
            Box(
                Modifier
                    .weight(correct.toFloat() / total)
                    .fillMaxSize()
                    .background(TrainerColours.Correct),
            )
        }
        if (wrong > 0) {
            Box(
                Modifier
                    .weight(wrong.toFloat() / total)
                    .fillMaxSize()
                    .background(TrainerColours.Wrong),
            )
        }
    }
}

@Composable
private fun Stat(
    label: String,
    value: String,
    colour: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        Text(label.uppercase(), fontSize = 9.sp, color = TrainerColours.Muted)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colour)
    }
}

