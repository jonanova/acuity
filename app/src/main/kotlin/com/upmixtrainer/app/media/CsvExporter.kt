package com.upmixtrainer.app.media

import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.ConfusionEntry
import com.upmixtrainer.training.LevelStatistics
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TrainingStatistics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * RFC 4180 compliant CSV export/import for training data.
 *
 * Produces three CSV sections:
 * 1. Session summaries (one row per session)
 * 2. Category statistics (one row per category)
 * 3. Confusion matrix (one row per confusion entry)
 * 4. Level statistics (one row per level per category)
 */
object CsvExporter {

    private const val SESSION_SUMMARY_HEADER = "session_summary"
    private const val CATEGORY_STATS_HEADER = "category_statistics"
    private const val CONFUSION_HEADER = "confusion_matrix"
    private const val LEVEL_STATS_HEADER = "level_statistics"

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    /**
     * Exports all training data to RFC 4180 CSV format.
     */
    fun export(statistics: TrainingStatistics): String {
        val sb = StringBuilder()

        // Section 1: Session Summaries
        sb.append(SESSION_SUMMARY_HEADER).append('\n')
        sb.append("exercise_id,mode,start_level,end_level,highest_level,question_count,correct_count,accuracy,total_score,median_response_time_ms,date\n")
        for (category in statistics.categories) {
            // We don't have individual session records in the aggregated statistics,
            // so we export a summary row per category
            val date = dateFormat.format(Date(category.lastPlayedEpochMs))
            sb.append(escapeCsv(category.categoryId)).append(',')
            sb.append("AGGREGATED").append(',')
            sb.append(category.lastLevel).append(',')
            sb.append(category.lastLevel).append(',')
            sb.append(category.bestLevel).append(',')
            sb.append(category.questions).append(',')
            sb.append(category.correct).append(',')
            sb.append(String.format(Locale.ROOT, "%.4f", category.accuracy)).append(',')
            sb.append(String.format(Locale.ROOT, "%.2f", category.questions.toDouble() * category.accuracy)).append(',')
            sb.append(category.medianResponseTimeMs).append(',')
            sb.append(date).append('\n')
        }

        // Section 2: Category Statistics
        sb.append('\n').append(CATEGORY_STATS_HEADER).append('\n')
        sb.append("category_id,sessions,questions,correct,wrong,accuracy,mean_response_time_ms,best_level,last_level,practice_questions,last_played\n")
        for (category in statistics.categories) {
            val date = dateFormat.format(Date(category.lastPlayedEpochMs))
            sb.append(escapeCsv(category.categoryId)).append(',')
            sb.append(category.sessions).append(',')
            sb.append(category.questions).append(',')
            sb.append(category.correct).append(',')
            sb.append(category.wrong).append(',')
            sb.append(String.format(Locale.ROOT, "%.4f", category.accuracy)).append(',')
            sb.append(category.meanResponseTimeMs).append(',')
            sb.append(category.bestLevel).append(',')
            sb.append(category.lastLevel).append(',')
            sb.append(category.practiceQuestions).append(',')
            sb.append(date).append('\n')
        }

        // Section 3: Confusion Matrix
        sb.append('\n').append(CONFUSION_HEADER).append('\n')
        sb.append("category_id,correct_label,chosen_label,count\n")
        for (category in statistics.categories) {
            for (confusion in category.confusions) {
                if (!confusion.isCorrect) {
                    sb.append(escapeCsv(category.categoryId)).append(',')
                    sb.append(escapeCsv(confusion.correctLabel)).append(',')
                    sb.append(escapeCsv(confusion.chosenLabel)).append(',')
                    sb.append(confusion.count).append('\n')
                }
            }
        }

        // Section 4: Level Statistics
        sb.append('\n').append(LEVEL_STATS_HEADER).append('\n')
        sb.append("category_id,level,questions,correct,wrong,accuracy\n")
        for (category in statistics.categories) {
            for (levelStat in category.levels) {
                sb.append(escapeCsv(category.categoryId)).append(',')
                sb.append(levelStat.level).append(',')
                sb.append(levelStat.questions).append(',')
                sb.append(levelStat.correct).append(',')
                sb.append(levelStat.wrong).append(',')
                sb.append(String.format(Locale.ROOT, "%.4f", levelStat.accuracy)).append('\n')
            }
        }

        return sb.toString()
    }

    /**
     * Imports statistics from CSV format.
     * Only imports category statistics and level statistics (aggregated data).
     * Session summaries and confusion matrix are read but not fully reconstructed.
     */
    fun importStatistics(csv: String): TrainingStatistics {
        val lines = csv.lines().toList()
        val categoryStats = mutableMapOf<String, CategoryStatisticsBuilder>()

        var currentSection = ""
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            // Detect section headers
            when (trimmed) {
                SESSION_SUMMARY_HEADER -> currentSection = SESSION_SUMMARY_HEADER
                CATEGORY_STATS_HEADER -> currentSection = CATEGORY_STATS_HEADER
                CONFUSION_HEADER -> currentSection = CONFUSION_HEADER
                LEVEL_STATS_HEADER -> currentSection = LEVEL_STATS_HEADER
                else -> {
                    if (trimmed.startsWith("exercise_id") || trimmed.startsWith("category_id")) continue // Skip headers
                    parseCsvLine(trimmed, currentSection, categoryStats)
                }
            }
        }

        val categories = categoryStats.values.map { it.build() }.toList()
        return TrainingStatistics(categories)
    }

    private fun parseCsvLine(line: String, section: String, categoryStats: MutableMap<String, CategoryStatisticsBuilder>) {
        val fields = parseCsvFields(line)
        when (section) {
            CATEGORY_STATS_HEADER -> {
                if (fields.size >= 11) {
                    val categoryId = fields[0]
                    val builder = categoryStats.getOrPut(categoryId) { CategoryStatisticsBuilder(categoryId) }
                    builder.sessions = fields[1].toIntOrNull() ?: 0
                    builder.questions = fields[2].toIntOrNull() ?: 0
                    builder.correct = fields[3].toIntOrNull() ?: 0
                    // wrong = fields[4] - derived
                    // accuracy = fields[5] - derived
                    builder.meanResponseTimeMs = fields[6].toLongOrNull() ?: 0
                    builder.bestLevel = fields[7].toIntOrNull() ?: 1
                    builder.lastLevel = fields[8].toIntOrNull() ?: 1
                    builder.practiceQuestions = fields[9].toIntOrNull() ?: 0
                    builder.lastPlayedEpochMs = parseDate(fields[10]).time
                }
            }
            LEVEL_STATS_HEADER -> {
                if (fields.size >= 6) {
                    val categoryId = fields[0]
                    val builder = categoryStats.getOrPut(categoryId) { CategoryStatisticsBuilder(categoryId) }
                    val levelStat = LevelStatistics(
                        level = fields[1].toIntOrNull() ?: 1,
                        questions = fields[2].toIntOrNull() ?: 0,
                        correct = fields[3].toIntOrNull() ?: 0,
                    )
                    builder.levelStats[levelStat.level] = levelStat
                }
            }
            CONFUSION_HEADER -> {
                if (fields.size >= 4) {
                    val categoryId = fields[0]
                    val builder = categoryStats.getOrPut(categoryId) { CategoryStatisticsBuilder(categoryId) }
                    val entry = ConfusionEntry(
                        correctLabel = fields[1],
                        chosenLabel = fields[2],
                        count = fields[3].toIntOrNull() ?: 0,
                    )
                    builder.confusions.add(entry)
                }
            }
        }
    }

    private fun parseCsvFields(line: String): List<String> {
        val fields = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"')
                    i += 2
                }
                c == '"' -> {
                    inQuotes = !inQuotes
                    i++
                }
                c == ',' && !inQuotes -> {
                    fields.add(sb.toString())
                    sb.clear()
                    i++
                }
                else -> {
                    sb.append(c)
                    i++
                }
            }
        }
        fields.add(sb.toString())
        return fields
    }

    private fun escapeCsv(value: String): String {
        if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            return '"' + value.replace("\"", "\"\"") + '"'
        }
        return value
    }

    private fun parseDate(dateStr: String): Date {
        return try {
            dateFormat.parse(dateStr)
        } catch (e: Exception) {
            Date()
        }
    }

    private class CategoryStatisticsBuilder(val categoryId: String) {
        var sessions = 0
        var questions = 0
        var correct = 0
        var meanResponseTimeMs: Long = 0
        var bestLevel = 1
        var lastLevel = 1
        var practiceQuestions = 0
        var lastPlayedEpochMs: Long = System.currentTimeMillis()
        val levelStats = mutableMapOf<Int, LevelStatistics>()
        val confusions = mutableListOf<ConfusionEntry>()

        fun build(): CategoryStatistics {
            val levelList = levelStats.values.sortedBy { it.level }.toList()
            return CategoryStatistics(
                categoryId = categoryId,
                sessions = sessions,
                questions = questions,
                correct = correct,
                totalResponseTimeMs = meanResponseTimeMs * questions,
                bestLevel = bestLevel,
                lastLevel = lastLevel,
                levels = levelList,
                practiceQuestions = practiceQuestions,
                confusions = confusions,
                lastPlayedEpochMs = lastPlayedEpochMs,
            )
        }
    }
}