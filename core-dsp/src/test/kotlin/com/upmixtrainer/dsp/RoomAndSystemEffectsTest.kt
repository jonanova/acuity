package com.upmixtrainer.dsp

import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the three effects behind room modes, stage wash and distortion. */
class RoomAndSystemEffectsTest {

    private val sampleRate = 48_000

    private fun programme(frames: Int, seed: Int = 3): FloatArray {
        val buffer = FloatArray(frames * 2)
        val random = kotlin.random.Random(seed)
        for (f in 0 until frames) {
            val v = (random.nextDouble() * 2 - 1) * 0.2
            buffer[f * 2] = v.toFloat()
            buffer[f * 2 + 1] = v.toFloat()
        }
        return buffer
    }

    /**
     * Level in a band around [centre].
     *
     * The width matters: a mode at Q 30 is only a couple of hertz wide, so a
     * wide band averages the boost away against the unboosted energy either
     * side and reports almost nothing.
     */
    private fun bandLevel(
        buffer: FloatArray,
        frames: Int,
        centre: Double,
        width: Double = 0.06,
    ): Double {
        val band = buffer.copyOf()
        EffectChain(
            listOf(
                CascadedFilterEffect(FilterKind.HIGHPASS, centre * (1 - width), FilterSlope.SLOPE_48),
                CascadedFilterEffect(FilterKind.LOWPASS, centre * (1 + width), FilterSlope.SLOPE_48),
            ),
        ).apply { prepare(sampleRate) }.process(band, frames)
        return Loudness.rmsDbfs(band, frames)
    }

    /** A steady sine, for measuring gain at one exact frequency. */
    private fun sine(frames: Int, hz: Double): FloatArray {
        val buffer = FloatArray(frames * 2)
        for (f in 0 until frames) {
            val v = 0.2 * kotlin.math.sin(2.0 * Math.PI * hz * f / sampleRate)
            buffer[f * 2] = v.toFloat()
            buffer[f * 2 + 1] = v.toFloat()
        }
        return buffer
    }

    /**
     * Gain at one frequency, measured over the second half of the buffer.
     *
     * A resonance this sharp takes time to build, so the first half is the
     * mode charging rather than its steady gain.
     */
    private fun gainAt(effect: StereoEffect, hz: Double): Double {
        val frames = sampleRate * 2
        val dry = sine(frames, hz)
        val wet = dry.copyOf()
        effect.prepare(sampleRate)
        effect.process(wet, frames)

        val half = frames / 2
        val tail = FloatArray(half * 2)
        System.arraycopy(wet, half * 2, tail, 0, half * 2)
        val dryTail = FloatArray(half * 2)
        System.arraycopy(dry, half * 2, dryTail, 0, half * 2)
        return Loudness.rmsDbfs(tail, half) - Loudness.rmsDbfs(dryTail, half)
    }

    @Test
    fun `a room mode lifts its own frequency and leaves its neighbours alone`() {
        // Measured with sine probes rather than by band filtering. At Q 30 the
        // resonance is only about three hertz wide, so any band wide enough to
        // be numerically comfortable averages the lift away against the
        // unboosted energy either side and reports almost nothing.
        val target = 80.0
        val onMode = gainAt(RoomModeEffect(target, gainDb = 12.0, q = 30.0), target)
        assertTrue(
            "the mode did not lift its own frequency (${"%.1f".format(onMode)} dB)",
            onMode > 9.0,
        )

        // Two octaves up is clear of the dominant mode and of both neighbours,
        // which sit at 0.66 and 1.51 times the centre.
        val away = gainAt(RoomModeEffect(target, gainDb = 12.0, q = 30.0), target * 4)
        assertTrue(
            "the mode is not selective: ${"%.1f".format(away)} dB two octaves away",
            away < 1.0,
        )
    }

    @Test
    fun `a sharper mode rings for longer`() {
        // The defining cue for a room mode is that the note hangs on, so decay
        // has to follow Q rather than being a fixed colouration.
        val loose = RoomModeEffect(80.0, q = 15.0).decaySeconds
        val tight = RoomModeEffect(80.0, q = 45.0).decaySeconds
        assertTrue("a sharper mode should ring longer", tight > loose * 2.5)

        // A hall, not a flutter echo: values have to land in a plausible range.
        assertTrue("decay is implausibly short", loose > 0.2)
        assertTrue("decay is implausibly long", tight < 2.0)
    }

    @Test
    fun `every extra open mic makes the comb deeper`() {
        // More arrivals of the same sound means a more broken response. The
        // measure is how far the signal departs from the single-mic reference.
        val frames = sampleRate * 2
        val dry = programme(frames)

        fun departure(count: Int): Double {
            val wet = dry.copyOf()
            OpenMicsEffect(count, seed = count * 7919)
                .apply { prepare(sampleRate) }
                .process(wet, frames)
            // Level is not the cue, so it is taken out before comparing.
            val gain = decibelsToLinear(
                Loudness.rmsDbfs(dry, frames) - Loudness.rmsDbfs(wet, frames),
            )
            var sum = 0.0
            for (i in 0 until frames * 2) {
                val d = dry[i] - wet[i] * gain
                sum += d * d
            }
            return sqrt(sum / (frames * 2))
        }

        val two = departure(2)
        val four = departure(4)
        val eight = departure(8)
        assertTrue("four mics should depart further than two ($two then $four)", four > two)
        assertTrue("eight should depart further than four ($four then $eight)", eight > four)
    }

    @Test
    fun `clipping changes the shape without changing the level`() {
        val frames = sampleRate
        val dry = programme(frames)
        val wet = dry.copyOf()
        ClippingEffect(driveDb = 9.0).apply { prepare(sampleRate) }.process(wet, frames)

        val levelChange = Loudness.rmsDbfs(wet, frames) - Loudness.rmsDbfs(dry, frames)
        assertTrue(
            "clipping should not be audible as a level change (${"%.2f".format(levelChange)} dB)",
            kotlin.math.abs(levelChange) < 2.0,
        )

        var peak = 0.0
        for (i in 0 until frames * 2) peak = maxOf(peak, kotlin.math.abs(wet[i].toDouble()))
        var dryPeak = 0.0
        for (i in 0 until frames * 2) dryPeak = maxOf(dryPeak, kotlin.math.abs(dry[i].toDouble()))
        assertTrue("peaks should be flattened", peak < dryPeak)
    }

    @Test
    fun `more drive means more distortion`() {
        val frames = sampleRate
        val dry = programme(frames)

        fun departure(driveDb: Double): Double {
            val wet = dry.copyOf()
            ClippingEffect(driveDb = driveDb).apply { prepare(sampleRate) }.process(wet, frames)
            var sum = 0.0
            for (i in 0 until frames * 2) {
                val d = dry[i] - wet[i]
                sum += d * d
            }
            return sqrt(sum / (frames * 2))
        }

        val gentle = departure(1.0)
        val hard = departure(12.0)
        assertTrue("12 dB in should distort far more than 1 dB ($gentle then $hard)", hard > gentle * 3)
        assertTrue("1 dB in should still do something ($gentle)", gentle > 1e-5)
    }
}

