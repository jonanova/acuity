package com.upmixtrainer.training

import com.upmixtrainer.language.Words

/** A category worth working on, and why. */
data class WeakSpot(
    val categoryId: String,
    val accuracy: Double,
    val assessedQuestions: Int,
    /** The mistake made most often, if there is a clear one. */
    val worstConfusion: ConfusionEntry?,
) {
    /** One line explaining why this was picked, for the UI. */
    fun describe(): Words {
        val title = CategoryRegistry.entry(categoryId).workingTitle
        val percent = (accuracy * 100).toInt()
        val confusion = worstConfusion
            ?: return Words(
                "${title.en}: $percent % correct in $assessedQuestions questions",
                "${title.de}: $percent % richtig bei $assessedQuestions Fragen",
            )
        val correct = SavedLabels.of(categoryId, confusion.correctLabel)
        val chosen = SavedLabels.of(categoryId, confusion.chosenLabel)
        return Words(
            "${title.en}: $percent % correct. Most common mistake: ${chosen.en} instead of ${correct.en}",
            "${title.de}: $percent % richtig. Häufigster Fehler: ${chosen.de} statt ${correct.de}",
        )
    }
}

/**
 * Picks what the listener should work on next.
 *
 * Training time is better spent where accuracy is worst than spread evenly, but
 * only once there is enough evidence to trust the number. A category answered
 * four times is not a weakness, it is noise, so anything below
 * [MINIMUM_SAMPLE] is ignored rather than ranked.
 */
object WeakSpotAnalysis {

    /** Trials needed before a category's accuracy is taken seriously. */
    const val MINIMUM_SAMPLE = 15

    /** Above this, a category is not considered a weakness. */
    const val COMPETENT_ACCURACY = 0.85

    /**
     * Categories worth drilling, worst first.
     *
     * Categories never assessed are deliberately excluded: they are unknown
     * rather than weak, and mixing the two would send the listener to whatever
     * they happened not to have tried yet.
     */
    fun weakSpots(
        statistics: TrainingStatistics,
        limit: Int = 4,
    ): List<WeakSpot> = statistics.categories
        .filter { it.questions >= MINIMUM_SAMPLE && it.accuracy < COMPETENT_ACCURACY }
        .filter { runCatching { CategoryRegistry.exercise(it.categoryId) }.isSuccess }
        .sortedBy { it.accuracy }
        .take(limit)
        .map { category ->
            WeakSpot(
                categoryId = category.categoryId,
                accuracy = category.accuracy,
                assessedQuestions = category.questions,
                worstConfusion = category.topConfusions(1).firstOrNull(),
            )
        }

    /** Whether there is enough history to drill anything. */
    fun hasWeakSpots(statistics: TrainingStatistics): Boolean =
        weakSpots(statistics).isNotEmpty()

    /**
     * Categories that have never been assessed, so the listener can be pointed
     * at them separately rather than having them treated as weaknesses.
     */
    fun untried(statistics: TrainingStatistics): List<String> =
        CategoryRegistry.availableExercises
            .map { it.id }
            .filter { id -> (statistics.forCategory(id)?.questions ?: 0) < MINIMUM_SAMPLE }
}
