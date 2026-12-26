package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Sweeping a filter has to be continuous.
 *
 * Rebuilding the effect on every movement reset the filter state and made the
 * render core duck, which produced a burst of artefacts on every pixel of
 * travel. These tests hold the fix in place.
 */
class NotchSweepTest {

    private val sampleRate = 48_000
    private val blockFrames = 512

    private fun maxStep(buffer: FloatArray, frames: Int): Double {
        var worst = 0.0
        for (i in 2 until frames * 2) {
            worst = maxOf(worst, abs(buffer[i] - buffer[i - 2]).toDouble())
        }
        return worst
    }

    @Test
    fun `retuning a notch does not reset its state`() {
        val notch = NotchFilterEffect(1000.0, depthDb = 15.0, q = 30.0)
        notch.prepare(sampleRate)

        val block = PinkNoise.stereoBuffer(blockFrames)
        notch.process(block, blockFrames)

        // Retune mid-stream, then measure the very next block.
        notch.frequencyHz = 1200.0
        val next = PinkNoise.stereoBuffer(blockFrames, leftSeed = 3, rightSeed = 4)
        val steadyState = maxStep(next, blockFrames)
        notch.process(next, blockFrames)

        assertTrue(
            "retuning produced a discontinuity: ${maxStep(next, blockFrames)} against $steadyState",
            maxStep(next, blockFrames) <= steadyState * 1.5,
        )
    }

    @Test
    fun `a continuous sweep produces no clicks`() {
        // Simulates dragging the slider: many small retunes while audio flows.
        val notch = NotchFilterEffect(200.0, depthDb = 15.0, q = 60.0)
        notch.prepare(sampleRate)

        val reference = PinkNoise.stereoBuffer(blockFrames * 40)
        Loudness.normaliseInPlace(reference)

        var worst = 0.0
        var steadyState = 0.0
        for (step in 0 until 40) {
            val block = FloatArray(blockFrames * 2)
            System.arraycopy(reference, step * blockFrames * 2, block, 0, blockFrames * 2)
            steadyState = maxOf(steadyState, maxStep(block, blockFrames))

            // Sweep 200 Hz to 8 kHz across the drag.
            notch.frequencyHz = 200.0 * Math.pow(40.0, step / 39.0)
            notch.process(block, blockFrames)
            worst = maxOf(worst, maxStep(block, blockFrames))
        }

        assertTrue(
            "sweeping produced a step of $worst against a steady state of $steadyState",
            worst <= steadyState * 1.25,
        )
    }

    @Test
    fun `sweeping a notch through a howl produces no clicks`() {
        // Inside a feedback loop a click would go round and be heard again.
        // There is no programme here, so nothing covers one up.
        fun loudestStep(sweeping: Boolean): Double {
            val notch = NotchFilterEffect(8000.0, depthDb = 15.0, q = 40.0)
            val howl = FeedbackResonanceEffect(500.0, loopGainDb = 1.2, q = 40.0, ringMixDb = 6.0, insert = notch)
            howl.prepare(sampleRate)
            val start = PinkNoise.stereoBuffer(sampleRate * 2).also { Loudness.normaliseInPlace(it) }
            howl.process(start, sampleRate * 2)

            val block = FloatArray(blockFrames * 2)
            // The first blocks still carry the end of the noise.
            repeat(20) {
                block.fill(0f)
                howl.process(block, blockFrames)
            }

            // One recording, because a click would fall between two blocks.
            val heard = FloatArray(blockFrames * 2 * 400)
            for (step in 0 until 400) {
                // 8 kHz down to 125 Hz in four seconds, straight across the howl.
                if (sweeping) notch.frequencyHz = 8000.0 * Math.pow(1.0 / 64.0, step / 399.0)
                block.fill(0f)
                howl.process(block, blockFrames)
                block.copyInto(heard, step * blockFrames * 2)
            }
            return maxStep(heard, blockFrames * 400)
        }

        val steady = loudestStep(sweeping = false)
        val swept = loudestStep(sweeping = true)
        assertTrue("sweeping produced a step of $swept against $steady", swept <= steady * 1.25)
    }

    @Test
    fun `the notch still cuts where it is tuned`() {
        val notch = NotchFilterEffect(1000.0, depthDb = 18.0, q = 30.0)
        notch.prepare(sampleRate)
        assertEquals(-18.0, notch.magnitudeDbAt(1000.0), 0.5)

        notch.frequencyHz = 4000.0
        assertEquals("the cut should follow the tuning", -18.0, notch.magnitudeDbAt(4000.0), 0.5)
        assertTrue("and leave the old frequency alone", notch.magnitudeDbAt(1000.0) > -3.0)
    }
}

/**
 * The render core can play two independently rendered versions.
 *
 * Needed for mix exercises: a channel fader cannot be recovered by processing
 * a finished stereo mix, so those exercises supply both versions themselves.
 */
class DualSourceTest {

    private val sampleRate = 48_000
    private val blockFrames = 512

    @Test
    fun `A and B come from their own sources and stay in step`() {
        val frames = sampleRate
        // Ramps make position readable straight out of the buffer.
        val reference = FloatArray(frames * 2) { (it / 2).toFloat() / frames }
        val processed = FloatArray(frames * 2) { (it / 2).toFloat() / frames * 0.5f }

        val core = RenderCore(blockFrames, crossfadeMs = 0.02)
        core.prepare(sampleRate)
        core.setSourcePair(
            LoopBuffer(reference, sampleRate, crossfadeMs = 0.0),
            LoopBuffer(processed, sampleRate, crossfadeMs = 0.0),
        )

        val out = FloatArray(blockFrames * 2)
        repeat(3) { core.render(out, blockFrames) }
        val onA = out[0]

        core.selectedPath = ComparisonPath.B
        core.render(out, blockFrames)
        val onB = out[0]

        // out[0] is the first frame of the block just rendered, so after three
        // blocks it is the start of the third, not the position after it.
        val thirdBlockStart = (blockFrames * 2).toFloat() / frames
        val fourthBlockStart = (blockFrames * 3).toFloat() / frames

        assertEquals("A reads the reference", thirdBlockStart, onA, 1e-4f)
        assertEquals(
            "B reads the same moment of the processed version",
            fourthBlockStart * 0.5f,
            onB,
            1e-4f,
        )
    }

    @Test
    fun `switching back to a single source restores the effect path`() {
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        val samples = PinkNoise.stereoBuffer(sampleRate).also { Loudness.normaliseInPlace(it) }

        core.setSourcePair(
            LoopBuffer(samples, sampleRate, crossfadeMs = 0.0),
            LoopBuffer(samples, sampleRate, crossfadeMs = 0.0),
        )
        val out = FloatArray(blockFrames * 2)
        repeat(2) { core.render(out, blockFrames) }

        core.setSource(LoopBuffer(samples, sampleRate, crossfadeMs = 0.0))
        core.setEffect(GainEffect(-12.0))
        core.selectedPath = ComparisonPath.B
        repeat(8) { core.render(out, blockFrames) }

        assertTrue("the effect path should be active again", Loudness.rmsDbfs(out) < -25.0)
    }
}
