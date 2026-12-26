package com.upmixtrainer.media

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.StemMixSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.max

class BandRecordingTest {
    private val passages = BandPassage.values().associateWith { BandRecording.load(it) }

    @Test fun `every passage has the channels it promises, all equally long`() {
        for ((passage, stems) in passages) {
            assertEquals(passage.channelNames, stems.map { it.name })
            assertEquals("$passage", 1, stems.flatMap { listOf(it.samples.size, it.right.size) }.distinct().size)
            assertTrue("$passage has no singer", "Lead vocal" in passage.channelNames)
        }
    }

    @Test fun `only the files in use are bundled`() {
        val used = BandPassage.values().flatMap { p ->
            BandRecording.CHANNELS.filter { it.name in p.channelNames }.map { "${p.file}-${it.file}.wav" }
        }
        val folder = File(BandRecording::class.java.getResource("/multitrack/verse-kick.wav")!!.toURI()).parentFile
        assertEquals(used.sorted(), folder.list()!!.sorted())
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
            fun jump(a: Int, b: Int) = max(abs(stem.samples[a] - stem.samples[b]), abs(stem.right[a] - stem.right[b]))
            val usual = (1 until stem.samples.size).maxOf { jump(it - 1, it) }
            val seam = jump(stem.samples.size - 1, 0)
            assertTrue("${stem.name} in $passage jumps by $seam, elsewhere by $usual at most", seam < usual / 2)
        }
    }

    @Test fun `the levels add up to the whole mix`() {
        // Each file is at one level, so the shares of the channels have to make up all of it.
        val power = BandRecording.CHANNELS.sumOf { Math.pow(10.0, it.levelDb / 10) }
        assertEquals(1.0, power, 0.05)
    }

    @Test fun `faders and mix are at the recording's sample rate`() {
        val source = StemMixSource(passages.getValue(BandPassage.VERSE), BandRecording.SAMPLE_RATE)
        assertEquals(12.9, source.loopFrames / BandRecording.SAMPLE_RATE.toDouble(), 0.1)
    }
}
