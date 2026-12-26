package com.upmixtrainer.app.media

import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.ConfusionEntry
import com.upmixtrainer.training.LevelStatistics
import com.upmixtrainer.training.TrainingStatistics
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExporterTest {

    private val statistics = TrainingStatistics(
        listOf(
            CategoryStatistics(
                categoryId = "cat01-lowpass",
                sessions = 3,
                questions = 40,
                correct = 30,
                totalResponseTimeMs = 40 * 2500L,
                bestLevel = 5,
                lastLevel = 4,
                levels = listOf(LevelStatistics(3, 25, 20), LevelStatistics(4, 15, 10)),
                practiceQuestions = 12,
                confusions = listOf(
                    ConfusionEntry("1 kHz", "2 kHz", 4),
                    ConfusionEntry("Dry", "Wet, \"large\" hall", 6),
                ),
                lastPlayedEpochMs = 1_700_000_000_000,
            ),
            CategoryStatistics("dyn-level-match", practiceQuestions = 5, lastPlayedEpochMs = 1_600_000_000_000),
        ),
    )

    @Test
    fun `what is exported can be imported again`() {
        assertEquals(statistics, CsvExporter.importStatistics(CsvExporter.export(statistics)))
        assertEquals(TrainingStatistics(), CsvExporter.importStatistics(CsvExporter.export(TrainingStatistics())))
    }

    @Test
    fun `every row has the columns its header names`() {
        // Without quoted commas a plain split tells the columns.
        val plain = TrainingStatistics(statistics.categories.map { it.copy(confusions = it.confusions.take(1)) })
        val sections = CsvExporter.export(plain).trim().split("\n\n").map { it.lines() }

        assertEquals(4, sections.size)
        for ((name, header, rows) in sections.map { Triple(it[0], it[1], it.drop(2)) }) {
            for (row in rows) {
                assertEquals("$name: $row", header.split(',').size, row.split(',').size)
            }
        }
    }
}
