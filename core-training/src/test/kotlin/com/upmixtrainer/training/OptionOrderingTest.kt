package com.upmixtrainer.training

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.dsp.linearToDecibels
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * The number a listener picks must move in the same direction as the thing it
 * describes.
 *
 * "-6 dB wet" being more reverberant than "-18 dB wet" is the kind of inversion
 * that makes an otherwise correct exercise feel broken, so the ordering is
 * pinned by a test rather than left to whoever edits the ladder next.
 */
class OptionOrderingTest {

    private val sampleRate = REFERENCE_SAMPLE_RATE
    private val frames = 16_384

    /** How much the effect changes the signal, in dB relative to programme. */
    private fun changeAmountDb(exercise: Exercise, value: Double, level: LevelDefinition): Double {
        val reference = PinkNoise.stereoBuffer(frames, leftSeed = 21, rightSeed = 22)
        Loudness.normaliseInPlace(reference)
        val processed = reference.copyOf()

        val effect = exercise.createEffect(value, level, compensateLevel = false)
        effect.prepare(sampleRate)
        effect.process(processed, frames)

        var sum = 0.0
        for (i in reference.indices) {
            val d = (processed[i] - reference[i]).toDouble()
            sum += d * d
        }
        return linearToDecibels(sqrt(sum / reference.size)) - Loudness.rmsDbfs(reference, frames)
    }

    private fun assertOrdering(exercise: Exercise, ascendingMeansMore: Boolean) {
        for (level in exercise.levels) {
            val sorted = level.optionValues.sorted()
            val amounts = sorted.map { changeAmountDb(exercise, it, level) }

            for (i in 1 until sorted.size) {
                val larger = amounts[i] > amounts[i - 1]
                val expected = if (ascendingMeansMore) larger else !larger
                assertTrue(
                    "${exercise.id} level ${level.level}: " +
                        "${exercise.formatValue(sorted[i - 1])} changes the signal by " +
                        "${"%.1f".format(amounts[i - 1])} dB and " +
                        "${exercise.formatValue(sorted[i])} by ${"%.1f".format(amounts[i])} dB, " +
                        "which reads backwards to the listener",
                    expected,
                )
            }
        }
    }

    @Test
    fun `a larger reverb percentage is more reverberant`() {
        assertOrdering(ReverberantExercise(), ascendingMeansMore = true)
    }

    @Test
    fun `a larger colouration figure is more coloured`() {
        assertOrdering(ColouredExercise(), ascendingMeansMore = true)
    }

    @Test
    fun `a larger dB-below figure is quieter noise`() {
        // "42 dB below" must be cleaner than "24 dB below".
        assertOrdering(NoisyExercise(), ascendingMeansMore = false)
    }

    @Test
    fun `a larger dB-below figure is quieter hum`() {
        assertOrdering(HumExercise(), ascendingMeansMore = false)
    }

    @Test
    fun `no attribute option is shown with a confusing minus sign`() {
        // Negative values invite the reader to invert them mentally, which is
        // exactly the confusion this change removed.
        val attributes = listOf(
            ReverberantExercise(),
            ColouredExercise(),
            NoisyExercise(),
            HumExercise(),
        )
        for (exercise in attributes) {
            for (level in exercise.levels) {
                for (value in level.optionValues) {
                    val label = exercise.formatValue(value)
                    assertTrue(
                        "${exercise.id} shows \"$label\" to the listener",
                        listOf(label.en, label.de).none { MINUS.containsMatchIn(it) },
                    )
                }
            }
        }
        assertTrue(listOf("-3 dB", "\u2212 3 dB").all { MINUS.containsMatchIn(it) })
    }

    private companion object {
        /** Before a figure. The hyphens of "3-dB-Spitzen" are none. */
        val MINUS = Regex("[-\u2212]\\s*\\d")
    }
}
