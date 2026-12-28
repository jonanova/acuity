package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The steps of the calibration, which every app goes through. */
class CalibrationTest {

    private val good = EarRange(40.0, 14_000.0)
    private val bad = EarRange(63.0, 8000.0)

    @Test
    fun `headphones - each ear gets its own range, the left one first`() {
        val (steps, end) = measure(perEar = true, left = good, right = bad)
        assertEquals(
            listOf(Ear.LEFT to CalibrationStage.HIGH_END, Ear.LEFT to CalibrationStage.LOW_END, Ear.RIGHT to CalibrationStage.HIGH_END, Ear.RIGHT to CalibrationStage.LOW_END),
            steps.map { it.ear to it.stage }.distinct(),
        )
        assertEquals(listOf(20_000.0, 18_000.0, 16_000.0, 14_000.0, 20.0, 25.0, 31.5, 40.0), steps.filter { it.ear == Ear.LEFT }.map { it.frequencyHz })

        val before = ListeningProfile(name = "HD 650", perEar = true)
        assertEquals(
            ListeningProfile("HD 650", perEar = true, left = good, right = bad, referenceTrimDb = -8.0, calibratedEpochMs = 5),
            end.addTo(before, trimDb = -8.0, nowEpochMs = 5),
        )
        assertTrue(end.addTo(before, trimDb = -8.0).isCalibrated)
    }

    @Test
    fun `speakers - both ears are measured once and share the range`() {
        val (steps, end) = measure(perEar = false, left = good, right = good)
        assertEquals(listOf(Ear.BOTH to CalibrationStage.HIGH_END, Ear.BOTH to CalibrationStage.LOW_END), steps.map { it.ear to it.stage }.distinct())
        assertEquals(
            ListeningProfile(perEar = false, left = good, right = good, referenceTrimDb = 0.0, calibratedEpochMs = 5),
            end.addTo(ListeningProfile(perEar = false), trimDb = 0.0, nowEpochMs = 5),
        )
    }

    @Test
    fun `who hears nothing at all gets the narrowest range, not none`() {
        val deaf = EarRange(1000.0, 1000.0)
        val (steps, end) = measure(perEar = true, left = deaf, right = deaf)
        assertEquals(2 * (ListeningProfile.HIGH_TEST_FREQUENCIES + ListeningProfile.LOW_TEST_FREQUENCIES).size, steps.size)
        val narrowest = EarRange(ListeningProfile.LOW_TEST_FREQUENCIES.last(), ListeningProfile.HIGH_TEST_FREQUENCIES.last())
        with(end.addTo(ListeningProfile(), trimDb = 0.0)) { assertEquals(listOf(narrowest, narrowest), listOf(left, right)) }
    }

    @Test
    fun `the tone is what is asked about, in that ear only, and as loud as the noise says`() {
        val reference = ListeningProfile.REFERENCE_LEVEL_DBFS
        val noise = heard(checkNotNull(CalibrationState(perEar = true).signal(RATE)))
        for (side in listOf(noise.first, noise.second)) assertEquals(reference, dB(rms(side)), 1.0)

        for (perEar in listOf(true, false)) for (step in measure(perEar, bad, bad).first) {
            val (left, right) = heard(checkNotNull(step.signal(RATE)))
            for ((side, plays) in listOf(left to step.ear.left, right to step.ear.right)) {
                if (!plays) {
                    assertEquals("$step", 0f, side.maxOf(::abs))
                    continue
                }
                // The peak of a sine is 3 dB above its level. At 16 kHz no sample falls on the peak itself.
                assertEquals("$step", reference, dB(rms(side)) + 3.01, 0.2)
                val waves = side.toList().zipWithNext().count { (one, next) -> one < 0 && next >= 0 }
                assertEquals("$step", checkNotNull(step.frequencyHz), waves / SECONDS.toDouble(), 1.0)
            }
        }
    }

    @Test
    fun `nothing is asked before the volume is set, and nothing after the end`() {
        val start = CalibrationState(perEar = true)
        assertNull(start.frequencyHz)
        assertEquals(start, start.answered(true))
        assertEquals(start.levelIsSet(), start.levelIsSet().levelIsSet())
        val end = measure(perEar = true, left = good, right = good).second
        assertNull(end.signal(RATE))
        assertEquals(end, end.answered(true))
    }

    @Test
    fun `a deleted measurement leaves the setup as it was`() {
        val measured = ListeningProfile("Boxes", perEar = false, left = bad, right = bad, calibratedEpochMs = 5)
        assertEquals(ListeningProfile("Boxes", perEar = false), measured.cleared())
    }

    /** Every tone somebody with these ears is asked about, and what comes after the last one. */
    private fun measure(perEar: Boolean, left: EarRange, right: EarRange): Pair<List<CalibrationState>, CalibrationState> {
        val steps = mutableListOf(CalibrationState(perEar).levelIsSet())
        while (true) {
            val step = steps.last()
            val tone = step.frequencyHz ?: break
            steps += step.answered(step.ear.left && left.canHear(tone) || step.ear.right && right.canHear(tone))
        }
        val end = steps.removeLast()
        assertEquals(CalibrationStage.DONE, end.stage)
        return steps to end
    }

    /** The first seconds of [signal], left and right. */
    private fun heard(signal: LoopBuffer): Pair<FloatArray, FloatArray> {
        val both = FloatArray(SECONDS * RATE * 2).also { signal.read(it, SECONDS * RATE) }
        return FloatArray(SECONDS * RATE) { both[it * 2] } to FloatArray(SECONDS * RATE) { both[it * 2 + 1] }
    }

    private fun rms(samples: FloatArray) = kotlin.math.sqrt(samples.sumOf { it.toDouble() * it } / samples.size)
    private fun dB(level: Double) = 20 * kotlin.math.log10(level)

    private companion object {
        const val RATE = 48_000
        const val SECONDS = 2
    }
}
