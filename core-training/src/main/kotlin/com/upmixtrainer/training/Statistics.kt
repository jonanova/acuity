package com.upmixtrainer.training

import com.upmixtrainer.language.Words
import kotlinx.serialization.Serializable

/** Accuracy at one rung of a category's ladder. */
@Serializable
data class LevelStatistics(
    val level: Int,
    val questions: Int = 0,
    val correct: Int = 0,
) {
    val wrong: Int get() = questions - correct
    val accuracy: Double get() = if (questions == 0) 0.0 else correct.toDouble() / questions

    fun record(correct: Boolean) = copy(
        questions = questions + 1,
        correct = this.correct + if (correct) 1 else 0,
    )
}

/**
 * The answers in the saved statistics are texts, and stay English whatever the
 * app speaks: files written before it knew other languages have to add up with
 * new ones. This finds what to show for them.
 */
object SavedLabels {

    fun of(categoryId: String, saved: String): Words {
        val exercise = CategoryRegistry.entries.firstOrNull { it.id == categoryId }?.exercise
        val labels = exercise?.levels.orEmpty().flatMap { it.optionValues }.map { exercise!!.formatValue(it) }
        (labels + FIRST + SECOND).firstOrNull { it.en == saved }?.let { return it }

        // An amount no level asks about any more, or where a control was set:
        // written like one of the others, only with other numbers.
        val alike = labels.firstOrNull { withoutNumbers(it.en) == withoutNumbers(saved) } ?: return Words.figure(saved)
        val numbers = NUMBER.findAll(Words.figure(saved).de).map { it.value }.iterator()
        return Words(saved, NUMBER.replace(alike.de) { if (numbers.hasNext()) numbers.next() else it.value })
    }

    private val NUMBER = Regex("\\d+([.,]\\d+)?")

    private fun withoutNumbers(label: String) = NUMBER.replace(label, "#")
}

/** One chosen-versus-correct pair and how often it happened, with the English names of the answers; see [SavedLabels]. */
@Serializable
data class ConfusionEntry(
    val correctLabel: String,
    val chosenLabel: String,
    val count: Int,
) {
    val isCorrect: Boolean get() = correctLabel == chosenLabel
}

/**
 * Lifetime totals for one training category.
 *
 * Kept as a plain immutable value so it can be persisted, diffed and tested
 * without any storage or UI dependency.
 */
@Serializable
data class CategoryStatistics(
    val categoryId: String,
    val sessions: Int = 0,
    val questions: Int = 0,
    val correct: Int = 0,
    val totalResponseTimeMs: Long = 0,
    val bestLevel: Int = 1,
    val lastLevel: Int = 1,
    val levels: List<LevelStatistics> = emptyList(),
    /** Trials answered in practice; counted as effort, never as accuracy. */
    val practiceQuestions: Int = 0,
    val confusions: List<ConfusionEntry> = emptyList(),
    val lastPlayedEpochMs: Long = 0,
) {
    val wrong: Int get() = questions - correct
    val accuracy: Double get() = if (questions == 0) 0.0 else correct.toDouble() / questions
    val meanResponseTimeMs: Long get() = if (questions == 0) 0 else totalResponseTimeMs / questions

    /** The mistakes the listener actually makes, worst first. */
    fun topConfusions(limit: Int = 10): List<ConfusionEntry> =
        confusions.filter { !it.isCorrect }.sortedByDescending { it.count }.take(limit)

    /** Folds a finished session into these totals. */
    fun plus(summary: SessionSummary, nowEpochMs: Long = System.currentTimeMillis()): CategoryStatistics {
        val levelMap = levels.associateBy { it.level }.toMutableMap()
        val confusionMap = confusions
            .associateBy { it.correctLabel to it.chosenLabel }
            .mapValues { it.value.count }
            .toMutableMap()

        for (answer in summary.answers) {
            val level = answer.question.level
            levelMap[level] = (levelMap[level] ?: LevelStatistics(level)).record(answer.isCorrect)

            val key = answer.question.correctOption.label.en to answer.chosenOption.label.en
            confusionMap[key] = (confusionMap[key] ?: 0) + 1
        }

        return copy(
            sessions = sessions + 1,
            questions = questions + summary.questionCount,
            correct = correct + summary.correctCount,
            totalResponseTimeMs = totalResponseTimeMs + summary.answers.sumOf { it.responseTimeMs },
            bestLevel = maxOf(bestLevel, summary.highestLevel),
            lastLevel = summary.endLevel,
            levels = levelMap.values.sortedBy { it.level },
            confusions = confusionMap.map { (pair, count) ->
                ConfusionEntry(pair.first, pair.second, count)
            },
            lastPlayedEpochMs = nowEpochMs,
        )
    }
}

/**
 * Lifetime training history across every category.
 *
 * Immutable: recording a session returns a new instance, which makes "save
 * after every change" trivial to get right and impossible to half-apply.
 */
@Serializable
data class TrainingStatistics(
    val categories: List<CategoryStatistics> = emptyList(),
) {
    val totalSessions: Int get() = categories.sumOf { it.sessions }
    val totalQuestions: Int get() = categories.sumOf { it.questions }
    val totalCorrect: Int get() = categories.sumOf { it.correct }
    val totalWrong: Int get() = totalQuestions - totalCorrect
    val overallAccuracy: Double
        get() = if (totalQuestions == 0) 0.0 else totalCorrect.toDouble() / totalQuestions

    fun forCategory(categoryId: String): CategoryStatistics? =
        categories.firstOrNull { it.categoryId == categoryId }

    /** Level to resume a category at, so progress carries across restarts. */
    fun resumeLevel(categoryId: String): Int = forCategory(categoryId)?.lastLevel ?: 1

    fun record(
        summary: SessionSummary,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TrainingStatistics {
        if (summary.answers.isEmpty()) return this

        // Practice and explore runs are deliberately excluded from lifetime
        // accuracy. Their trial count is still kept, so effort stays visible
        // without distorting the measure of ability.
        if (!summary.mode.isRecorded) {
            val existing = forCategory(summary.exerciseId) ?: CategoryStatistics(summary.exerciseId)
            val updated = existing.copy(
                practiceQuestions = existing.practiceQuestions + summary.questionCount,
                lastPlayedEpochMs = nowEpochMs,
            )
            return copy(
                categories = categories.filterNot { it.categoryId == summary.exerciseId } + updated,
            )
        }

        val existing = forCategory(summary.exerciseId) ?: CategoryStatistics(summary.exerciseId)
        val updated = existing.plus(summary, nowEpochMs)
        return copy(
            categories = categories.filterNot { it.categoryId == summary.exerciseId } + updated,
        )
    }

    /**
     * Records every category touched by a mixed session.
     *
     * Each category is folded into its own totals, so interleaved training
     * still produces per-category history rather than one undifferentiated
     * score.
     */
    fun recordAll(
        summaries: List<SessionSummary>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TrainingStatistics =
        summaries.fold(this) { statistics, summary -> statistics.record(summary, nowEpochMs) }

    /**
     * Stores the level a category is currently at, without waiting for the
     * session to end.
     *
     * Difficulty is the part of the history a listener actually feels, and a
     * session abandoned by closing the window would otherwise throw away every
     * promotion earned in it. Accuracy totals are deliberately left alone:
     * those are only meaningful per completed session.
     */
    fun recordLevel(
        categoryId: String,
        level: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TrainingStatistics {
        val existing = forCategory(categoryId) ?: CategoryStatistics(categoryId)
        val updated = existing.copy(
            lastLevel = level,
            bestLevel = maxOf(existing.bestLevel, level),
            lastPlayedEpochMs = nowEpochMs,
        )
        return copy(categories = categories.filterNot { it.categoryId == categoryId } + updated)
    }

    fun clearCategory(categoryId: String): TrainingStatistics =
        copy(categories = categories.filterNot { it.categoryId == categoryId })

    fun clearAll(): TrainingStatistics = TrainingStatistics()
}

