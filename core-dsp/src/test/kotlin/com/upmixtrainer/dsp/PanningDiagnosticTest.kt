package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Diagnostic coverage for the pan (interchannel level) path.
 *
 * The effect is exercised through the whole render chain, not in isolation,
 * because "panning does not work" can be caused anywhere between the effect and
 * the output buffer.
 */
class PanningDiagnosticTest {

    private val sampleRate = 48_000
    private val blockFrames = 512

    private fun rmsOfChannel(buffer: FloatArray, frames: Int, channel: Int): Double {
        var sum = 0.0
        for (frame in 0 until frames) {
            val v = buffer[frame * 2 + channel].toDouble()
            sum += v * v
        }
        return linearToDecibels(kotlin.math.sqrt(sum / frames))
    }

    /** Right minus left, in dB. Positive means the image sits to the right. */
    private fun balanceDb(buffer: FloatArray, frames: Int): Double =
        rmsOfChannel(buffer, frames, 1) - rmsOfChannel(buffer, frames, 0)

    @Test
    fun `effect produces the requested balance in isolation`() {
        for (difference in listOf(-12.0, -6.0, -1.0, 0.0, 1.0, 6.0, 12.0)) {
            val effect = InterchannelLevelEffect(difference)
            effect.prepare(sampleRate)
            val buffer = PinkNoise.stereoBuffer(4096, leftSeed = 3, rightSeed = 3)
            effect.process(buffer, 4096)
            assertEquals(
                "balance for $difference dB",
                difference,
                balanceDb(buffer, 4096),
                0.01,
            )
        }
    }

    @Test
    fun `effect preserves total energy so level is not a cue`() {
        val reference = PinkNoise.stereoBuffer(8192, leftSeed = 3, rightSeed = 4)
        val referenceRms = Loudness.rmsDbfs(reference, 8192)

        for (difference in listOf(-12.0, -6.0, -3.0, 0.0, 3.0, 6.0, 12.0)) {
            val effect = InterchannelLevelEffect(difference)
            effect.prepare(sampleRate)
            val buffer = reference.copyOf()
            effect.process(buffer, 8192)
            assertEquals(
                "overall level must not change with pan position ($difference dB)",
                referenceRms,
                Loudness.rmsDbfs(buffer, 8192),
                0.1,
            )
        }
    }

    @Test
    fun `pan is audible through the full render core on the B path`() {
        for (difference in listOf(-12.0, -6.0, -3.0, 3.0, 6.0, 12.0)) {
            val core = RenderCore(blockFrames)
            core.prepare(sampleRate)
            // Correlated material, i.e. a centred phantom image, which is the
            // hardest case for a balance change to be audible.
            val samples = PinkNoise.stereoBuffer(sampleRate, leftSeed = 5, rightSeed = 5)
            Loudness.normaliseInPlace(samples)
            core.setSource(LoopBuffer(samples, sampleRate, crossfadeMs = 0.0))
            core.setEffect(InterchannelLevelEffect(difference))

            val out = FloatArray(blockFrames * 2)
            // Let the effect swap and the A/B crossfade settle.
            core.selectedPath = ComparisonPath.B
            repeat(8) { core.render(out, blockFrames) }

            assertEquals(
                "render core did not reproduce a $difference dB pan",
                difference,
                balanceDb(out, blockFrames),
                0.5,
            )
        }
    }

    @Test
    fun `reference path stays centred while the processed path is panned`() {
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        val samples = PinkNoise.stereoBuffer(sampleRate, leftSeed = 5, rightSeed = 5)
        core.setSource(LoopBuffer(samples, sampleRate, crossfadeMs = 0.0))
        core.setEffect(InterchannelLevelEffect(12.0))

        val out = FloatArray(blockFrames * 2)
        repeat(8) { core.render(out, blockFrames) }
        assertEquals("A must remain centred", 0.0, balanceDb(out, blockFrames), 0.2)

        core.selectedPath = ComparisonPath.B
        repeat(8) { core.render(out, blockFrames) }
        assertEquals("B must be panned", 12.0, balanceDb(out, blockFrames), 0.5)
    }

    @Test
    fun `small pans are still reproduced accurately`() {
        // The hardest ladder levels use fractions of a decibel; rounding or a
        // float conversion error would wipe these out entirely.
        for (difference in listOf(0.1, 0.25, 0.5, 0.75)) {
            val effect = InterchannelLevelEffect(difference)
            effect.prepare(sampleRate)
            val buffer = PinkNoise.stereoBuffer(16384, leftSeed = 8, rightSeed = 8)
            effect.process(buffer, 16384)
            assertEquals(
                "small pan of $difference dB was lost",
                difference,
                balanceDb(buffer, 16384),
                0.01,
            )
        }
    }

    @Test
    fun `pan direction matches the label shown to the listener`() {
        // A positive value is labelled "R +n dB", so it must make the right
        // channel louder. A sign slip here would train the wrong association.
        val effect = InterchannelLevelEffect(6.0)
        effect.prepare(sampleRate)
        val buffer = PinkNoise.stereoBuffer(4096, leftSeed = 9, rightSeed = 9)
        effect.process(buffer, 4096)
        assertTrue(
            "positive values must move the image right",
            rmsOfChannel(buffer, 4096, 1) > rmsOfChannel(buffer, 4096, 0),
        )
    }

    @Test
    fun `zero difference is a true bypass`() {
        val effect = InterchannelLevelEffect(0.0)
        effect.prepare(sampleRate)
        val reference = PinkNoise.stereoBuffer(2048, leftSeed = 1, rightSeed = 2)
        val processed = reference.copyOf()
        effect.process(processed, 2048)
        for (i in reference.indices) {
            assertTrue(
                "0 dB must leave the signal untouched",
                abs(reference[i] - processed[i]) < 1e-6f,
            )
        }
    }
}
