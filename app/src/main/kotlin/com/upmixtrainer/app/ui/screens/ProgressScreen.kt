package com.upmixtrainer.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.TrainingStatistics

/**
 * What has been recorded so far.
 *
 * Reads the same [TrainingStatistics] the desktop shows, from the same file
 * format, so the two views cannot disagree about what was achieved.
 */
@Composable
fun ProgressScreen(
    statistics: TrainingStatistics,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val categories = statistics.categories
        .filter { it.questions > 0 }
        .sortedByDescending { it.lastPlayedEpochMs }

    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text(tr("Progress", "Fortschritt"), fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(
                tr("Only your Assessments count here.", "Hier zählen nur deine Tests."),
                fontSize = 12.sp,
                color = AcuityColours.Muted,
            )
        }

        if (categories.isEmpty()) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AcuityColours.Chrome)
                        .padding(22.dp),
                ) {
                    Text(
                        AppInfo.NO_RESULTS.text,
                        fontSize = 12.sp,
                        color = AcuityColours.Muted,
                    )
                }
            }
            return@LazyColumn
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Headline(tr("Questions", "Fragen"), "${statistics.totalQuestions}", Modifier.weight(1f))
                Headline(
                    tr("Hit rate", "Treffer"),
                    Words.percent(statistics.overallAccuracy).text,
                    Modifier.weight(1f),
                )
                Headline(tr("Sessions", "Trainings"), "${statistics.totalSessions}", Modifier.weight(1f))
            }
        }

        items(categories) { category -> CategoryCard(category) }

        item {
            Box(
                Modifier
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, AcuityColours.Outline, RoundedCornerShape(8.dp))
                    .clickable(onClick = onClearAll)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(tr("Delete everything", "Alles löschen"), fontSize = 12.sp, color = AcuityColours.Wrong)
            }
        }
    }
}

@Composable
private fun Headline(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(AcuityColours.Chrome)
            .padding(14.dp),
    ) {
        Text(
            label.uppercase(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            color = AcuityColours.Dim,
        )
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CategoryCard(category: CategoryStatistics) {
    val title = runCatching { CategoryRegistry.entry(category.categoryId).workingTitle.text }
        .getOrDefault(category.categoryId)
    val accuracy = category.accuracy

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AcuityColours.Chrome)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(AcuityColours.Sunken)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    tr("L${category.lastLevel}", "S${category.lastLevel}"),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = AcuityColours.Accent,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(AcuityColours.Divider),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(accuracy.toFloat().coerceIn(0f, 1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (accuracy >= 0.6) AcuityColours.Correct else AcuityColours.Recording,
                        ),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(Words.percent(accuracy).text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(6.dp))
        Text(
            tr("${category.correct} right, ${category.wrong} wrong", "${category.correct} richtig, ${category.wrong} falsch") +
                " \u00b7 " + tr("best level ${category.bestLevel}", "beste Stufe ${category.bestLevel}") +
                " \u00b7 " + tr("${category.meanResponseTimeMs / 1000} s per answer", "${category.meanResponseTimeMs / 1000} s pro Antwort"),
            fontSize = 11.sp,
            color = AcuityColours.Dim,
        )

        if (category.levels.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(tr("Hit rate on every level", "Trefferquote auf jeder Stufe"), fontSize = 11.sp, color = AcuityColours.Muted)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                for (level in category.levels.sortedBy { it.level }) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("L${level.level}", "S${level.level}"), fontSize = 10.sp, color = AcuityColours.Dim)
                        Text(Words.percent(level.accuracy).text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
