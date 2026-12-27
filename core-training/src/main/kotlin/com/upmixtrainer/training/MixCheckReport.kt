package com.upmixtrainer.training

import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.language.Words

/** How one part of the mix fared: [asked] questions were about it, [correct] were fully right. */
data class PartScore(val part: MixPart, val asked: Int, val correct: Int) {
    val text: Words
        get() = part.label + if (asked == 0) Words(": not asked", ": nicht gefragt") else Words(": $correct of $asked", ": $correct von $asked")
}

object MixCheckReport {
    /**
     * Always four scores, in [MixPart] order. A question counts for the part its
     * correct answer is about, whatever the listener chose; it is correct only
     * when both part and direction were right. A summary of another category
     * has no parts, so every part reads "not asked".
     */
    fun of(summary: SessionSummary): List<PartScore> {
        val answers = if (summary.exerciseId == MixCheckExercise.ID) summary.answers else emptyList()
        val byPart = answers.groupBy { MixFault.of(it.question.correctOption.value).part }
        return MixPart.values().map { part ->
            val about = byPart[part].orEmpty()
            PartScore(part, about.size, about.count { it.isCorrect })
        }
    }
}
