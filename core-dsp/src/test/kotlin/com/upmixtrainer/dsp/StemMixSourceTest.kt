package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Faders have to work, and have to be heard. */
class StemMixSourceTest {

    private val sampleRate = 48_000

    private fun source(): StemMixSource {
        val frames = 2 * sampleRate
        val random = Random(1)
        val stems = listOf("Kick" to 60.0, "Snare" to null, "Bass" to 110.0, "Cymbals" to null).map { (name, hz) ->
            val samples = FloatArray(frames) {
                if (hz == null) random.nextFloat() * 0.2f - 0.1f else (0.1 * sin(2 * PI * hz * it / sampleRate)).toFloat()
            }
            StemMixSource.Stem(name, samples, pan = 0.0, balancedLevelDb = -6.0)
        }
        return StemMixSource(stems, sampleRate)
    }

    private fun levelOf(source: StemMixSource, frames: Int = 8192): Double {
        val out = FloatArray(frames * 2)
        source.seek(0)
        source.read(out, frames)
        return Loudness.rmsDbfs(out, frames)
    }

    @Test
    fun `pulling a fader down makes the mix quieter`() {
        val source = source()
        val balanced = levelOf(source)

        source.setOffsetDb(0, -24.0)
        val buried = levelOf(source)

        assertTrue("burying a channel changed nothing: $balanced then $buried", buried < balanced - 0.5)
    }

    @Test
    fun `restoring the fader restores the mix`() {
        val source = source()
        val balanced = levelOf(source)

        source.setOffsetDb(2, -20.0)
        source.setOffsetDb(2, 0.0)

        assertEquals("the mix should be back where it started", balanced, levelOf(source), 0.01)
    }

    @Test
    fun `faders are independent`() {
        val source = source()
        source.setOffsetDb(1, -12.0)
        assertEquals(-12.0, source.offsetDb(1), 1e-9)
        assertEquals(0.0, source.offsetDb(0), 1e-9)
        assertEquals(0.0, source.offsetDb(3), 1e-9)
    }

    @Test
    fun `a fader change is heard immediately, without re-rendering`() {
        // The whole reason for mixing at playback: moving a fader has to take
        // effect on the next block, not after a re-render.
        val source = source()
        val out = FloatArray(1024 * 2)

        source.seek(0)
        source.read(out, 1024)
        val before = Loudness.rmsDbfs(out, 1024)

        source.setOffsetDb(0, -30.0)
        source.seek(0)
        source.read(out, 1024)
        val after = Loudness.rmsDbfs(out, 1024)

        assertTrue("no immediate change: $before then $after", after < before - 0.3)
    }

    @Test
    fun `the source loops and reports its channels`() {
        val source = source()
        assertEquals(listOf("Kick", "Snare", "Bass", "Cymbals"), source.channelNames())
        assertTrue(source.loopFrames > 0)

        val out = FloatArray(512 * 2)
        source.seek(source.loopFrames - 100)
        source.read(out, 512)
        assertTrue("reading across the loop point failed", out.all { it.isFinite() })
    }

    @Test
    fun `the master sets the balanced mix, wherever the faders are`() {
        val source = source()
        source.setOffsetDb(0, -30.0)
        source.setLoudness(-20.0)
        assertEquals("the faders moved", -30.0, source.offsetDb(0), 0.0)

        source.setOffsetDb(0, 0.0)
        val out = FloatArray(source.loopFrames * 2)
        source.read(out, source.loopFrames)
        assertEquals(-20.0, ProgrammeLoudness.lkfs(out, sampleRate), 0.1)
    }

    @Test
    fun `a stereo channel keeps its sides`() {
        val left = FloatArray(1000) { 0.5f }
        val source = StemMixSource(listOf(StemMixSource.Stem("Cymbals", left, 0.0, 0.0, FloatArray(1000))), sampleRate)
        val out = FloatArray(200)
        source.read(out, 100)
        assertTrue(out.filterIndexed { i, _ -> i % 2 == 0 }.all { it > 0.3f })
        assertTrue(out.filterIndexed { i, _ -> i % 2 == 1 }.all { it == 0f })
    }
}
