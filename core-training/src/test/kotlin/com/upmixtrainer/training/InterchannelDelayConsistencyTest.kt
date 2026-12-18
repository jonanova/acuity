package com.upmixtrainer.training

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The same delay has to sound the same wherever it appears in the ladder.
 *
 * 30 ms is offered on four different rungs. If the rung changed anything about
 * how it is rendered, a listener learning "this is what 30 ms sounds like"
 * would be learning something that is not true, and the ladder would be
 * teaching noise.
 */
class InterchannelDelayConsistencyTest {

    private val sampleRate = 48_000
    private val exercise = InterchannelDelayExercise()

    /** Programme with plenty of transients, so a delay is easy to see. */
    private fun material(frames: Int): FloatArray {
        val buffer = FloatArray(frames * 2)
        val random = kotlin.random.Random(23)
        for (f in 0 until frames) {
            val t = f.toDouble() / sampleRate
            val tick = if (f % 4000 < 40) 1.0 else 0.15
            val l = (random.nextDouble() * 2 - 1) * 0.3 * tick
            val r = (random.nextDouble() * 2 - 1) * 0.3 * tick +
                0.2 * kotlin.math.sin(2.0 * Math.PI * 220.0 * t)
            buffer[f * 2] = l.toFloat()
            buffer[f * 2 + 1] = r.toFloat()
        }
        return buffer
    }

    private fun render(value: Double, level: LevelDefinition): FloatArray {
        val frames = sampleRate / 2
        val buffer = material(frames)
        exercise.createEffect(value, level, compensateLevel = false)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)
        return buffer
    }

    @Test
    fun `a given delay renders identically on every rung that offers it`() {
        // Every value that appears on more than one rung, checked sample for
        // sample rather than by ear.
        val byValue = mutableMapOf<Double, MutableList<LevelDefinition>>()
        for (level in exercise.levels) {
            for (value in level.optionValues) {
                byValue.getOrPut(value) { mutableListOf() } += level
            }
        }

        val shared = byValue.filterValues { it.size > 1 }
        assertTrue("no value is shared between rungs, so nothing was compared", shared.isNotEmpty())

        for ((value, levels) in shared) {
            val reference = render(value, levels.first())
            for (level in levels.drop(1)) {
                assertArrayEquals(
                    "$value us renders differently on level ${level.level} " +
                        "than on level ${levels.first().level}",
                    reference,
                    render(value, level),
                    0.0f,
                )
            }
        }
    }

    @Test
    fun `thirty milliseconds is thirty milliseconds on every rung`() {
        // The specific case that prompted this: 30 ms appears alongside 100 ms
        // on one rung and alongside 3 ms on another.
        val target = 30_000.0
        val levels = exercise.levels.filter { target in it.optionValues }
        assertTrue("30 ms should appear on several rungs", levels.size >= 2)

        for (level in levels) {
            val measured = measureMicroseconds(target, level)
            assertEquals(
                "level ${level.level} rendered 30 ms as ${"%.2f".format(measured / 1000)} ms",
                target,
                measured,
                50.0,
            )
        }
    }

    /** Delay measured from where a single click reappears on the late channel. */
    private fun measureMicroseconds(value: Double, level: LevelDefinition): Double {
        val frames = sampleRate / 2
        val buffer = FloatArray(frames * 2)
        buffer[100 * 2] = 1.0f
        buffer[100 * 2 + 1] = 1.0f

        exercise.createEffect(value, level, compensateLevel = false)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)

        val channel = if (value > 0) 1 else 0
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
    fun `the early channel is never touched`() {
        // Only one side is delayed. If the other side changed too, the whole
        // image would move rather than leaning, which is a different effect.
        for (value in listOf(-100_000.0, -30_000.0, 30_000.0, 100_000.0)) {
            val level = exercise.levels.first { value in it.optionValues }
            val dry = material(sampleRate / 2)
            val wet = render(value, level)
            val earlyChannel = if (value > 0) 0 else 1
            for (f in 0 until sampleRate / 2) {
                assertEquals(
                    "$value us altered the early channel at frame $f",
                    dry[f * 2 + earlyChannel],
                    wet[f * 2 + earlyChannel],
                    0.0f,
                )
            }
        }
    }
}
