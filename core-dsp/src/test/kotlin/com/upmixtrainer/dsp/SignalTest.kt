package com.upmixtrainer.dsp

import com.upmixtrainer.language.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SignalTest {

    private val sampleRate = 48_000

    @Test
    fun `pink noise falls at about 3 dB per octave`() {
        val frames = sampleRate * 4
        val noise = PinkNoise.stereoBuffer(frames)

        // Compare band energy an octave apart using a narrow band-pass built
        // from a high-pass and a low-pass in series.
        fun bandEnergyDb(centre: Double): Double {
            val block = noise.copyOf()
            val band = EffectChain(
                listOf(
                    CascadedFilterEffect(FilterKind.HIGHPASS, centre / 1.12, FilterSlope.SLOPE_48),
                    CascadedFilterEffect(FilterKind.LOWPASS, centre * 1.12, FilterSlope.SLOPE_48),
                ),
            )
            band.prepare(sampleRate)
            band.process(block, frames)
            return Loudness.rmsDbfs(block, frames)
        }

        val low = bandEnergyDb(500.0)
        val high = bandEnergyDb(1000.0)
        // Constant relative bandwidth doubles with frequency (+3 dB) while pink
        // noise falls at 3 dB per octave, so equal-Q bands should measure equal.
        assertEquals("pink noise tilt", 0.0, low - high, 1.0)
    }

    @Test
    fun `stereo pink noise channels are decorrelated`() {
        val frames = sampleRate
        val noise = PinkNoise.stereoBuffer(frames)
        var sumLR = 0.0
        var sumLL = 0.0
        var sumRR = 0.0
        for (i in 0 until frames) {
            val l = noise[i * 2].toDouble()
            val r = noise[i * 2 + 1].toDouble()
            sumLR += l * r
            sumLL += l * l
            sumRR += r * r
        }
        val correlation = sumLR / kotlin.math.sqrt(sumLL * sumRR)
        assertTrue("channels correlate at $correlation", abs(correlation) < 0.05)
    }

    @Test
    fun `normalisation hits the target rms`() {
        val noise = PinkNoise.stereoBuffer(sampleRate)
        Loudness.normaliseInPlace(noise, targetDbfsRms = -20.0)
        assertEquals(-20.0, Loudness.rmsDbfs(noise), 0.5)
    }

    @Test
    fun `normalisation respects the true peak ceiling`() {
        // A signal with a very low crest factor would need huge gain to reach
        // the RMS target; the ceiling must win.
        val frames = 4800
        val square = FloatArray(frames * 2) { if ((it / 2) % 100 < 50) 0.5f else -0.5f }
        Loudness.normaliseInPlace(square, targetDbfsRms = 0.0, truePeakCeilingDbtp = -1.0)
        assertTrue(
            "true peak was ${Loudness.truePeakDbtp(square)} dBTP",
            Loudness.truePeakDbtp(square) <= -0.9,
        )
    }

    @Test
    fun `loop buffer wraps without a level dip at the seam`() {
        val seconds = 2
        val frames = sampleRate * seconds
        // White noise rather than pink: successive samples are uncorrelated, so
        // a short window has far less RMS variance and a real level dip at the
        // seam stands out instead of being buried in the natural variation of
        // pink noise, which swings several decibels over 10 ms all by itself.
        val random = kotlin.random.Random(1234)
        val samples = FloatArray(frames * 2) { (random.nextDouble() * 2.0 - 1.0).toFloat() }
        Loudness.normaliseInPlace(samples)
        val loop = LoopBuffer(samples, sampleRate, crossfadeMs = 50.0)

        val windowFrames = sampleRate / 200 // 5 ms
        val window = FloatArray(windowFrames * 2)
        val overallRms = Loudness.rmsDbfs(samples, frames)
        val windows = (loop.loopFrames * 3) / windowFrames

        var worst = 0.0
        repeat(windows) {
            loop.read(window, windowFrames)
            val deviation = Loudness.rmsDbfs(window, windowFrames) - overallRms
            if (abs(deviation) > abs(worst)) worst = deviation
        }
        // An equal-gain (linear) crossfade of uncorrelated material dips 3 dB at
        // the midpoint, and a fade to silence dips far further. Equal power
        // should stay inside the noise's own window-to-window variation.
        assertTrue("worst window deviated by $worst dB at the loop seam", abs(worst) < 2.0)
    }

    @Test
    fun `loop buffer random seek stays inside the loop body`() {
        val frames = sampleRate
        val loop = LoopBuffer(PinkNoise.stereoBuffer(frames), sampleRate)
        repeat(100) {
            loop.seekRandom()
            assertTrue(loop.position in 0 until loop.loopFrames)
        }
    }

    @Test
    fun `interchannel delay shifts the requested channel`() {
        val frames = 256
        val delay = InterchannelDelayEffect(1000.0) // 1 ms, exactly 48 samples
        delay.prepare(sampleRate)

        val buffer = FloatArray(frames * 2)
        buffer[0] = 1f
        buffer[1] = 1f
        delay.process(buffer, frames)

        assertEquals("left should be untouched", 1f, buffer[0], 1e-6f)
        assertEquals("right should be silent at t=0", 0f, buffer[1], 1e-6f)
        assertEquals("right impulse should land 48 samples later", 1f, buffer[48 * 2 + 1], 1e-3f)
    }

    @Test
    fun `interchannel level effect is symmetric and level preserving`() {
        val effect = InterchannelLevelEffect(6.0)
        effect.prepare(sampleRate)
        val buffer = floatArrayOf(1f, 1f)
        effect.process(buffer, 1)
        assertEquals(6.0, linearToDecibels(buffer[1].toDouble()) - linearToDecibels(buffer[0].toDouble()), 1e-6)
        assertEquals("overall level should be unchanged", 0.0, linearToDecibels(
            kotlin.math.sqrt((buffer[0] * buffer[0] + buffer[1] * buffer[1]).toDouble() / 2.0),
        ), 0.2)
    }

    @Test
    fun `width zero collapses to mono and width one is transparent`() {
        val mono = StereoWidthEffect(0.0)
        mono.prepare(sampleRate)
        val buffer = floatArrayOf(1f, -1f)
        mono.process(buffer, 1)
        assertEquals("mono should cancel an out of phase pair", 0f, buffer[0], 1e-6f)
        assertEquals(0f, buffer[1], 1e-6f)

        val transparent = StereoWidthEffect(1.0)
        transparent.prepare(sampleRate)
        val signal = floatArrayOf(0.5f, -0.25f)
        transparent.process(signal, 1)
        assertEquals(0.5f, signal[0], 1e-6f)
        assertEquals(-0.25f, signal[1], 1e-6f)
    }

    @Test
    fun `compressor static curve matches the ratio above threshold`() {
        val compressor = CompressorEffect(thresholdDb = -20.0, ratio = 4.0, attackMs = 1.0, releaseMs = 100.0, kneeDb = 0.0)
        assertEquals(0.0, compressor.gainReductionDb(-30.0), 1e-9)
        assertEquals(0.0, compressor.gainReductionDb(-20.0), 1e-9)
        // 12 dB over threshold at 4:1 leaves 3 dB over, so 9 dB of reduction.
        assertEquals(-9.0, compressor.gainReductionDb(-8.0), 1e-9)
    }

    @Test
    fun `compressor with unity ratio is transparent`() {
        val compressor = CompressorEffect(thresholdDb = -30.0, ratio = 1.0, attackMs = 5.0, releaseMs = 100.0)
        compressor.prepare(sampleRate)
        val reference = PinkNoise.stereoBuffer(2048)
        val processed = reference.copyOf()
        compressor.process(processed, 1024)
        for (i in 0 until 1024 * 2) {
            assertEquals(reference[i], processed[i], 1e-5f)
        }
    }

    @Test
    fun `level compensation cancels the loudness change of a lowpass`() {
        val filter = CascadedFilterEffect(FilterKind.LOWPASS, 1000.0, FilterSlope.SLOPE_48)
        val gainDb = LevelCompensation.measureGainDb(filter, sampleRate)
        assertTrue("a lowpass should lose energy, measured $gainDb dB of compensation", gainDb > 1.0)

        val compensated = EffectChain(
            listOf(
                CascadedFilterEffect(FilterKind.LOWPASS, 1000.0, FilterSlope.SLOPE_48),
                GainEffect(gainDb),
            ),
        )
        val residual = LevelCompensation.measureGainDb(compensated, sampleRate)
        assertEquals("compensated chain should be level neutral", 0.0, residual, 0.3)
    }

    @Test
    fun `effect chain sums magnitude responses in decibels`() {
        val chain = EffectChain(listOf(PeakingEqEffect(1000.0, 2.0, 6.0), GainEffect(-3.0)))
        chain.prepare(sampleRate)
        assertEquals(3.0, chain.magnitudeDbAt(1000.0), 0.2)
    }

    @Test
    fun `response grid is logarithmically spaced`() {
        val grid = ResponseGrid(20.0, 20_000.0, 4)
        assertEquals(20.0, grid.frequenciesHz.first(), 1e-6)
        assertEquals(20_000.0, grid.frequenciesHz.last(), 1e-6)
        val ratio1 = grid.frequenciesHz[1] / grid.frequenciesHz[0]
        val ratio2 = grid.frequenciesHz[2] / grid.frequenciesHz[1]
        assertEquals(ratio1, ratio2, 1e-9)
    }

    @Test
    fun `response curve floors deep stopbands so plots stay readable`() {
        val filter = CascadedFilterEffect(FilterKind.LOWPASS, 100.0, FilterSlope.SLOPE_48)
        filter.prepare(sampleRate)
        val curve = ResponseCurve.sample(filter, Words.same("1"), ResponseGrid(points = 128), floorDb = -30.0)
        assertTrue(curve.magnitudesDb.all { it >= -30.0 })
        assertEquals(-30.0, curve.minDb, 1e-9)
    }
}

class RenderCoreTest {

    private val sampleRate = 48_000
    private val blockFrames = 512

    private fun coreWithNoise(): Pair<RenderCore, FloatArray> {
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        val samples = PinkNoise.stereoBuffer(sampleRate)
        Loudness.normaliseInPlace(samples)
        core.setSource(LoopBuffer(samples, sampleRate))
        return core to FloatArray(blockFrames * 2)
    }

    @Test
    fun `path A is the untouched reference`() {
        val (core, out) = coreWithNoise()
        core.setEffect(CascadedFilterEffect(FilterKind.LOWPASS, 200.0, FilterSlope.SLOPE_48))
        // Let the queued effect land and the duck finish.
        repeat(4) { core.render(out, blockFrames) }
        core.render(out, blockFrames)
        assertTrue("reference path should not be attenuated", Loudness.rmsDbfs(out) > -30.0)
    }

    @Test
    fun `switching to path B applies the effect`() {
        val (core, out) = coreWithNoise()
        core.setEffect(CascadedFilterEffect(FilterKind.LOWPASS, 200.0, FilterSlope.SLOPE_48))
        repeat(4) { core.render(out, blockFrames) }
        val referenceRms = Loudness.rmsDbfs(out)

        core.selectedPath = ComparisonPath.B
        repeat(8) { core.render(out, blockFrames) }
        val processedRms = Loudness.rmsDbfs(out)

        assertTrue(
            "a 200 Hz lowpass should be clearly quieter than flat, got $referenceRms vs $processedRms",
            processedRms < referenceRms - 3.0,
        )
    }

    @Test
    fun `A to B switch introduces no sample discontinuity`() {
        val (core, out) = coreWithNoise()
        core.setEffect(CascadedFilterEffect(FilterKind.LOWPASS, 1000.0, FilterSlope.SLOPE_24))
        repeat(8) { core.render(out, blockFrames) }

        val steadyState = maxAbsStep(out, blockFrames)

        core.selectedPath = ComparisonPath.B
        var worst = 0.0
        repeat(6) {
            core.render(out, blockFrames)
            worst = maxOf(worst, maxAbsStep(out, blockFrames))
        }

        // NFR-2: no discontinuity larger than 1.25x the steady-state step.
        assertTrue(
            "switch step $worst exceeded 1.25x steady state $steadyState",
            worst <= steadyState * 1.25,
        )
    }

    @Test
    fun `crossfade completes within the configured time`() {
        val core = RenderCore(blockFrames, crossfadeMs = 10.0)
        core.prepare(sampleRate)
        val samples = PinkNoise.stereoBuffer(sampleRate)
        core.setSource(LoopBuffer(samples, sampleRate))
        val out = FloatArray(blockFrames * 2)

        core.render(out, blockFrames)
        assertEquals(0.0, core.currentMix, 1e-9)

        core.selectedPath = ComparisonPath.B
        // 10 ms at 48 kHz is 480 frames, so one 512-frame block is enough.
        core.render(out, blockFrames)
        assertEquals("crossfade should be complete after one block", 1.0, core.currentMix, 1e-9)
    }

    @Test
    fun `effect swap does not produce a click`() {
        val (core, out) = coreWithNoise()
        core.selectedPath = ComparisonPath.B
        core.setEffect(CascadedFilterEffect(FilterKind.LOWPASS, 4000.0, FilterSlope.SLOPE_48))
        repeat(8) { core.render(out, blockFrames) }
        val steadyState = maxAbsStep(out, blockFrames)

        // Swap to a very different filter, which starts with zeroed state.
        core.setEffect(CascadedFilterEffect(FilterKind.LOWPASS, 120.0, FilterSlope.SLOPE_48))
        var worst = 0.0
        repeat(4) {
            core.render(out, blockFrames)
            worst = maxOf(worst, maxAbsStep(out, blockFrames))
        }
        assertTrue(
            "effect swap step $worst exceeded 1.25x steady state $steadyState",
            worst <= steadyState * 1.25,
        )
    }

    @Test
    fun `output trim changes the level`() {
        // A steady tone rather than noise: consecutive noise blocks differ in
        // RMS by around a decibel, which would swamp the measurement.
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        core.setSource(LoopBuffer(sine(1000.0, sampleRate), sampleRate, crossfadeMs = 0.0))
        val out = FloatArray(blockFrames * 2)

        repeat(4) { core.render(out, blockFrames) }
        val unity = Loudness.rmsDbfs(out)

        core.outputTrimDb = -12.0
        // Trim is smoothed over 20 ms, so allow it to settle before measuring.
        repeat(6) { core.render(out, blockFrames) }
        val trimmed = Loudness.rmsDbfs(out)

        assertEquals(-12.0, trimmed - unity, 0.3)
    }

    private fun sine(frequencyHz: Double, sampleRate: Int, seconds: Int = 1): FloatArray {
        val frames = sampleRate * seconds
        return FloatArray(frames * 2) { i ->
            val frame = i / 2
            (0.5 * kotlin.math.sin(2.0 * Math.PI * frequencyHz * frame / sampleRate)).toFloat()
        }
    }

    @Test
    fun `safety limiter clamps and reports`() {
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        val loud = FloatArray(sampleRate * 2) { if (it % 2 == 0) 4f else -4f }
        core.setSource(LoopBuffer(loud, sampleRate, crossfadeMs = 0.0))
        val out = FloatArray(blockFrames * 2)

        assertFalse(core.clipped)
        core.render(out, blockFrames)
        assertTrue("limiter should have engaged", core.clipped)
        assertTrue("output exceeded the ceiling", out.all { abs(it) <= 0.8913f + 1e-6f })

        core.clearClipIndicator()
        assertFalse(core.clipped)
    }

    @Test
    fun `render without a source is silent rather than crashing`() {
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        val out = FloatArray(blockFrames * 2) { 1f }
        core.render(out, blockFrames)
        assertTrue(out.all { it == 0f })
    }

    @Test
    fun `A and B stay position locked`() {
        // Switching must not move the playback position, or the listener could
        // answer from the change of passage rather than the change of timbre.
        // A ramp makes the position readable straight out of the buffer.
        val frames = 48_000
        val samples = FloatArray(frames * 2) { (it / 2).toFloat() / frames }
        val core = RenderCore(blockFrames, crossfadeMs = 0.02)
        core.prepare(sampleRate)
        core.setSource(LoopBuffer(samples, sampleRate, crossfadeMs = 0.0))
        core.setEffect(GainEffect(-6.0))
        val out = FloatArray(blockFrames * 2)

        // Three blocks lets the fade-out, swap and fade-in complete.
        repeat(3) { core.render(out, blockFrames) }

        core.selectedPath = ComparisonPath.B
        core.render(out, blockFrames)

        val expectedPosition = (blockFrames * 3).toFloat() / frames
        val expectedLevel = expectedPosition * decibelsToLinear(-6.0).toFloat()
        assertEquals(
            "B path must continue from the same source position, attenuated by 6 dB",
            expectedLevel,
            out[0],
            1e-4f,
        )
    }

    private fun maxAbsStep(buffer: FloatArray, frames: Int): Double {
        var worst = 0.0
        for (i in 2 until frames * 2) {
            worst = maxOf(worst, abs(buffer[i] - buffer[i - 2]).toDouble())
        }
        return worst
    }
}

