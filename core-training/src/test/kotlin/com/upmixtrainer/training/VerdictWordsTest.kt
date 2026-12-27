package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the listener is told about a wrong answer, for every wrong answer there is. */
class VerdictWordsTest {

    private fun phrase(exercise: Exercise, question: Question, chosen: AnswerOption) = AnswerResult(
        answered = AnsweredQuestion(question, question.options.indexOf(chosen), 1_000, 0.0),
        levelChange = null,
        errorInUnit = exercise.error(chosen.value, question.correctOption.value),
        errorUnit = exercise.errorUnit,
    ).distancePhrase.en

    @Test
    fun `a distance is only named where the answers have one`() {
        val seen = mutableMapOf<String, String>()
        for (exercise in CategoryRegistry.availableExercises) for (level in exercise.levels) repeat(8) { seed ->
            val question = exercise.nextQuestion(0, level, exercise.taskTypeFor(level), true, kotlin.random.Random(seed))
            if (question.isMatch) return@repeat
            for (chosen in question.options - question.correctOption) {
                val phrase = phrase(exercise, question, chosen)
                val where = "${exercise.id}: ${question.correctOption.label.en}, not ${chosen.label.en}$phrase"
                assertTrue(where, phrase.isEmpty() || phrase.matches(Regex(", out by [1-9]?\\d(\\.[1-9])? (octaves?|dB)")))
                val sides = listOf(chosen, question.correctOption).map { it.value > 0 }.distinct().size
                if (sides == 2 || chosen.label.en.none(Char::isDigit)) assertEquals(where, "", phrase)
                if (phrase.isNotEmpty()) seen[exercise.id] = where
            }
        }
        // Frequencies and levels do have one.
        assertTrue("$seen", seen.keys.containsAll(listOf("cat01-lowpass", "cat02-highpass", "cat03-band-id", "attr-hum", "live-room-modes")))
    }

    @Test
    fun `the name of a level counts the answers it gives`() {
        var counted = 0
        for (exercise in CategoryRegistry.availableExercises) for (level in exercise.levels) {
            val count = Regex("^(\\d+) (amounts|cutoffs)").find(level.name.en)?.groupValues?.get(1)?.toInt() ?: continue
            counted++
            val answers = exercise.nextQuestion(0, level, exercise.taskTypeFor(level), true, kotlin.random.Random(1)).options
            assertEquals("${exercise.id} level ${level.level}: \"${level.name}\"", answers.size, count)
        }
        assertTrue("only $counted", counted > 20)
    }

    @Test
    fun `no label is an empty word`() {
        for (exercise in CategoryRegistry.availableExercises) {
            for (label in listOf(exercise.referenceLabel, exercise.processedLabel)) {
                assertTrue("${exercise.id}: the button for \"$label\"", label.en.length > 1 && label.de.length > 1)
            }
        }
    }
}
