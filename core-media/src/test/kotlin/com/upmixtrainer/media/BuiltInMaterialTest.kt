package com.upmixtrainer.media

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialPreference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The generated library has to be good enough to train on, because for a new
 * user it is the only material there is.
 */
class BuiltInMaterialTest {

    private val provider = BuiltInSignalProvider(durationSeconds = 6)
    private val sampleRate = 48_000

    @Test
    fun `the fallback pool has five distinct items`() {
        val pool = BuiltInSignalProvider.FALLBACK_POOL
        assertEquals(5, pool.size)
        assertEquals(5, pool.map { it.externalId }.distinct().size)
    }

    @Test
    fun `the library covers the material types the specification asks for`() = runBlocking {
        val kinds = provider.list().map { provider.load(it, sampleRate).metadata.kind }.toSet()
        for (required in listOf(
            MaterialKind.SOLO_INSTRUMENT,
            MaterialKind.FULL_BAND,
            MaterialKind.DENSE_MIX,
            MaterialKind.SPEECH,
            MaterialKind.PINK_NOISE,
        )) {
            assertTrue("missing $required", kinds.contains(required))
        }
    }

    @Test
    fun `every item decodes to normalised audio`() = runBlocking {
        for (reference in provider.list()) {
            val material = provider.load(reference, sampleRate)
            // Measured over the whole item: material with a plucked envelope is
            // much louder in its first fraction of a second than on average,
            // so a short window would measure the attack rather than the level.
            val frames = material.loop.loopFrames
            val block = FloatArray(frames * 2)
            material.loop.read(block, frames)

            assertTrue("${reference.title} produced no audio", frames > 1000)
            assertTrue("${reference.title} produced non-finite audio", block.all { it.isFinite() })
            assertEquals(
                "${reference.title} is not at the common level",
                Loudness.DEFAULT_TARGET_DBFS_RMS,
                Loudness.rmsDbfs(block, frames),
                2.0,
            )
        }
    }

    @Test
    fun `every item is analysed so questions can start where the effect is audible`() = runBlocking {
        for (reference in provider.list()) {
            val material = provider.load(reference, sampleRate)
            assertNotNull("${reference.title} has no analysis", material.analysis)
            assertTrue(
                "${reference.title} offers no usable start point",
                material.analysis!!.bestStarts(MaterialPreference.BROADBAND).isNotEmpty(),
            )
        }
    }

    @Test
    fun `the dense mix is harder material than the solo instrument`() = runBlocking {
        val solo = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.SOLO_INSTRUMENT },
            sampleRate,
        )
        val dense = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.DENSE_MIX },
            sampleRate,
        )
        assertEquals(MaterialDifficulty.EASY, solo.metadata.difficulty)
        assertEquals(MaterialDifficulty.HARD, dense.metadata.difficulty)
    }

    @Test
    fun `the dense mix has energy across the spectrum`() = runBlocking {
        // Filter exercises need broadband material; a fallback that was all
        // bass would make half the answers inaudible.
        val dense = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.DENSE_MIX },
            sampleRate,
        )
        val spread = dense.analysis!!.segments.map { it.spectralSpread }.average()
        assertTrue("dense mix spectral spread was only $spread", spread > 0.55)
    }

    @Test
    fun `speech-like material puts its energy in the voice band`() = runBlocking {
        val speech = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.SPEECH },
            sampleRate,
        )
        val block = FloatArray(16_384 * 2)
        speech.loop.read(block, 16_384)

        fun bandLevel(low: Double, high: Double): Double {
            val slice = block.copyOf()
            val band = com.upmixtrainer.dsp.EffectChain(
                listOf(
                    com.upmixtrainer.dsp.CascadedFilterEffect(
                        com.upmixtrainer.dsp.FilterKind.HIGHPASS, low,
                        com.upmixtrainer.dsp.FilterSlope.SLOPE_48,
                    ),
                    com.upmixtrainer.dsp.CascadedFilterEffect(
                        com.upmixtrainer.dsp.FilterKind.LOWPASS, high,
                        com.upmixtrainer.dsp.FilterSlope.SLOPE_48,
                    ),
                ),
            )
            band.prepare(sampleRate)
            band.process(slice, 16_384)
            return Loudness.rmsDbfs(slice, 16_384)
        }

        val voice = bandLevel(300.0, 3000.0)
        val veryHigh = bandLevel(10_000.0, 16_000.0)
        assertTrue("voice band $voice should dominate the top $veryHigh", voice > veryHigh + 12.0)
    }

    @Test
    fun `every item records a licence`() = runBlocking {
        for (reference in provider.list()) {
            val licence = provider.load(reference, sampleRate).metadata.licence
            assertTrue("${reference.title} has no licence", licence.isNotBlank())
            assertTrue(
                "${reference.title} should be free of third-party rights",
                licence.contains("no third-party rights"),
            )
        }
    }
}

