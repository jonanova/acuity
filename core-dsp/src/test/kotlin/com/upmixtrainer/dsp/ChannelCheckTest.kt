package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelCheckTest {

    private val sampleRate = 48_000

    private fun channelRms(loop: LoopBuffer, channel: Int, frames: Int = 16_384): Double {
        val buffer = FloatArray(frames * 2)
        loop.read(buffer, frames)
        var sum = 0.0
        for (frame in 0 until frames) {
            val v = buffer[frame * 2 + channel].toDouble()
            sum += v * v
        }
        return linearToDecibels(kotlin.math.sqrt(sum / frames))
    }

    @Test
    fun `left only puts signal in the left channel alone`() {
        val loop = ChannelCheckSignal.build(ChannelCheck.LEFT_ONLY, sampleRate)
        assertTrue("left should carry signal", channelRms(loop, 0) > -40.0)
        loop.reset()
        assertTrue("right should be silent", channelRms(loop, 1) < -100.0)
    }

    @Test
    fun `right only puts signal in the right channel alone`() {
        val loop = ChannelCheckSignal.build(ChannelCheck.RIGHT_ONLY, sampleRate)
        assertTrue("right should carry signal", channelRms(loop, 1) > -40.0)
        loop.reset()
        assertTrue("left should be silent", channelRms(loop, 0) < -100.0)
    }

    @Test
    fun `mono is identical in both channels`() {
        val loop = ChannelCheckSignal.build(ChannelCheck.MONO, sampleRate)
        val frames = 8192
        val buffer = FloatArray(frames * 2)
        loop.read(buffer, frames)
        for (frame in 0 until frames) {
            assertEquals(buffer[frame * 2], buffer[frame * 2 + 1], 1e-9f)
        }
    }

    @Test
    fun `out of phase survives a stereo path but cancels when summed`() {
        // This is the whole point of the signal: it must be clearly audible on
        // a correct stereo path and vanish on a summed one.
        val loop = ChannelCheckSignal.build(ChannelCheck.OUT_OF_PHASE, sampleRate)
        val frames = 16_384
        val buffer = FloatArray(frames * 2)
        loop.read(buffer, frames)

        assertTrue(
            "out-of-phase noise should be at full level per channel",
            Loudness.rmsDbfs(buffer, frames) > -40.0,
        )
        assertTrue(
            "summing to mono should cancel it almost completely",
            ChannelCheckSignal.monoSumLevelDb(buffer, frames) < -60.0,
        )
    }

    @Test
    fun `mono signal is unaffected by summing`() {
        val loop = ChannelCheckSignal.build(ChannelCheck.MONO, sampleRate)
        val frames = 16_384
        val buffer = FloatArray(frames * 2)
        loop.read(buffer, frames)
        assertEquals(
            "a mono signal must lose nothing when summed",
            0.0,
            ChannelCheckSignal.monoSumLevelDb(buffer, frames),
            0.1,
        )
    }

    @Test
    fun `a panned signal loses its level difference when summed`() {
        // Explains the reported symptom: an interface that sums to mono shows a
        // level difference on its playback meters but not at the speakers.
        val frames = 16_384
        val samples = PinkNoise.stereoBuffer(frames, leftSeed = 5, rightSeed = 5)
        val panned = samples.copyOf()
        InterchannelLevelEffect(12.0).apply { prepare(sampleRate) }.process(panned, frames)

        fun channelDb(buffer: FloatArray, channel: Int): Double {
            var sum = 0.0
            for (frame in 0 until frames) {
                val v = buffer[frame * 2 + channel].toDouble()
                sum += v * v
            }
            return linearToDecibels(kotlin.math.sqrt(sum / frames))
        }

        val difference = channelDb(panned, 1) - channelDb(panned, 0)
        assertEquals("the stream itself carries the pan", 12.0, difference, 0.2)

        // After summing there is only one channel, so no difference remains.
        val summed = FloatArray(frames * 2)
        for (frame in 0 until frames) {
            val mono = (panned[frame * 2] + panned[frame * 2 + 1]) / 2f
            summed[frame * 2] = mono
            summed[frame * 2 + 1] = mono
        }
        assertEquals(
            "a summed output shows no level difference at all",
            0.0,
            channelDb(summed, 1) - channelDb(summed, 0),
            1e-6,
        )
    }

    @Test
    fun `check signals are normalised to a safe level`() {
        for (check in ChannelCheck.entries) {
            val loop = ChannelCheckSignal.build(check, sampleRate)
            val frames = 8192
            val buffer = FloatArray(frames * 2)
            loop.read(buffer, frames)
            val peak = Loudness.peakDbfs(buffer, frames)
            assertTrue("${check.label.en} peaked at $peak dBFS", peak <= 0.0)
        }
    }

    @Test
    fun `every check states what the listener should expect`() {
        for (check in ChannelCheck.entries) {
            assertTrue(check.label.isNotEmpty())
            assertTrue(check.expectation.en.length > 30)
        }
    }
}
