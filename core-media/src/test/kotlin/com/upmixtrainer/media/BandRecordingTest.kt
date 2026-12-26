package com.upmixtrainer.media

import com.upmixtrainer.dsp.Biquad
import com.upmixtrainer.dsp.BiquadCoefficients
import com.upmixtrainer.dsp.BiquadDesign
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.StemMixSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.IEEErem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class BandRecordingTest {
    private val passages = BandPassage.values().associateWith { BandRecording.load(it) }

    /** These three were recorded to a click. */
    private val beatsPerMinute = mapOf(BandSong.EXTRAORDINARY to 125, BandSong.AN_EVENING_TO_MYSELF to 115, BandSong.LET_THE_LIGHT_IN to 130)

    @Test fun `every passage has the channels it promises, all equally long`() {
        for ((passage, stems) in passages) {
            assertEquals(passage.channels.map { it.name }, stems.map { it.name })
            assertEquals("$passage", 1, stems.flatMap { listOf(it.samples.size, it.right.size) }.distinct().size)
            assertTrue("$passage has no singer", stems.any { it.name == "Lead vocal" })
        }
    }

    @Test fun `only the files in use are bundled`() {
        val used = BandPassage.values().flatMap { p -> p.channels.map { "${p.song.folder}/${p.file}-${it.file}.wav" } }
        val folder = File(BandRecording::class.java.getResource("/multitrack/mix-tape/verse-kick.wav")!!.toURI()).parentFile.parentFile
        assertEquals(used.sorted(), folder.walk().filter { it.isFile && !it.isHidden }.map { it.relativeTo(folder).invariantSeparatorsPath }.sorted().toList())
    }

    @Test fun `every channel plays in most of every passage`() {
        for ((passage, stems) in passages) for (stem in stems) {
            val second = BandRecording.SAMPLE_RATE
            val levels = (0 until stem.samples.size / second).map { s ->
                val both = FloatArray(second * 2) { (if (it % 2 == 0) stem.samples else stem.right)[s * second + it / 2] }
                Loudness.rmsDbfs(both, second)
            }
            val playing = levels.count { it > -46 } / levels.size.toDouble()
            assertTrue("${stem.name} plays in ${(playing * 100).toInt()} % of $passage", playing >= 0.6)
        }
    }

    @Test fun `the loop closes without a click`() {
        for ((passage, stems) in passages) for (stem in stems) {
            // A click is a kink: the wave does not go on where it was heading.
            val size = stem.samples.size
            fun kink(x: FloatArray, i: Int) = abs(x[(i + 1) % size] - 2 * x[i] + x[(i + size - 1) % size])
            fun kink(i: Int) = max(kink(stem.samples, i), kink(stem.right, i))
            val usual = (1 until size - 1).maxOf { kink(it) }
            val seam = max(kink(size - 1), kink(0))
            assertTrue("${stem.name} in $passage has a kink of $seam, elsewhere of $usual at most", seam < usual / 2)
        }
    }

    @Test fun `the levels add up to the whole mix`() {
        // Each file is at one level, so the shares of the channels have to make up all of it.
        for (song in BandSong.values()) {
            val power = song.channels.sumOf { Math.pow(10.0, it.levelDb / 10) }
            assertEquals(song.title, 1.0, power, 0.05)
            val levels = song.channels.associate { channel ->
                val files = passages.filterKeys { it.song == song }.values.mapNotNull { stems -> stems.find { it.name == channel.name } }
                val average = files.map { s -> s.samples.indices.sumOf { (s.samples[it] * s.samples[it] + s.right[it] * s.right[it]).toDouble() } / 2 / s.samples.size }.average()
                channel.name to 10 * log10(average)
            }
            assertTrue("${song.title}: $levels", levels.values.max() - levels.values.min() < 1.0)
        }
    }

    @Test fun `every loop is eight bars long, so that the beat goes on`() {
        for ((passage, stems) in passages) {
            val bpm = beatsPerMinute[passage.song] ?: continue
            assertEquals("$passage", 32 * 60.0 / bpm * BandRecording.SAMPLE_RATE, stems.first().samples.size.toDouble(), 1.0)
        }
    }

    @Test fun `no two draws in a row are from the same song`() {
        val random = Random(1)
        val drawn = List(200) { BandPassage.draw(random) }
        assertTrue(drawn.zipWithNext().none { (a, b) -> a.song == b.song })
        assertEquals(BandPassage.values().toSet(), drawn.toSet())
    }

    @Test fun `every channel sounds like what its fader says`() {
        for ((passage, stems) in passages) for (stem in stems) {
            val sound = Character(stem)
            val fits = when (stem.name) {
                "Kick" -> sound.deepDb > -6 && sound.hitsDb > 20
                "Snare" -> sound.deepDb < -9 && sound.hitsDb > 14
                "Bass" -> sound.deepDb > -6 && sound.hitsDb < 8
                "Lead vocal", "Backing vocals" -> sound.deepDb < -18 && sound.brightDb > -21 && sound.hitsDb < 14
                "Cymbals", "Percussion" -> sound.brightDb > -18 && sound.hitsDb > 8
                else -> sound.deepDb < -6 && sound.brightDb < -21 && sound.hitsDb < 8
            }
            assertTrue("${stem.name} in $passage: $sound", fits)
        }
    }

    @Test fun `the drums of a passage are in time with each other`() {
        for ((passage, stems) in passages) {
            val bpm = beatsPerMinute[passage.song] ?: continue
            val drums = stems.filter { it.name in setOf("Kick", "Snare", "Cymbals", "Percussion") }
            val sixteenth = 60_000.0 / bpm / 4
            val kick = hitTimeMs(drums.first(), sixteenth)
            for (drum in drums) {
                val apart = (hitTimeMs(drum, sixteenth) - kick).IEEErem(sixteenth)
                assertTrue("${drum.name} in $passage is %.0f ms off the kick".format(apart), abs(apart) < 20)
            }
        }
    }

    /** How deep, bright and percussive a channel is, in dB. */
    private class Character(stem: StemMixSource.Stem) {
        private val mono = DoubleArray(stem.samples.size) { (stem.samples[it] + stem.right[it]) / 2.0 }

        /** The share of its energy below 120 Hz. */
        val deepDb = shareDb(BiquadDesign.lowpass(120.0, BandRecording.SAMPLE_RATE))

        /** The share above 5 kHz. */
        val brightDb = shareDb(BiquadDesign.highpass(5_000.0, BandRecording.SAMPLE_RATE))

        /** How far the hits stand out from what is between them. */
        val hitsDb = blocks(mono).sorted().let { 10 * log10(it[it.size * 95 / 100] / max(it[it.size / 2], 1e-9)) }

        private fun shareDb(filter: BiquadCoefficients): Double {
            val twice = listOf(Biquad(filter), Biquad(filter))
            val part = mono.sumOf { x -> twice.fold(x) { y, f -> f.process(y) }.let { it * it } }
            return 10 * log10(part / mono.sumOf { it * it })
        }

        override fun toString() = "deep %.0f, bright %.0f, hits %.0f dB".format(deepDb, brightDb, hitsDb)
    }

    /** Where in a [grid] of so many milliseconds the hits of a drum fall, on average. */
    private fun hitTimeMs(stem: StemMixSource.Stem, grid: Double): Double {
        val step = 5
        val loudness = blocks(DoubleArray(stem.samples.size) { (stem.samples[it] + stem.right[it]) / 2.0 }, step).map { sqrt(it) }
        var x = 0.0
        var y = 0.0
        for (i in 1 until loudness.size) {
            val rise = max(0.0, loudness[i] - loudness[i - 1])
            x += rise * cos(2 * PI * i * step / grid)
            y += rise * sin(2 * PI * i * step / grid)
        }
        return atan2(y, x) / (2 * PI) * grid
    }

    @Test fun `faders and mix are at the recording's sample rate`() {
        val source = StemMixSource(passages.getValue(BandPassage.MIX_TAPE_VERSE), BandRecording.SAMPLE_RATE)
        assertEquals(12.9, source.loopFrames / BandRecording.SAMPLE_RATE.toDouble(), 0.1)
    }

    private companion object {
        /** The energy of every [ms] milliseconds. */
        fun blocks(mono: DoubleArray, ms: Int = 10): List<Double> {
            val size = BandRecording.SAMPLE_RATE * ms / 1000
            return (0 until mono.size / size).map { b -> (b * size until (b + 1) * size).sumOf { mono[it] * mono[it] } }
        }
    }
}
