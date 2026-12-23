package com.upmixtrainer.desktop

import androidx.compose.ui.input.key.Key
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.log10

/** Two-interval questions, "which of the two is changed", after the answer. */
class TwoIntervalReplayTest : ScreenTest() {

    @Test
    fun `Space switches between the same two versions after the answer`() {
        val tone = writeSteadyTone(File(folder.root, "tone.wav"))
        val checked = mutableSetOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            val level = exercise.levels.last()
            if (exercise.taskTypeFor(level) != TaskType.DISCRIMINATE) continue
            checked += exercise.id
            // "First" and "Second" are each the right answer at least once.
            val rightAnswers = mutableSetOf<Int>()
            repeat(30) {
                if (rightAnswers.size == 2) return@repeat
                // Two wrong answers can lower the level, and the next one down may ask otherwise.
                if (it == 0 || !state.isDiscrimination) start(exercise.id, level.level, tracks = listOf(tone))
                val where = "${exercise.id} trial ${state.trial}"
                val before = levels(where)

                screen.press(Key.One)
                screen.press(Key.Enter)
                rightAnswers += checkNotNull(state.correctIndex)
                val slot = screen.model.activeSlot()
                val after = levels("$where, after the answer")
                for ((path, level) in before) assertEquals("$where, $path", level, after.getValue(path), SPREAD_DB)
                assertEquals("$where: Space twice", slot, screen.model.activeSlot())

                screen.press(Key.Enter)
            }
            assertEquals(exercise.id, 2, rightAnswers.size)
        }
        assertTrue("$checked", checked.size >= 9)
    }

    /** The level on each side in decibels, heard by pressing Space twice. */
    private fun levels(where: String): Map<ComparisonPath, Double> = buildMap {
        repeat(2) {
            screen.press(Key.Spacebar)
            assertEquals(where, state.activePath, screen.audiblePath)
            put(state.activePath, 20 * log10(SilentDevice.level()))
        }
        assertEquals(where, 2, size)
    }

    private companion object {
        /**
         * Distortion and reverberation vary by up to 0.16 dB on their own. The
         * level match differs by 0.3 dB, and that must not go unnoticed.
         */
        const val SPREAD_DB = 0.25
    }
}
