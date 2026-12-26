package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * "Which of the two is changed?" can only be answered if the number under the
 * finger and the version in the ear belong together, and if the screen does not
 * tell which one it is.
 */
class TwoIntervalQuestionTest {

    @Test
    fun `the changed version plays under the number that is the right answer`() {
        val answers = mutableSetOf<Int>()
        repeat(SESSIONS) {
            TestSession.use {
                start(LEVEL_MATCH, TOP_LEVEL)
                val changed = (0..1).filter { slot ->
                    model.selectPresentation(slot)
                    assertEquals(slot, state.activeSlot)
                    abs(heardDb()) > 0.1
                }

                answer(0)
                assertEquals(listOf(state.correctIndex), changed)
                answers += changed
            }
        }
        assertEquals("both numbers get their turn", setOf(0, 1), answers)
    }

    @Test
    fun `a question begins the same way whichever version is changed`() {
        val beginnings = mutableSetOf<TrainingUiState>()
        val answers = mutableSetOf<Int>()
        repeat(SESSIONS) {
            TestSession.use {
                start(LEVEL_MATCH, TOP_LEVEL)
                beginnings += state
                answer(0)
                answers += state.correctIndex!!
            }
        }
        assertEquals(setOf(0, 1), answers)
        assertEquals("$beginnings", 1, beginnings.size)
        assertEquals(0, beginnings.single().activeSlot)
    }

    @Test
    fun `the plot of settings is not offered for picking a number`() {
        for (exercise in CategoryRegistry.availableExercises) {
            val level = exercise.levels.lastOrNull { exercise.taskTypeFor(it) == TaskType.DISCRIMINATE }
                ?: continue
            TestSession.use {
                start(exercise.id, level.level)
                assertTrue(exercise.id, state.curves.isEmpty())
                assertEquals(exercise.id, 2, state.optionLabels.size)
            }
        }
    }

    @Test
    fun `other questions have no numbered versions`() = TestSession.use {
        start(LEVEL_MATCH)
        assertNull(state.activeSlot)
    }

    private companion object {
        const val LEVEL_MATCH = "dyn-level-match"
        const val TOP_LEVEL = 8

        /** Enough that both answers come up in all but one run in a billion. */
        const val SESSIONS = 30
    }
}
