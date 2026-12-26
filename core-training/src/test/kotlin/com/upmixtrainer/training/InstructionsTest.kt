package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.random.Random

/** Every exercise says what to do, in words of its own. */
class InstructionsTest {

    @Test
    fun `every exercise has its own instruction`() {
        val texts = CategoryRegistry.availableExercises.map { exercise ->
            Instructions.of(exercise, question(exercise, exercise.levels.first())).also {
                assertNotEquals(exercise.id, Instructions.GENERIC, it)
            }
        }
        assertEquals("two exercises share a text", texts.size, texts.toSet().size)
    }

    @Test
    fun `a two-interval question is told apart from one about settings`() {
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels.filter { exercise.taskTypeFor(it) == TaskType.DISCRIMINATE }) {
                assertEquals(exercise.id, Instructions.TWO_INTERVALS, Instructions.of(exercise, question(exercise, level)))
            }
        }
    }

    private fun question(exercise: Exercise, level: LevelDefinition) =
        exercise.nextQuestion(0, level, exercise.taskTypeFor(level), compensateLevel = false, Random(1))
}
