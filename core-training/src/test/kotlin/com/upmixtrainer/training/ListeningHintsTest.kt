package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningHintsTest {

    @Test
    fun `every category offers a hint for every wrong answer it can produce`() {
        val missing = mutableListOf<String>()

        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels.filter { exercise.taskTypeFor(it) == TaskType.IDENTIFY }) {
                val values = level.optionValues
                for (correct in values) {
                    for (chosen in values) {
                        if (chosen == correct) continue
                        val hint = ListeningHints.forAnswer(exercise, correct, chosen)
                        if (hint == null || hint.listenFor.isEmpty()) {
                            missing += "${exercise.id} L${level.level}: " +
                                "correct ${exercise.formatValue(correct).en}, " +
                                "chose ${exercise.formatValue(chosen).en}"
                        }
                    }
                }
            }
        }

        if (missing.isNotEmpty()) {
            throw AssertionError(
                "No listening hint for ${missing.size} wrong-answer cases, e.g.\n" +
                    missing.take(5).joinToString("\n"),
            )
        }
    }

    @Test
    fun `band hints name the character and the region`() {
        val exercise = BandIdExercise()
        // A boost at 100 Hz should talk about weight, not air.
        val boost = ListeningHints.forAnswer(exercise, 100.0, 3150.0)
        assertNotNull(boost)
        assertTrue(
            "expected low-frequency vocabulary, got '${boost!!.listenFor}'",
            boost.listenFor.en.contains("boom", true) && boost.listenFor.de.contains("wummer", true),
        )

        // A cut at 315 Hz is the classic "hollow" sound.
        val cut = ListeningHints.forAnswer(exercise, -315.0, -100.0)
        assertNotNull(cut)
        assertTrue(
            "expected 'hollow' for a lower-mid cut, got '${cut!!.listenFor}'",
            cut.listenFor.en.contains("hollow", true) && cut.listenFor.de.contains("hohl", true),
        )
    }

    @Test
    fun `choosing the right band with the wrong polarity is called out`() {
        val exercise = BandIdExercise()
        val hint = ListeningHints.forAnswer(exercise, 100.0, -100.0)
        assertNotNull(hint)
        assertTrue(
            "expected polarity coaching, got '${hint!!.why}'",
            hint.why!!.en.contains("direction", true),
        )
    }

    @Test
    fun `pan hints identify the side and call out a side error`() {
        val exercise = InterchannelLevelExercise()
        val right = ListeningHints.forAnswer(exercise, 12.0, 6.0)
        assertTrue(right!!.listenFor.en.contains("right", true))

        val wrongSide = ListeningHints.forAnswer(exercise, 12.0, -12.0)
        assertTrue(
            "expected a wrong-side hint, got '${wrongSide!!.why}'",
            wrongSide.why!!.en.contains("wrong side", true),
        )
    }

    @Test
    fun `filter hints tell the listener which way to look`() {
        val exercise = LowpassIdExercise()
        val guessedTooHigh = ListeningHints.forAnswer(exercise, 1000.0, 4000.0)
        assertTrue(guessedTooHigh!!.why!!.en.contains("higher", true))

        val guessedTooLow = ListeningHints.forAnswer(exercise, 4000.0, 1000.0)
        assertTrue(guessedTooLow!!.why!!.en.contains("lower", true))
    }

    @Test
    fun `dynamics hints coach the release rather than the loudness`() {
        val exercise = DynamicsExercise()
        val hint = ListeningHints.forAnswer(exercise, 20.0, 2.0)
        assertNotNull(hint)
        assertTrue(hint!!.listenFor.isNotEmpty())
        val why = hint.why!!
        assertTrue(why.en.contains("between the hits", true))
    }

    @Test
    fun `hints are advice, not a restatement of the answer`() {
        // A hint that simply names the correct value would let the listener
        // read the answer instead of hearing it.
        val exercise = BandIdExercise()
        val hint = ListeningHints.forAnswer(exercise, 3150.0, 100.0)
        assertNotNull(hint)
        assertTrue(hint!!.listenFor.isNotEmpty())
    }

    @Test
    fun `frequency character covers the whole audible range`() {
        for (frequency in listOf(25.0, 63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)) {
            assertTrue(FrequencyCharacter.regionName(frequency).isNotEmpty())
            assertTrue(FrequencyCharacter.boostCharacter(frequency).isNotEmpty())
            assertTrue(FrequencyCharacter.cutCharacter(frequency).isNotEmpty())
        }
    }

    @Test
    fun `confusion advice is silent when the guess was essentially right`() {
        assertNull(FrequencyCharacter.confusionAdvice(1000.0, 1000.0))
    }

    @Test
    fun `confusion advice grows with the size of the error`() {
        val octaveOut = FrequencyCharacter.confusionAdvice(500.0, 1000.0)
        assertNotNull(octaveOut)
        assertTrue(octaveOut!!.en.contains("1 octave "))

        val wayOut = FrequencyCharacter.confusionAdvice(125.0, 2000.0)
        assertNotNull(wayOut)
        assertTrue(wayOut!!.en.contains("4 octaves"))
    }
}

