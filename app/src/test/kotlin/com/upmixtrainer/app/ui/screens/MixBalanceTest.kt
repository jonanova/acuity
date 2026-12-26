package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.training.MixSetup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mix balance: a fader for each channel. */
class MixBalanceTest {

    @Test
    fun `a fader is heard at once`() = TestSession.use {
        start(MIX_BALANCE)
        assertEquals(channels.map { it.name }, state.faders!!.names)
        val before = rms(heardSecond())

        for (channel in 0..3) model.moveFader(channel, 0.0)

        assertEquals(List(4) { 0.0 }, state.faders!!.positions)
        assertTrue(rms(heardSecond()) < before / 10)
    }

    @Test
    fun `a balanced mix is the right answer at any loudness`() = TestSession.use {
        start(MIX_BALANCE)
        balance(louderByDb = 3.0)
        model.submit()

        assertEquals(100.0, state.scorePercent, 0.0)
        assertTrue(state.feedback!!, state.feedback!!.startsWith("Balanced"))
        for (out in state.faders!!.verdict!!.outByDb) assertEquals(0.0, out, 0.01)
    }

    @Test
    fun `a buried channel is named with how far it is out`() = TestSession.use {
        start(MIX_BALANCE)
        balance()
        model.moveFader(2, MixSetup.positionOf(channels[2].levelDb - 9))
        model.submit()

        assertEquals(0.0, state.scorePercent, 0.0)
        assertTrue(state.feedback!!, "Bass" in state.feedback!!)
        val verdict = state.faders!!.verdict!!
        assertEquals(-9.0, verdict.outByDb[2], 0.01)
        assertEquals(0, verdict.measuredAgainst)
    }

    @Test
    fun `a buried kick is named itself, not the channels measured against it`() = TestSession.use {
        start(MIX_BALANCE)
        balance()
        // The whole mix belongs up to 6 dB higher or lower, at random. This is
        // far enough out for the kick to be the wrong one in any case.
        model.moveFader(0, MixSetup.positionOf(channels[0].levelDb - 15))
        model.submit()

        assertEquals(0.0, state.scorePercent, 0.0)
        assertTrue(state.feedback!!, state.feedback!!.startsWith("Kick is furthest out"))
        assertTrue(state.feedback!!, "against the others" in state.feedback!!)
        val verdict = state.faders!!.verdict!!
        assertEquals(-15.0, verdict.outByDb[0], 0.01)
        for (channel in 1..3) assertEquals(0.0, verdict.outByDb[channel], 0.01)
        assertNull("no single channel is the measure", verdict.measuredAgainst)
    }

    @Test
    fun `nothing tells the balance before the answer`() = TestSession.use {
        start(MIX_BALANCE)
        assertNull(state.faders!!.verdict)
        for (channel in 0..3) model.moveFader(channel, 0.0)
        val mine = rms(heardSecond())

        model.switchTo(ComparisonPath.B)

        assertEquals(ComparisonPath.A, state.activePath)
        assertTrue(rms(heardSecond()) < 2 * mine)
    }

    @Test
    fun `after the answer my mix and the reference can be compared`() = TestSession.use {
        start(MIX_BALANCE)
        for (channel in 0..3) model.moveFader(channel, 0.0)
        model.submit()
        val mine = rms(heardSecond())

        model.switchTo(ComparisonPath.B)
        assertEquals(ComparisonPath.B, state.activePath)
        assertTrue(rms(heardSecond()) > 10 * mine)

        model.switchTo(ComparisonPath.A)
        assertEquals(ComparisonPath.A, state.activePath)
        assertTrue(rms(heardSecond()) < 2 * mine)

        model.moveFader(0, 80.0)
        assertEquals("the answer is given", 0.0, state.faders!!.positions[0], 0.0)
    }

    @Test
    fun `the band is named and there is all the time it needs`() = TestSession.use {
        start(MIX_BALANCE)
        assertNull(state.clock)
        assertNull(state.sweep)
        assertTrue(state.curves.isEmpty())
        assertNotNull(state.faders)
        // No track of the listener is playing.
        assertTrue(state.materialTitle, BandSong.values().any { state.materialTitle == "${it.title}, ${it.artist}" })
    }

    @Test
    fun `the next mix is a new one`() = TestSession.use {
        start(MIX_BALANCE)
        for (channel in 0..3) model.moveFader(channel, 0.0)
        model.submit()
        next()

        assertNull(state.faders!!.verdict)
        assertFalse(state.revealAnswer)
        assertTrue(state.faders!!.positions.any { it > 0.0 })
        assertTrue(rms(heardSecond()) > 0.0)
    }

    /** The four channels of the song on the screen. */
    private val TestSession.channels
        get() = BandSong.values().single { state.materialTitle.startsWith(it.title) }.channels.take(4)

    private fun TestSession.balance(louderByDb: Double = 0.0) {
        for ((channel, element) in channels.withIndex()) {
            model.moveFader(channel, MixSetup.positionOf(element.levelDb + louderByDb))
        }
    }

    private companion object {
        const val MIX_BALANCE = "live-mix-balance"
    }
}
