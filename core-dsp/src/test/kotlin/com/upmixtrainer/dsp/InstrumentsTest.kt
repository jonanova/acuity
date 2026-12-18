package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The synthesised band has to sound like instruments, not like filtered noise.
 *
 * The measurable difference is harmonic structure: a real note has energy at
 * multiples of its fundamental, and the upper harmonics die before the lower
 * ones. Band-limited noise has neither.
 */
class InstrumentsTest {

    private val sampleRate = 48_000

    private fun energyAt(signal: DoubleArray, frequencyHz: Double): Double {
        // Goertzel-style correlation: enough to compare harmonic content.
        var real = 0.0
        var imaginary = 0.0
        for (i in signal.indices) {
            val angle = 2.0 * Math.PI * frequencyHz * i / sampleRate
            real += signal[i] * kotlin.math.cos(angle)
            imaginary += signal[i] * kotlin.math.sin(angle)
        }
        return sqrt(real * real + imaginary * imaginary) / signal.size
    }

    private fun rms(signal: DoubleArray, from: Int, to: Int): Double {
        var sum = 0.0
        for (i in from until to) sum += signal[i] * signal[i]
        return sqrt(sum / (to - from))
    }

    @Test
    fun `a plucked note has a harmonic series`() {
        val note = Instruments.pluck(sampleRate, sampleRate, 220.0)
        val fundamental = energyAt(note, 220.0)

        for (harmonic in 2..5) {
            assertTrue(
                "no energy at harmonic $harmonic",
                energyAt(note, 220.0 * harmonic) > fundamental * 0.01,
            )
        }
        // Between harmonics there should be far less: that is what makes it a
        // note rather than a band of noise.
        assertTrue(
            "energy between harmonics is too high",
            energyAt(note, 330.0) < energyAt(note, 220.0) * 0.5,
        )
    }

    @Test
    fun `upper harmonics decay faster than the fundamental`() {
        // The detail that stops additive synthesis sounding like an organ.
        val note = Instruments.pluck(sampleRate * 2, sampleRate, 220.0)
        val early = note.copyOfRange(0, sampleRate / 4)
        val late = note.copyOfRange(sampleRate, sampleRate + sampleRate / 4)

        fun ratio(signal: DoubleArray) =
            energyAt(signal, 220.0 * 6) / energyAt(signal, 220.0).coerceAtLeast(1e-12)

        assertTrue(
            "the tone did not get darker as it decayed",
            ratio(late) < ratio(early),
        )
    }

    @Test
    fun `a kick sweeps down in pitch`() {
        val kick = Instruments.kick(sampleRate / 2, sampleRate, Random(1))
        val attack = kick.copyOfRange(0, 1200)
        val body = kick.copyOfRange(4000, 9000)

        assertTrue("the attack should be higher in pitch", energyAt(attack, 85.0) > energyAt(attack, 45.0))
        assertTrue("the body should settle low", energyAt(body, 48.0) > energyAt(body, 85.0))
    }

    @Test
    fun `a snare has both a tuned shell and noise`() {
        val snare = Instruments.snare(sampleRate / 2, sampleRate, Random(2))
        assertTrue("no shell tone", energyAt(snare, 185.0) > 1e-4)

        // Broadband content well above the shell: the wires.
        val high = listOf(3000.0, 5000.0, 7000.0).map { energyAt(snare, it) }
        assertTrue("no wire noise", high.all { it > 1e-6 })
    }

    @Test
    fun `a hi-hat is inharmonic`() {
        // Metal has no harmonic series; if it did it would sound like a bell
        // pitched to the track.
        val hat = Instruments.hiHat(sampleRate / 4, sampleRate, open = false)
        val base = energyAt(hat, 3200.0)
        assertTrue("no energy at the base partial", base > 1e-5)
        assertTrue(
            "a harmonic at twice the base should not dominate",
            energyAt(hat, 6400.0) < base * 2.0,
        )
    }

    @Test
    fun `a voice puts its energy in the formants`() {
        val voice = Instruments.voice(
            sampleRate, sampleRate, pitchHz = 196.0,
            formants = listOf(640.0, 1220.0, 2600.0), random = Random(3),
        )
        val atFormant = energyAt(voice, 640.0)
        val wellAbove = energyAt(voice, 9000.0)
        assertTrue("formant energy $atFormant should exceed $wellAbove", atFormant > wellAbove * 4)
    }

    @Test
    fun `the two singers are distinguishable`() {
        // Balancing two voices only trains anything if they are actually
        // different voices.
        val lead = Instruments.voice(
            sampleRate, sampleRate, 196.0, listOf(640.0, 1220.0, 2600.0), Random(4),
        )
        val harmony = Instruments.voice(
            sampleRate, sampleRate, 262.0, listOf(480.0, 1720.0, 2900.0), Random(5),
        )
        assertTrue("same pitch", abs(energyAt(lead, 196.0) - energyAt(harmony, 196.0)) > 1e-5)
        assertTrue(
            "the harmony should own its own formant",
            energyAt(harmony, 1720.0) > energyAt(lead, 1720.0),
        )
    }

    @Test
    fun `every voice produces finite audio`() {
        val random = Random(9)
        val voices = listOf(
            Instruments.kick(4800, sampleRate, random),
            Instruments.snare(4800, sampleRate, random),
            Instruments.tom(4800, sampleRate, 110.0),
            Instruments.hiHat(4800, sampleRate, false),
            Instruments.pluck(4800, sampleRate, 110.0),
            Instruments.sustained(4800, sampleRate, 330.0),
            Instruments.voice(4800, sampleRate, 196.0, listOf(640.0, 1220.0), random),
        )
        for (voice in voices) {
            assertTrue(voice.all { it.isFinite() && abs(it) < 50.0 })
            assertTrue("silent voice", rms(voice, 0, voice.size) > 1e-5)
        }
    }
}

/** Faders have to work, and have to be heard. */
class StemMixSourceTest {

    private val sampleRate = 48_000

    private fun source(): StemMixSource {
        val stems = MixBuilder.renderStems(
            MixElement.DEFAULT.take(4), sampleRate, seconds = 2, random = Random(1),
        )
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
        assertEquals(listOf("Kick", "Snare", "Bass", "Hi-hat"), source.channelNames())
        assertTrue(source.loopFrames > 0)

        val out = FloatArray(512 * 2)
        source.seek(source.loopFrames - 100)
        source.read(out, 512)
        assertTrue("reading across the loop point failed", out.all { it.isFinite() })
    }
}
