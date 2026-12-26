package com.upmixtrainer.desktop

import androidx.compose.ui.input.key.Key
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.log10

/** Two-interval questions, "which of the two is changed", after the answer. */
class TwoIntervalReplayTest : ScreenTest() {

    @Test
    fun `Space switches between the same two versions after the answer`() {
        val tone = writeSteadyTone(File(folder.root, "tone.wav"))
        val checked = mutableSetOf<String>()
        // Those whose two versions this test can tell apart at all.
        val told = mutableSetOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            val level = exercise.levels.last()
            if (exercise.taskTypeFor(level) != TaskType.DISCRIMINATE) continue
            checked += exercise.id
            // "First" and "Second" are each the right answer at least once.
            val rightAnswers = mutableSetOf<Int>()
            repeat(30) {
                if (rightAnswers.size == 2) return@repeat
                // Two wrong answers can lower the level, and the next one down may ask otherwise.
                if (it == 0 || !state.isDiscrimination) start(exercise.id, level.level, tracks = listOf(tone), compensateLevel = false)
                val where = "${exercise.id} trial ${state.trial}"
                val before = sounds(where)
                val (one, other) = before.values.toList()
                if (one.indices.any { abs(one[it] - other[it]) > SPREAD_DB[it] }) told += exercise.id

                screen.press(Key.One)
                screen.press(Key.Enter)
                rightAnswers += checkNotNull(state.correctIndex)
                val slot = screen.model.activeSlot()
                val after = sounds("$where, after the answer")
                for ((path, sound) in before) sound.zip(after.getValue(path)).forEachIndexed { part, (was, now) ->
                    assertEquals("$where, $path, ${PARTS[part]}", was, now, SPREAD_DB[part])
                }
                assertEquals("$where: Space twice", slot, screen.model.activeSlot())

                screen.press(Key.Enter)
            }
            assertEquals(exercise.id, 2, rightAnswers.size)
        }
        assertTrue("$checked", checked.size >= 9)
        // A comb filter only turns a single tone up or down by a hundredth of a decibel.
        assertEquals("two versions this test cannot tell apart", setOf("attr-coloured"), checked - told)
    }

    /** What each side sounds like, in decibels, heard by pressing Space twice. */
    private fun sounds(where: String): Map<ComparisonPath, List<Double>> = buildMap {
        repeat(2) {
            screen.press(Key.Spacebar)
            assertEquals(where, state.activePath, screen.audiblePath)
            put(state.activePath, SilentDevice.sound(SETTLING_BLOCKS, LOOP_BLOCKS).map { 20 * log10(it.coerceAtLeast(1e-3)) })
        }
        assertEquals(where, 2, size)
    }

    private companion object {
        /**
         * How much the same version varies: hum and noise move the peak by up to
         * 0.04 dB. The finest question, on the position, moves each side by
         * 0.05 dB, and that must not go unnoticed.
         */
        val SPREAD_DB = listOf(0.035, 0.035, 0.035, 0.07)

        /** Two seconds of sound. The distortion matches its own level and needs half a second for it. */
        const val SETTLING_BLOCKS = 200

        /** Once round the tone, so that it does not matter where in it the listening starts. */
        const val LOOP_BLOCKS = 188
        val PARTS = listOf("left", "right", "difference", "peak")
    }
}
