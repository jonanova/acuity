package com.upmixtrainer.training

import kotlin.math.abs
import kotlin.math.log2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SweepPlotTest {

    @Test
    fun `before the answer the plot is a dip where the notch is`() {
        for (hz in listOf(63.0, 1000.0, 16_000.0)) {
            val notch = SweepPlot.curves(hz).single()
            assertTrue(notch.badgeMagnitudeDb < -10)
            assertTrue("dip at ${notch.badgeFrequencyHz} Hz", near(hz, notch.badgeFrequencyHz))
        }
    }

    @Test
    fun `after it the ringing stands beside the notch`() {
        val (notch, ring) = SweepPlot.curves(notchHz = 250.0, ringHz = 4000.0)
        assertEquals("Ring", ring.badge.en)
        assertTrue(near(250.0, notch.badgeFrequencyHz))
        assertTrue(ring.badgeMagnitudeDb > 3)
        assertTrue(near(4000.0, ring.badgeFrequencyHz))
    }

    /** Within a sixth of an octave. */
    private fun near(expected: Double, actual: Double) = abs(log2(actual / expected)) < 1.0 / 6
}
