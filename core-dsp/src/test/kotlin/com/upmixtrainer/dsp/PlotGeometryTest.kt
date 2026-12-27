package com.upmixtrainer.dsp

import com.upmixtrainer.language.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlotGeometryTest {

    private val geometry = PlotGeometry()
    private val width = 1000f
    private val height = 400f

    @Test
    fun `the frequency axis spans the full plot width`() {
        assertEquals(0f, geometry.xFor(20.0, width), 0.01f)
        assertEquals(width, geometry.xFor(20_000.0, width), 0.01f)
    }

    @Test
    fun `the frequency axis is logarithmic`() {
        // Equal frequency ratios must occupy equal horizontal distance.
        val a = geometry.xFor(200.0, width) - geometry.xFor(100.0, width)
        val b = geometry.xFor(2000.0, width) - geometry.xFor(1000.0, width)
        assertEquals(a, b, 0.01f)
    }

    @Test
    fun `zero decibels sits on the centre line`() {
        assertEquals(height / 2f, geometry.yFor(0.0, height), 0.01f)
    }

    @Test
    fun `positive decibels are drawn above the centre line`() {
        assertTrue(geometry.yFor(6.0, height) < height / 2f)
        assertTrue(geometry.yFor(-6.0, height) > height / 2f)
    }

    @Test
    fun `values beyond the range are clamped into the plot`() {
        assertEquals(0f, geometry.yFor(100.0, height), 0.01f)
        assertEquals(height, geometry.yFor(-100.0, height), 0.01f)
        assertEquals(0f, geometry.xFor(1.0, width), 0.01f)
        assertEquals(width, geometry.xFor(40_000.0, width), 0.01f)
    }

    @Test
    fun `the name of a curve never lies on its tip`() {
        fun left(hz: Double, db: Double, width: Float = this.width) = geometry.badgeLeft(
            ResponseCurve(Words.same("Ring"), doubleArrayOf(hz), doubleArrayOf(db)),
            60,
            width,
        )

        assertEquals("beyond the tip", geometry.xFor(1000.0, width) - 30f, left(1000.0, 6.0), 0.01f)
        for (hz in listOf(20.0, 63.0, 1000.0, 12_500.0, 16_000.0, 20_000.0)) for (db in listOf(12.0, -12.0)) for (width in listOf(300f, 1000f)) {
            val left = left(hz, db, width)
            val tip = geometry.xFor(hz, width)
            assertTrue("$hz Hz, $width: $left", left >= 0f && left + 60f <= width)
            assertTrue("$hz Hz, $width: $left is on the tip at $tip", left >= tip + 8f || left + 60f <= tip - 8f)
        }
    }

    @Test
    fun `x and frequency conversions round trip`() {
        for (frequency in listOf(20.0, 100.0, 440.0, 1000.0, 6300.0, 20_000.0)) {
            val x = geometry.xFor(frequency, width)
            assertEquals(frequency, geometry.frequencyAt(x, width), frequency * 0.001)
        }
    }

    @Test
    fun `clicking a curve selects that curve`() {
        val exercise = com.upmixtrainer.dsp.ResponseGrid(points = 256)
        val boost = PeakingEqEffect(1000.0, 1.4, 6.0).apply { prepare(48_000) }
        val cut = PeakingEqEffect(1000.0, 1.4, -6.0).apply { prepare(48_000) }
        val curves = listOf(
            ResponseCurve.sample(boost, Words.same("1"), exercise),
            ResponseCurve.sample(cut, Words.same("-1"), exercise),
        )

        val x = geometry.xFor(1000.0, width)
        val onBoost = geometry.yFor(6.0, height)
        val onCut = geometry.yFor(-6.0, height)

        assertEquals(0, geometry.curveAt(curves, x, onBoost, width, height))
        assertEquals(1, geometry.curveAt(curves, x, onCut, width, height))
    }

    @Test
    fun `clicking far from every curve selects nothing`() {
        val grid = ResponseGrid(points = 128)
        val effect = PeakingEqEffect(1000.0, 1.4, 3.0).apply { prepare(48_000) }
        val curves = listOf(ResponseCurve.sample(effect, Words.same("1"), grid))

        // Bottom corner, far from a curve that sits near 0 dB.
        assertNull(geometry.curveAt(curves, 10f, height - 1f, width, height))
    }

    @Test
    fun `an empty curve list selects nothing`() {
        assertNull(geometry.curveAt(emptyList(), 100f, 100f, width, height))
    }

    @Test
    fun `axis labels are short enough to sit under the plot`() {
        assertEquals("500", geometry.formatFrequencyLabel(500.0))
        assertEquals("2k", geometry.formatFrequencyLabel(2000.0))
        assertEquals("20k", geometry.formatFrequencyLabel(20_000.0))
    }

    @Test
    fun `decibel gridlines are symmetric and include zero`() {
        val lines = geometry.gridDecibels()
        assertTrue("0 dB must be drawn", lines.any { kotlin.math.abs(it) < 1e-9 })
        assertEquals(-geometry.rangeDb, lines.first(), 1e-9)
        assertEquals(geometry.rangeDb, lines.last(), 1e-9)
    }
}
