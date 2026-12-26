package com.upmixtrainer.training

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Three questions in a row with the same answer feel broken, and the third is no question any more. */
class RepeatedAnswerTest {

    @Test
    fun `no answer is right three times in a row when there are four or more`() {
        val repeated = mutableListOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels) for (seed in 0 until 5) {
                // Set with a control instead of picked from a list.
                if (exercise.taskTypeFor(level) == TaskType.MATCH) continue
                // Practice at a fixed level, so the answers stay the same.
                val engine = SessionEngine(exercise, SessionConfig(mode = TrainingMode.EXPLORE, startLevel = level.level), Random(seed))
                val asked = List(60) { engine.nextQuestion()!!.also { engine.answer(it.correctIndex, 1000) } }
                asked.windowed(3).firstOrNull { three ->
                    three.all { it.options.size >= 4 && it.correctValue != null } &&
                        three.map { subject(exercise, it.correctValue!!) }.distinct().size == 1
                }?.let { repeated += "${exercise.id}, level ${level.level}: ${it.first().correctOption.label}" }
            }
        }
        assertTrue(repeated.distinct().joinToString("\n"), repeated.isEmpty())
    }

    /** In Mix check a part that is too loud and then too quiet is still the same part. */
    private fun subject(exercise: Exercise, value: Double) = if (exercise is MixCheckExercise) abs(value) else value
}
