package com.upmixtrainer.media

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.StemMixSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.random.Random

class BandRecordingTest {
    private val passages = BandPassage.values().associateWith { BandRecording.load(it) }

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
        // These three were recorded to a click.
        val beatsPerMinute = mapOf(BandSong.EXTRAORDINARY to 125, BandSong.AN_EVENING_TO_MYSELF to 115, BandSong.LET_THE_LIGHT_IN to 130)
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

    @Test fun `faders and mix are at the recording's sample rate`() {
        val source = StemMixSource(passages.getValue(BandPassage.MIX_TAPE_VERSE), BandRecording.SAMPLE_RATE)
        assertEquals(12.9, source.loopFrames / BandRecording.SAMPLE_RATE.toDouble(), 0.1)
    }
}
