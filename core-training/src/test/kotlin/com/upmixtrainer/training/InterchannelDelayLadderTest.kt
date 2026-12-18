package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The delay ladder has to deliver the delays it advertises.
 *
 * [com.upmixtrainer.dsp.InterchannelDelayEffect] sizes its line from a maximum
 * and silently clamps anything longer. With the default 50 ms that made the
 * 100 ms and 30 ms rungs collapse towards each other, so two levels would have
 * sounded the same and the ladder would have stopped getting easier at the
 * bottom without anything failing.
 */
class InterchannelDelayLadderTest {

    private val sampleRate = 48_000
    private val exercise = InterchannelDelayExercise()

    /** Delay measured by finding where the late channel repeats the early one. */
    private fun measuredDelayMicroseconds(requestedMicroseconds: Double): Double {
        val frames = sampleRate / 2
        val buffer = FloatArray(frames * 2)
        // A single click, so the delay is visible as a second impulse.
        buffer[100 * 2] = 1.0f
        buffer[100 * 2 + 1] = 1.0f

        exercise.createEffect(requestedMicroseconds, exercise.levels.first(), false)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)

        // The delayed side is whichever channel did not fire at frame 100.
        val channel = if (requestedMicroseconds > 0) 1 else 0
        var peakFrame = -1
        var peak = 0.0
        for (f in 0 until frames) {
            val v = abs(buffer[f * 2 + channel].toDouble())
            if (v > peak) {
                peak = v
                peakFrame = f
            }
        }
        return (peakFrame - 100).toDouble() / sampleRate * 1_000_000.0
    }

    @Test
    fun `the longest rung really is a hundred milliseconds`() {
        val measured = measuredDelayMicroseconds(100_000.0)
        assertEquals(
            "100 ms was clamped to ${"%.1f".format(measured / 1000)} ms",
            100_000.0,
            measured,
            2_000.0,
        )
    }

    @Test
    fun `every value on every rung is delivered, not clamped`() {
        for (level in exercise.levels) {
            for (value in level.optionValues) {
                val measured = measuredDelayMicroseconds(value)
                val requested = abs(value)
                // One sample at 48 kHz is about 21 microseconds, so the
                // tightest rungs are allowed a couple of samples of rounding.
                val tolerance = maxOf(requested * 0.05, 45.0)
                assertTrue(
                    "level ${level.level}: asked for $requested us, got ${"%.0f".format(measured)} us",
                    abs(measured - requested) <= tolerance,
                )
            }
        }
    }

    @Test
    fun `the ladder starts with an audible echo and ends near the image threshold`() {
        val first = exercise.levels.first().optionValues.maxOf { abs(it) }
        val last = exercise.levels.last().optionValues.maxOf { abs(it) }

        assertTrue("the first rung should be a plain repeat, not an image shift", first >= 50_000.0)
        assertTrue("the last rung should be down in image territory", last <= 1_000.0)

        // And it has to fall the whole way, with no rung easier than the one
        // before it.
        val hardest = exercise.levels.map { level -> level.optionValues.minOf { abs(it) } }
        for (i in 1 until hardest.size) {
            assertTrue(
                "level ${i + 1} is easier than level $i (${hardest[i]} us against ${hardest[i - 1]} us)",
                hardest[i] <= hardest[i - 1],
            )
        }
    }
}
