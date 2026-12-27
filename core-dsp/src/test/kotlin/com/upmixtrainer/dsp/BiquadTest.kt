package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.log2

class BiquadTest {

    private val sampleRate = 48_000

    @Test
    fun `butterworth lowpass is -3_01 dB at the cutoff for every slope`() {
        for (slope in FilterSlope.entries) {
            for (cutoff in listOf(100.0, 1000.0, 4000.0)) {
                val filter = CascadedFilterEffect(FilterKind.LOWPASS, cutoff, slope)
                filter.prepare(sampleRate)
                val db = linearToDecibels(filter.magnitudeAt(cutoff))
                assertEquals(
                    "lowpass ${slope.decibelsPerOctave} dB/oct at $cutoff Hz",
                    -3.0103,
                    db,
                    0.1,
                )
            }
        }
    }

    @Test
    fun `butterworth highpass is -3_01 dB at the cutoff for every slope`() {
        for (slope in FilterSlope.entries) {
            for (cutoff in listOf(100.0, 1000.0, 4000.0)) {
                val filter = CascadedFilterEffect(FilterKind.HIGHPASS, cutoff, slope)
                filter.prepare(sampleRate)
                val db = linearToDecibels(filter.magnitudeAt(cutoff))
                assertEquals(
                    "highpass ${slope.decibelsPerOctave} dB/oct at $cutoff Hz",
                    -3.0103,
                    db,
                    0.1,
                )
            }
        }
    }

    @Test
    fun `lowpass stopband slope matches the nominal dB per octave`() {
        // Measured an octave apart, well inside the stopband and low enough in
        // frequency that bilinear warping is negligible. Measuring at, say,
        // 2 kHz and 4 kHz would read about 1.4 dB/oct steep for the 48 dB/oct
        // filter purely because of warping, which is a property of the
        // transform, not an error in the filter (see the next test).
        val cutoff = 100.0
        for (slope in FilterSlope.entries) {
            val filter = CascadedFilterEffect(FilterKind.LOWPASS, cutoff, slope)
            filter.prepare(sampleRate)
            val lowerDb = linearToDecibels(filter.magnitudeAt(cutoff * 4))
            val upperDb = linearToDecibels(filter.magnitudeAt(cutoff * 8))
            val measured = lowerDb - upperDb
            assertEquals(
                "slope ${slope.decibelsPerOctave} dB/oct",
                slope.decibelsPerOctave.toDouble(),
                measured,
                0.5,
            )
        }
    }

    @Test
    fun `bilinear warping steepens the slope near Nyquist by a documented amount`() {
        // NFR-1 requires the deviation of the digital slope from the analogue
        // nominal near Nyquist to be documented rather than counted as an error.
        // This test pins the size of that deviation so a future coefficient
        // change cannot quietly make it worse.
        val filter = CascadedFilterEffect(FilterKind.LOWPASS, 500.0, FilterSlope.SLOPE_48)
        filter.prepare(sampleRate)
        val measured = linearToDecibels(filter.magnitudeAt(2000.0)) -
            linearToDecibels(filter.magnitudeAt(4000.0))
        assertTrue("expected warping to steepen the slope, measured $measured", measured > 48.0)
        assertTrue("warping deviation grew beyond the documented 2 dB, measured $measured", measured < 50.0)
    }

    @Test
    fun `lowpass passband is flat`() {
        val filter = CascadedFilterEffect(FilterKind.LOWPASS, 4000.0, FilterSlope.SLOPE_24)
        filter.prepare(sampleRate)
        for (f in listOf(20.0, 50.0, 100.0, 200.0, 400.0)) {
            val db = linearToDecibels(filter.magnitudeAt(f))
            assertTrue("passband at $f Hz was $db dB", abs(db) < 0.1)
        }
    }

    @Test
    fun `peaking eq delivers the requested gain at its centre frequency`() {
        for (gain in listOf(-12.0, -6.0, 3.0, 6.0, 12.0)) {
            val eq = PeakingEqEffect(1000.0, 4.0, gain)
            eq.prepare(sampleRate)
            val measured = linearToDecibels(eq.magnitudeAt(1000.0))
            assertEquals("peaking gain $gain dB", gain, measured, 0.2)
        }
    }

    @Test
    fun `shelves reach their nominal gain well past the corner`() {
        val high = ShelfEffect(ShelfKind.HIGH, 2000.0, 9.0)
        high.prepare(sampleRate)
        assertEquals(9.0, linearToDecibels(high.magnitudeAt(18_000.0)), 0.3)
        assertEquals(0.0, linearToDecibels(high.magnitudeAt(50.0)), 0.3)

        val low = ShelfEffect(ShelfKind.LOW, 200.0, -9.0)
        low.prepare(sampleRate)
        assertEquals(-9.0, linearToDecibels(low.magnitudeAt(20.0)), 0.3)
        assertEquals(0.0, linearToDecibels(low.magnitudeAt(15_000.0)), 0.3)
    }

    @Test
    fun `butterworth section Q values are the textbook ones`() {
        assertArrayEqualsWithin(doubleArrayOf(0.7071), BiquadDesign.butterworthSectionQs(2), 1e-3)
        assertArrayEqualsWithin(doubleArrayOf(0.5412, 1.3066), BiquadDesign.butterworthSectionQs(4), 1e-3)
    }

    @Test
    fun `filter is stable over a long run`() {
        val filter = CascadedFilterEffect(FilterKind.LOWPASS, 80.0, FilterSlope.SLOPE_48)
        filter.prepare(sampleRate)
        val block = PinkNoise.stereoBuffer(4096)
        repeat(200) {
            filter.process(block, 2048)
            for (v in block) {
                assertTrue("filter produced $v", v.isFinite() && abs(v) < 100f)
            }
        }
    }

    @Test
    fun `third octave step count matches the frequency ratio`() {
        assertEquals(3.0, ThirdOctave.stepsBetween(1000.0, 2000.0), 1e-9)
        assertEquals(-3.0, ThirdOctave.stepsBetween(1000.0, 500.0), 1e-9)
        assertEquals(1.0, ThirdOctave.stepsBetween(1000.0, 1000.0 * Math.pow(2.0, 1.0 / 3.0)), 1e-9)
        assertEquals(log2(4.0) * 3.0, ThirdOctave.stepsBetween(250.0, 1000.0), 1e-9)
    }

    @Test
    fun `third octave formatting is engineer readable`() {
        assertEquals("315 Hz", ThirdOctave.format(315.0).en)
        assertEquals("1 kHz", ThirdOctave.format(1000.0).en)
        assertEquals("12.5 kHz", ThirdOctave.format(12500.0).en)
        assertEquals("12,5 kHz", ThirdOctave.format(12500.0).de)
    }

    private fun assertArrayEqualsWithin(expected: DoubleArray, actual: DoubleArray, tolerance: Double) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals("index $i", expected[i], actual[i], tolerance)
        }
    }
}
