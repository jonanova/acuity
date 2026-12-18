package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttributeEffectsTest {

    private val sampleRate = 48_000
    private val frames = 16_384

    private fun programme() = PinkNoise.stereoBuffer(frames, leftSeed = 3, rightSeed = 4)
        .also { Loudness.normaliseInPlace(it) }

    private fun process(effect: StereoEffect, input: FloatArray): FloatArray {
        val buffer = input.copyOf()
        effect.prepare(sampleRate)
        effect.process(buffer, frames)
        return buffer
    }

    /** Level of the difference between processed and reference, in dB relative. */
    private fun differenceDb(reference: FloatArray, processed: FloatArray): Double {
        var sum = 0.0
        for (i in reference.indices) {
            val d = (processed[i] - reference[i]).toDouble()
            sum += d * d
        }
        return linearToDecibels(kotlin.math.sqrt(sum / reference.size)) -
            Loudness.rmsDbfs(reference, frames)
    }

    @Test
    fun `noise injection lands at the requested level`() {
        val reference = programme()
        for (level in listOf(-24.0, -36.0, -48.0)) {
            val processed = process(NoiseInjectionEffect(level), reference)
            assertEquals(
                "noise at $level dB",
                level,
                differenceDb(reference, processed),
                2.0,
            )
        }
    }

    @Test
    fun `quieter noise settings really are quieter`() {
        val reference = programme()
        val loud = differenceDb(reference, process(NoiseInjectionEffect(-24.0), reference))
        val quiet = differenceDb(reference, process(NoiseInjectionEffect(-48.0), reference))
        assertTrue("$quiet should be well below $loud", quiet < loud - 18.0)
    }

    @Test
    fun `hum sits at its fundamental and produces harmonics`() {
        val silence = FloatArray(frames * 2)
        val hum = process(HumEffect(humLevelDb = 0.0, fundamentalHz = 50.0), silence)

        fun bandLevel(centre: Double): Double {
            val buffer = hum.copyOf()
            val band = EffectChain(
                listOf(
                    CascadedFilterEffect(FilterKind.HIGHPASS, centre * 0.8, FilterSlope.SLOPE_48),
                    CascadedFilterEffect(FilterKind.LOWPASS, centre * 1.25, FilterSlope.SLOPE_48),
                ),
            )
            band.prepare(sampleRate)
            band.process(buffer, frames)
            return Loudness.rmsDbfs(buffer, frames)
        }

        val fundamental = bandLevel(50.0)
        val secondHarmonic = bandLevel(100.0)
        val wellAbove = bandLevel(2000.0)

        assertTrue("no energy at the fundamental", fundamental > -40.0)
        assertTrue("real hum has harmonics", secondHarmonic > fundamental - 20.0)
        assertTrue("hum should not reach the upper midrange", wellAbove < fundamental - 30.0)
    }

    @Test
    fun `hum is centred so it behaves like a real ground loop`() {
        val silence = FloatArray(frames * 2)
        val hum = process(HumEffect(humLevelDb = 0.0), silence)
        for (frame in 0 until 1000) {
            assertEquals(hum[frame * 2], hum[frame * 2 + 1], 1e-9f)
        }
    }

    @Test
    fun `colouration produces peaks and dips rather than a level shift`() {
        val effect = ColourationEffect(12.0)
        effect.prepare(sampleRate)

        val magnitudes = listOf(430.0, 1270.0, 3100.0).map { effect.magnitudeDbAt(it) }
        assertTrue("expected a peak", magnitudes.any { it > 6.0 })
        assertTrue("expected a dip", magnitudes.any { it < -6.0 })

        // Broadband level should barely move: this is colouration, not EQ tilt.
        val reference = programme()
        val processed = process(ColourationEffect(12.0), reference)
        val levelChange = Loudness.rmsDbfs(processed, frames) - Loudness.rmsDbfs(reference, frames)
        assertTrue("colouration shifted overall level by $levelChange dB", kotlin.math.abs(levelChange) < 3.0)
    }

    @Test
    fun `smaller colouration amounts are genuinely subtler`() {
        val reference = programme()
        val strong = differenceDb(reference, process(ColourationEffect(12.0), reference))
        val subtle = differenceDb(reference, process(ColourationEffect(1.0), reference))
        assertTrue("$subtle should be well below $strong", subtle < strong - 10.0)
    }

    @Test
    fun `reverb adds a decaying tail after the signal stops`() {
        // An impulse followed by silence: anything after the impulse is tail.
        val buffer = FloatArray(frames * 2)
        buffer[0] = 1f
        buffer[1] = 1f

        val effect = ReverbEffect(mixPercent = 50.0, decaySeconds = 1.0)
        effect.prepare(sampleRate)
        effect.process(buffer, frames)

        fun windowRms(startFrame: Int, length: Int): Double {
            var sum = 0.0
            for (frame in startFrame until startFrame + length) {
                val l = buffer[frame * 2].toDouble()
                val r = buffer[frame * 2 + 1].toDouble()
                sum += l * l + r * r
            }
            return kotlin.math.sqrt(sum / (length * 2))
        }

        val early = windowRms(2000, 4000)
        val late = windowRms(12000, 4000)

        assertTrue("no reverb tail was produced", early > 1e-5)
        assertTrue("the tail should decay, got early=$early late=$late", late < early)
    }

    @Test
    fun `a larger mix percentage really is more reverberant`() {
        // The whole point of switching to a percentage: the number must move
        // in the same direction as the thing being described.
        val reference = programme()
        var previous = -200.0
        for (percent in listOf(2.0, 5.0, 10.0, 20.0, 30.0)) {
            val amount = differenceDb(reference, process(ReverbEffect(percent), reference))
            assertTrue(
                "$percent % produced $amount dB, not more than the previous $previous dB",
                amount > previous,
            )
            previous = amount
        }
    }

    @Test
    fun `zero per cent wet leaves the signal untouched`() {
        val reference = programme()
        val processed = process(ReverbEffect(0.0), reference)
        for (i in reference.indices) {
            assertEquals(reference[i], processed[i], 1e-6f)
        }
    }

    @Test
    fun `reverb decorrelates the channels so it sounds like a space`() {
        val mono = PinkNoise.stereoBuffer(frames, leftSeed = 9, rightSeed = 9)
        // Fully wet, so the measurement sees the tail rather than the
        // correlated dry signal it is mixed with.
        val processed = process(ReverbEffect(100.0), mono)

        var sumLR = 0.0
        var sumLL = 0.0
        var sumRR = 0.0
        for (frame in 0 until frames) {
            val l = processed[frame * 2].toDouble()
            val r = processed[frame * 2 + 1].toDouble()
            sumLR += l * r
            sumLL += l * l
            sumRR += r * r
        }
        val correlation = sumLR / kotlin.math.sqrt(sumLL * sumRR)
        assertTrue("reverb left the channels fully correlated", correlation < 0.95)
    }

    @Test
    fun `every attribute effect stays stable and finite over a long run`() {
        val effects = listOf(
            NoiseInjectionEffect(-30.0),
            HumEffect(-30.0),
            ColourationEffect(6.0),
            ReverbEffect(10.0),
        )
        for (effect in effects) {
            effect.prepare(sampleRate)
            repeat(100) { iteration ->
                // Fresh material each pass. Reusing the processed buffer as the
                // next input feeds the output back in, which diverges for any
                // effect with gain above unity and tests nothing useful.
                val block = PinkNoise.stereoBuffer(1024, leftSeed = iteration + 1, rightSeed = iteration + 2)
                effect.process(block, 1024)
                for (v in block) {
                    assertTrue("${effect.name} produced $v", v.isFinite() && kotlin.math.abs(v) < 100f)
                }
            }
        }
    }

    @Test
    fun `hum lands at the requested level`() {
        val silence = FloatArray(frames * 2)
        for (level in listOf(-18.0, -30.0, -42.0)) {
            val hum = process(HumEffect(humLevelDb = level), silence)
            assertEquals(
                "hum at $level dB relative to a -20 dBFS programme",
                Loudness.DEFAULT_TARGET_DBFS_RMS + level,
                Loudness.rmsDbfs(hum, frames),
                1.0,
            )
        }
    }
}

