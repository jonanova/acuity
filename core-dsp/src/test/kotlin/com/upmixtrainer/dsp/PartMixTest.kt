package com.upmixtrainer.dsp

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartMixTest {
    private val parts = MixPart.values()
    private fun faults(level: Double, reverb: Double) = parts.flatMap { part ->
        val size = if (part == MixPart.REVERB) reverb else level
        listOf(mapOf(part to size), mapOf(part to -size))
    }

    @Test fun `each part sits at its researched level`() {
        val targets = mapOf(MixPart.VOCALS to -3.0, MixPart.INSTRUMENTS to -5.5, MixPart.DRUMS to -7.5, MixPart.REVERB to -14.0)
        for (seed in 0 until 6) {
            val mix = PartMix.create(Random(seed))
            for ((part, lu) in targets) assertEquals("$part, seed $seed", lu, mix.relativeLu(part), 0.3)
        }
    }

    @Test fun `every version has the same loudness and stays below the limiter`() {
        for (seed in 0 until 6) {
            val mix = PartMix.create(Random(seed))
            for (offsets in faults(9.0, 12.0) + faults(3.5, 7.0) + listOf(emptyMap())) {
                val audio = mix.render(offsets)
                assertEquals("$offsets", -20.0, ProgrammeLoudness.lkfs(audio), 0.1)
                assertTrue("$offsets clips", audio.maxOf { abs(it) } < 0.89f)
            }
        }
    }

    @Test fun `the smallest faults still change the sound`() {
        val mix = PartMix.create(Random(1))
        val balanced = mix.render()
        for (offsets in faults(3.5, 7.0)) {
            val faulty = mix.render(offsets)
            val difference = FloatArray(balanced.size) { faulty[it] - balanced[it] }
            val db = Loudness.rmsDbfs(difference, difference.size / 2) - Loudness.rmsDbfs(balanced, balanced.size / 2)
            assertTrue("$offsets differs by only $db dB", db > -26.0)
        }
    }

    @Test fun `moving every part together changes nothing, so reverb follows the faders`() {
        val mix = PartMix.create(Random(2))
        val balanced = mix.render()
        val lowered = mix.render(mapOf(MixPart.VOCALS to -6.0, MixPart.INSTRUMENTS to -6.0, MixPart.DRUMS to -6.0))
        for (i in balanced.indices) assertEquals(balanced[i], lowered[i], 1e-3f)
    }

    @Test fun `the mildest reverb excess is past the level listeners reject`() {
        for (seed in 0 until 6) {
            assertTrue(PartMix.create(Random(seed)).relativeLu(MixPart.REVERB, mapOf(MixPart.REVERB to 7.0)) >= -9.0)
        }
    }

    @Test fun `arrangements vary but always contain every part`() {
        val line = (0 until 12).map { PartMix.create(Random(it)).channelNames.toSet() }
        assertTrue("only ${line.toSet().size} arrangements", line.toSet().size >= 5)
        for (names in line) {
            assertTrue(names.containsAll(listOf("Kick", "Snare", "Hi-hat", "Bass", "Lead vocal")))
            assertTrue("Guitar" in names || "Keys" in names)
        }
    }
}
