package com.upmixtrainer.training

import com.upmixtrainer.dsp.CascadedFilterEffect
import com.upmixtrainer.dsp.EffectChain
import com.upmixtrainer.dsp.FilterKind
import com.upmixtrainer.dsp.FilterSlope
import com.upmixtrainer.dsp.Loudness
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Auditioning an answer in ring-out plays the howl at the frequency named.
 *
 * The point is a direct pitch comparison: this is what you said was ringing,
 * this is what actually was. That only works if the ring really lands where it
 * was asked to, so it is measured rather than assumed.
 */
class FeedbackAuditionTest {

    private val sampleRate = 48_000
    private val exercise = FeedbackNotchExercise()

    private fun programme(frames: Int): FloatArray {
        val buffer = FloatArray(frames * 2)
        val random = kotlin.random.Random(11)
        for (f in 0 until frames) {
            val t = f.toDouble() / sampleRate
            val envelope = 0.5 + 0.5 * kotlin.math.sin(2.0 * Math.PI * 1.9 * t)
            val v = (random.nextDouble() * 2 - 1) * 0.14 * envelope
            buffer[f * 2] = v.toFloat()
            buffer[f * 2 + 1] = v.toFloat()
        }
        return buffer
    }

    private fun bandLevel(buffer: FloatArray, frames: Int, centre: Double): Double {
        val band = buffer.copyOf()
        EffectChain(
            listOf(
                CascadedFilterEffect(FilterKind.HIGHPASS, centre * 0.87, FilterSlope.SLOPE_48),
                CascadedFilterEffect(FilterKind.LOWPASS, centre * 1.15, FilterSlope.SLOPE_48),
            ),
        ).apply { prepare(sampleRate) }.process(band, frames)
        return Loudness.rmsDbfs(band, frames)
    }

    private fun ring(frequencyHz: Double): Pair<FloatArray, Int> {
        val frames = sampleRate * 5
        val buffer = programme(frames)
        val level = exercise.levels.first()
        exercise.createRingAt(frequencyHz, level)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)
        return buffer to frames
    }

    @Test
    fun `the audition rings at the frequency it was asked for`() {
        val target = 1000.0
        val (wet, frames) = ring(target)
        val dry = programme(frames)

        val lift = bandLevel(wet, frames, target) - bandLevel(dry, frames, target)
        assertTrue("the audition did not ring at $target Hz (${"%.1f".format(lift)} dB)", lift > 10.0)
    }

    @Test
    fun `a different guess rings at a different pitch`() {
        // The whole value of hearing your own answer is that a wrong one
        // sounds different. If both auditions produced the same pitch there
        // would be nothing to compare.
        val guess = 500.0
        val truth = 2000.0

        val (atGuess, frames) = ring(guess)
        val (atTruth, _) = ring(truth)

        val guessInItsOwnBand = bandLevel(atGuess, frames, guess)
        val truthInGuessBand = bandLevel(atTruth, frames, guess)

        assertTrue(
            "both auditions put their energy in the same place " +
                "($guessInItsOwnBand against $truthInGuessBand)",
            guessInItsOwnBand > truthInGuessBand + 10.0,
        )
    }

    @Test
    fun `every rung can audition anywhere in its own range`() {
        // The sweep lets the listener commit any frequency in the range, so
        // every one of them has to be playable back at them afterwards.
        for (level in exercise.levels) {
            val question = exercise.nextQuestion(
                index = 0,
                level = level,
                taskType = TaskType.MATCH,
                compensateLevel = true,
                random = kotlin.random.Random(level.level),
            )
            val range = question.matchRange ?: error("level ${level.level} has no range")
            for (value in listOf(range.start, kotlin.math.sqrt(range.start * range.endInclusive), range.endInclusive)) {
                val effect = exercise.createRingAt(value, level)
                effect.prepare(sampleRate)
                val frames = 4096
                val buffer = programme(frames)
                effect.process(buffer, frames)
                for (i in 0 until frames * 2) {
                    assertTrue(
                        "level ${level.level} at $value Hz produced a bad sample",
                        buffer[i].isFinite(),
                    )
                }
            }
        }
    }
}
