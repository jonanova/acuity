package com.upmixtrainer.media

import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.dsp.PartMix
import com.upmixtrainer.dsp.ProgrammeLoudness
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartMixTest {
    private val parts = MixPart.values()
    private val mixes = BandPassage.values().associateWith { PartMix.create(BandRecording.load(it)) }
    private fun faults(level: Double, reverb: Double) = parts.flatMap { part ->
        val size = if (part == MixPart.REVERB) reverb else level
        listOf(mapOf(part to size), mapOf(part to -size))
    }

    @Test fun `each part sits at its researched level`() {
        val targets = mapOf(MixPart.VOCALS to -3.0, MixPart.INSTRUMENTS to -5.5, MixPart.DRUMS to -7.5, MixPart.REVERB to -14.0)
        for ((passage, mix) in mixes) {
            for ((part, lu) in targets) assertEquals("$part, $passage", lu, mix.relativeLu(part), 0.3)
        }
    }

    @Test fun `every version has the same loudness and stays below the limiter`() {
        for ((passage, mix) in mixes) {
            for (offsets in faults(9.0, 12.0) + faults(3.5, 7.0) + listOf(emptyMap())) {
                val audio = mix.render(offsets)
                assertEquals("$passage, $offsets", -20.0, ProgrammeLoudness.lkfs(audio), 0.1)
                assertTrue("$passage, $offsets peaks at ${audio.maxOf { abs(it) }}", audio.maxOf { abs(it) } < 0.89f)
            }
        }
    }

    @Test fun `moving every part together changes nothing, so reverb follows the faders`() {
        val mix = mixes.getValue(BandPassage.MIX_TAPE_CHORUS)
        val balanced = mix.render()
        val lowered = mix.render(mapOf(MixPart.VOCALS to -6.0, MixPart.INSTRUMENTS to -6.0, MixPart.DRUMS to -6.0))
        for (i in balanced.indices) assertEquals(balanced[i], lowered[i], 1e-3f)
    }

    @Test fun `the mildest reverb excess is past the level listeners reject`() {
        for (mix in mixes.values) {
            assertTrue(mix.relativeLu(MixPart.REVERB, mapOf(MixPart.REVERB to 7.0)) >= -9.0)
        }
    }
}
