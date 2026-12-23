package com.upmixtrainer.training

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.RECORDINGS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log10

class StageWashTest {

    private val exercise = StageWashExercise()

    /** What the extra microphones add to a click, against the click itself, in dB. */
    private fun spillDb(count: Double, level: LevelDefinition): Double {
        val click = FloatArray(4800).also { it[0] = 1f; it[1] = 1f }
        val effect = exercise.createEffect(count, level, compensateLevel = false)
        effect.prepare(REFERENCE_SAMPLE_RATE)
        effect.process(click, click.size / 2)
        return 10 * log10((2 until click.size step 2).sumOf { click[it].toDouble() * click[it] })
    }

    @Test
    fun `every higher count is clearly more spill`() {
        for (level in exercise.levels) {
            for ((fewer, more) in level.optionValues.zipWithNext()) {
                val step = spillDb(more, level) - spillDb(fewer, level)
                assertTrue("level ${level.level}: $fewer to $more mics adds $step dB", step >= 3.0)
            }
        }
    }

    @Test
    fun `loudness does not give the count away`() {
        val dry = PinkNoise.stereoBuffer(4 * REFERENCE_SAMPLE_RATE, leftSeed = 1, rightSeed = 2)
        val level = exercise.levels.first()
        for (count in level.optionValues) {
            val wet = dry.copyOf()
            val effect = exercise.createEffect(count, level, compensateLevel = true)
            effect.prepare(REFERENCE_SAMPLE_RATE)
            effect.process(wet, wet.size / 2)
            assertEquals("$count mics", Loudness.rmsDbfs(dry, dry.size / 2), Loudness.rmsDbfs(wet, wet.size / 2), 0.5)
        }
    }

    @Test
    fun `it plays voices only`() {
        val voices = RECORDINGS.filter { it.kind == MaterialKind.SPEECH || it.kind == MaterialKind.VOICE_AND_GUITAR }
        assertEquals(voices.map { it.externalId }.toSet(), MaterialChoice.builtInFor(exercise.id))
        assertTrue(BuiltInSignalProvider.SPEECH in MaterialChoice.builtInFor(exercise.id)!!)
    }
}
