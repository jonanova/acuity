package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgrammeLoudnessTest {
    private fun tone(hz: Double, left: Double, right: Double) = FloatArray(48_000 * 4).also { out ->
        for (i in 0 until out.size / 2) {
            val s = sin(2.0 * PI * hz * i / 48_000)
            out[2 * i] = (s * left).toFloat()
            out[2 * i + 1] = (s * right).toFloat()
        }
    }

    @Test fun `a full scale tone in one channel reads as the standard requires`() =
        assertEquals(-3.01, ProgrammeLoudness.lkfs(tone(997.0, 1.0, 0.0)), 0.05)

    @Test fun `both channels add up`() =
        assertEquals(-6.02, ProgrammeLoudness.lkfs(tone(997.0, 0.5, 0.5)), 0.05)

    @Test fun `deep bass counts for less and treble for more`() {
        assertEquals(-9.28, ProgrammeLoudness.lkfs(tone(40.0, 1.0, 0.0)), 0.1)
        assertEquals(0.34, ProgrammeLoudness.lkfs(tone(10_000.0, 1.0, 0.0)), 0.1)
    }

    @Test fun `silence is finite`() =
        assertEquals(-200.0, ProgrammeLoudness.lkfs(FloatArray(9_600)), 0.0)

    @Test(expected = IllegalArgumentException::class)
    fun `other sample rates are refused rather than misread`() {
        ProgrammeLoudness.lkfs(FloatArray(9_600), 44_100)
    }
}
