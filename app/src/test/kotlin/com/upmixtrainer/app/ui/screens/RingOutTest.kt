package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.ThirdOctave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Feedback ring-out: a notch to sweep until the ringing stops. */
class RingOutTest {

    @Test
    fun `the frequency that stands out by ear is the right answer`() = TestSession.use {
        start(RING_OUT)
        model.switchTo(ComparisonPath.B)
        val loudest = loudestIn(heardWhenBuiltUp())
        model.sweepTo(loudest)
        model.submit()

        assertEquals(loudest, state.sweep!!.targetHz!!, 0.0)
        assertTrue(state.sweep!!.correct)
        assertEquals(100.0, state.scorePercent, 0.0)
    }

    @Test
    fun `the notch stops the ringing, and it comes back when the notch is turned away`() = TestSession.use {
        start(RING_OUT)
        model.switchTo(ComparisonPath.B)
        val before = heardWhenBuiltUp()
        val ringing = loudestIn(before)

        model.sweepTo(ringing)
        val onIt = heardWhenBuiltUp()
        val range = state.sweep!!.range
        model.sweepTo(if (ringing < 1000.0) range.endInclusive else range.start)
        val after = heardWhenBuiltUp()

        val levels = listOf(before, onIt, after).map { levelAt(it, ringing) }
        assertTrue("$ringing Hz: $levels", levels[1] < levels[0] / 10 && levels[1] < levels[2] / 10)
    }

    @Test
    fun `nothing on the screen tells the answer before it is given`() = TestSession.use {
        start(RING_OUT)
        val sweep = state.sweep!!

        assertNull(sweep.targetHz)
        // The plot shows the listener's own notch and nothing else.
        assertEquals(1, state.curves.size)
        // It starts in the middle, wherever the ringing is.
        assertEquals(1000.0, sweep.valueHz, 1.0)

        // A tap on the plot is not an answer here.
        model.select(0)
        assertNull(state.selectedIndex)
    }

    @Test
    fun `sweeping plays the live system and stays within the range`() = TestSession.use {
        start(RING_OUT)
        assertEquals(ComparisonPath.A, state.activePath)

        model.sweepTo(50_000.0)

        assertEquals(ComparisonPath.B, state.activePath)
        assertEquals(state.sweep!!.range.endInclusive, state.sweep!!.valueHz, 0.0)
    }

    @Test
    fun `the answer ends the howl and each frequency can be heard by itself`() = TestSession.use {
        start(RING_OUT)
        // Until the ringing is at least two octaves away from my answer.
        do {
            if (state.revealAnswer) next()
            model.sweepTo(state.sweep!!.range.start)
            model.submit()
        } while (state.sweep!!.targetHz!! < 4 * state.sweep!!.valueHz)
        val mine = state.sweep!!.valueHz
        val target = state.sweep!!.targetHz!!

        assertFalse(state.isPlaying)
        assertEquals(0.0, rms(heardSecond()), 0.0)
        assertEquals(2, state.curves.size)

        model.switchTo(ComparisonPath.B)
        assertTrue(state.isPlaying)
        assertEquals(Audition.CORRECT, state.audition)
        val correct = heardWhenBuiltUp()

        model.auditionChosen()
        assertEquals(Audition.YOURS, state.audition)
        val yours = heardWhenBuiltUp()
        assertTrue(levelAt(correct, target) > 3 * levelAt(yours, target))
        assertTrue(levelAt(yours, mine) > 3 * levelAt(correct, mine))

        model.sweepTo(1000.0)
        assertEquals("the answer is given", mine, state.sweep!!.valueHz, 0.0)
    }

    @Test
    fun `the next question plays and starts over`() = TestSession.use {
        start(RING_OUT)
        model.sweepTo(200.0)
        model.submit()
        next()

        assertTrue(state.isPlaying)
        assertTrue(rms(heardSecond()) > 0.0)
        assertEquals(1000.0, state.sweep!!.valueHz, 1.0)
        assertNull(state.sweep!!.targetHz)
        assertFalse(state.clock!!.running)
    }

    @Test
    fun `the clock starts when the live system is first heard`() = TestSession.use(speed = 50) {
        start(RING_OUT)
        settle()
        assertEquals(Clock(limitSeconds = 45), state.clock)

        model.switchTo(ComparisonPath.B)
        assertTrue(state.clock!!.running)
        await { it.clock!!.secondsLeft == 42 }
        // Listening to the other side again does not stop it.
        model.switchTo(ComparisonPath.A)
        await { it.clock!!.secondsLeft == 40 }
    }

    @Test
    fun `out of time the notch counts where it stands`() = TestSession.use(speed = 500) {
        start(RING_OUT)
        model.sweepTo(130.0)
        await { it.revealAnswer }

        assertEquals(130.0, state.sweep!!.valueHz, 0.0)
        assertNotNull(state.sweep!!.targetHz)
        assertNull(state.clock)
        assertTrue("${state.feedback}", state.feedback!!.en.startsWith("The time is up, so your last setting counts. It was whistling at "))

        next()
        settle()
        assertFalse("the old clock ran on into the next question", state.revealAnswer)
    }

    @Test
    fun `the clock stands still while the app is out of sight`() = TestSession.use(speed = 50) {
        start(RING_OUT)
        model.sweepTo(130.0)
        await { it.clock!!.secondsLeft == 43 }

        model.leaveScreen()
        settle()
        assertTrue(state.clock!!.secondsLeft >= 42)

        model.returnToScreen()
        await { it.clock!!.secondsLeft == 40 }
    }

    @Test
    fun `an ended session has no clock left to answer it`() = TestSession.use(speed = 500) {
        start(RING_OUT)
        model.sweepTo(130.0)
        model.stop()
        settle()

        assertFalse(state.revealAnswer)
        assertEquals(1, recorded.size)
    }

    /** A howl takes a while to grow, longest at the ends of the range. */
    private fun TestSession.heardWhenBuiltUp(): FloatArray {
        repeat(4) { heardSecond() }
        return heardSecond()
    }

    private fun TestSession.loudestIn(heard: FloatArray): Double =
        ThirdOctave.centresIn(state.sweep!!.range).maxBy { levelAt(heard, it) }

    /** How loud it is around one frequency. The howl wavers a little, as a real one does. */
    private fun levelAt(samples: FloatArray, hz: Double): Double =
        (-4..4).maxOf { step -> amplitude(samples, hz * (1 + step * 0.004)) }

    private fun amplitude(samples: FloatArray, hz: Double): Double {
        var re = 0.0
        var im = 0.0
        for (i in samples.indices) {
            val angle = 2 * PI * hz * i / samples.size
            re += samples[i] * cos(angle)
            im += samples[i] * sin(angle)
        }
        return hypot(re, im) / samples.size
    }

    private companion object {
        const val RING_OUT = "live-feedback-notch"
    }
}
