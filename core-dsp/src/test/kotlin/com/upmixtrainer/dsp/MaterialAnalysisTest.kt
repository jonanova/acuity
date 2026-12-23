package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * The analyser exists to stop questions landing on passages where the effect
 * cannot be heard, so the tests build material with known good and bad regions
 * and check the ranking puts the good ones first.
 */
class MaterialAnalysisTest {

    private val sampleRate = 48_000

    /** Steady sine: loud, but no transients at all. */
    private fun sustained(frames: Int, frequencyHz: Double = 220.0, amplitude: Double = 0.3) =
        FloatArray(frames * 2) { i ->
            (amplitude * sin(2.0 * PI * frequencyHz * (i / 2) / sampleRate)).toFloat()
        }

    /** Sharp hits with decays: exactly what a compressor needs. */
    private fun percussive(frames: Int, hitsPerSecond: Int = 4): FloatArray {
        val random = Random(4)
        val period = sampleRate / hitsPerSecond
        return FloatArray(frames * 2) { i ->
            val frame = i / 2
            val sinceHit = frame % period
            val envelope = Math.exp(-sinceHit / (sampleRate * 0.04))
            ((random.nextDouble() * 2 - 1) * envelope * 0.8).toFloat()
        }
    }

    private fun silence(frames: Int) = FloatArray(frames * 2)

    private fun concat(vararg parts: FloatArray): FloatArray {
        val out = FloatArray(parts.sumOf { it.size })
        var offset = 0
        for (part in parts) {
            System.arraycopy(part, 0, out, offset, part.size)
            offset += part.size
        }
        return out
    }

    @Test
    fun `percussive material measures a higher crest factor than a steady tone`() {
        val frames = sampleRate * 8
        val tone = MaterialAnalysis.analyse(sustained(frames), sampleRate)
        val hits = MaterialAnalysis.analyse(percussive(frames), sampleRate)

        val toneCrest = tone.segments.map { it.crestFactorDb }.average()
        val hitCrest = hits.segments.map { it.crestFactorDb }.average()

        assertTrue(
            "percussive crest $hitCrest should exceed sustained crest $toneCrest",
            hitCrest > toneCrest + 4.0,
        )
    }

    @Test
    fun `a dynamics exercise is steered away from sustained passages`() {
        // Eight seconds of steady tone, then eight of hits.
        val half = sampleRate * 8
        val samples = concat(sustained(half), percussive(half))
        val analysis = MaterialAnalysis.analyse(samples, sampleRate)

        val starts = analysis.bestStarts(MaterialPreference.TRANSIENT_RICH)
        assertTrue("no usable start points found", starts.isNotEmpty())

        // Every recommended start should be in the percussive second half.
        for (start in starts) {
            assertTrue(
                "start $start is in the sustained half (boundary $half)",
                start >= half - analysis.segmentFrames,
            )
        }
    }

    @Test
    fun `silence is never recommended for anything`() {
        val part = sampleRate * 6
        val samples = concat(silence(part), percussive(part), silence(part))
        val analysis = MaterialAnalysis.analyse(samples, sampleRate)

        for (preference in MaterialPreference.entries) {
            for (start in analysis.bestStarts(preference)) {
                val segment = analysis.segments.first { it.startFrame == start }
                assertTrue(
                    "$preference recommended a silent segment at $start",
                    !segment.isSilent,
                )
            }
        }
    }

    /** Pink noise at [levelDbfs], without a gap in it. */
    private fun dense(seconds: Int, levelDbfs: Double = -20.0): FloatArray =
        PinkNoise.stereoBuffer(sampleRate * seconds, leftSeed = 1, rightSeed = 2)
            .also { Loudness.normaliseInPlace(it, targetDbfsRms = levelDbfs) }

    /** The same, silent for the last three tenths of every second. */
    private fun withPauses(seconds: Int): FloatArray = dense(seconds).also { samples ->
        for (i in samples.indices) if (i / 2 % sampleRate > sampleRate * 7 / 10) samples[i] = 0f
    }

    @Test
    fun `a noise exercise starts where the programme pauses`() {
        val half = sampleRate * 16
        for (pausesFirst in listOf(true, false)) {
            val samples =
                if (pausesFirst) concat(withPauses(16), dense(16)) else concat(dense(16), withPauses(16))
            val starts = MaterialAnalysis.analyse(samples, sampleRate)
                .bestStarts(MaterialPreference.QUIET_MOMENTS)

            assertTrue("no usable start points found", starts.isNotEmpty())
            for (start in starts) {
                assertEquals("start $start, boundary $half", pausesFirst, start < half)
            }
        }
    }

    @Test
    fun `without a pause a noise exercise starts in a quieter passage, not in the fullest`() {
        val samples = concat(dense(16, levelDbfs = -17.0), dense(16, levelDbfs = -27.0))
        val starts = MaterialAnalysis.analyse(samples, sampleRate).bestStarts(MaterialPreference.QUIET_MOMENTS)
        for (start in starts) assertTrue("start $start is in the loud half", start >= sampleRate * 16)
    }

    @Test
    fun `a noise exercise still needs a programme that can be heard`() {
        val samples = concat(dense(16), dense(16, levelDbfs = -44.0))
        val starts = MaterialAnalysis.analyse(samples, sampleRate).bestStarts(MaterialPreference.QUIET_MOMENTS)
        for (start in starts) assertTrue("start $start is all but silent", start < sampleRate * 16)
    }

    @Test
    fun `a noise exercise does not start in the silence around a song`() {
        // Silence before and after the song, in seconds.
        for ((before, after) in listOf(2.0 to 0.0, 3.8 to 0.0, 5.0 to 5.0)) {
            val samples = concat(
                silence((before * sampleRate).toInt()),
                dense(40),
                silence((after * sampleRate).toInt()),
            )
            val analysis = MaterialAnalysis.analyse(samples, sampleRate)
            for (start in analysis.bestStarts(MaterialPreference.QUIET_MOMENTS)) {
                val silent = (start until start + analysis.segmentFrames).count { samples[it * 2] == 0f }
                assertTrue(
                    "with $before s before and $after s after, start $start is silent for $silent frames",
                    silent < analysis.segmentFrames / 2,
                )
            }
        }
    }

    @Test
    fun `silence scores zero for every exercise`() {
        val silent = MaterialAnalysis.analyse(silence(sampleRate * 4), sampleRate).segments.single()
        for (preference in MaterialPreference.entries) {
            assertEquals("$preference", 0.0, silent.scoreFor(preference), 0.0)
        }
    }

    @Test
    fun `broadband material scores higher spectral spread than a bass tone`() {
        val frames = sampleRate * 6
        val bass = MaterialAnalysis.analyse(sustained(frames, frequencyHz = 60.0), sampleRate)
        val noise = MaterialAnalysis.analyse(
            PinkNoise.stereoBuffer(frames, leftSeed = 1, rightSeed = 2),
            sampleRate,
        )

        val bassSpread = bass.segments.map { it.spectralSpread }.average()
        val noiseSpread = noise.segments.map { it.spectralSpread }.average()

        assertTrue(
            "pink noise spread $noiseSpread should exceed bass tone spread $bassSpread",
            noiseSpread > bassSpread + 0.2,
        )
    }

    @Test
    fun `mono material is not recommended for spatial exercises`() {
        val frames = sampleRate * 6
        val mono = PinkNoise.stereoBuffer(frames, leftSeed = 5, rightSeed = 5)
        val analysis = MaterialAnalysis.analyse(mono, sampleRate)

        val stereoScores = analysis.segments.map { it.scoreFor(MaterialPreference.STEREO_RICH) }
        val anyScores = analysis.segments.map { it.scoreFor(MaterialPreference.ANY) }

        assertTrue(
            "mono material should score poorly for a spatial exercise",
            stereoScores.average() < anyScores.average(),
        )
    }

    @Test
    fun `decorrelated material scores well for spatial exercises`() {
        val frames = sampleRate * 6
        val wide = PinkNoise.stereoBuffer(frames, leftSeed = 1, rightSeed = 2)
        val analysis = MaterialAnalysis.analyse(wide, sampleRate)
        assertTrue(
            analysis.segments.map { it.stereoRatio }.average() > 0.5,
        )
    }

    @Test
    fun `the shortlist keeps several options so passages still vary`() {
        // Always returning the single best segment would mean every question
        // used the same passage, which is the memorisation problem the random
        // offset exists to prevent.
        val frames = sampleRate * 60
        val analysis = MaterialAnalysis.analyse(percussive(frames), sampleRate)
        val starts = analysis.bestStarts(MaterialPreference.TRANSIENT_RICH)

        assertTrue("shortlist of ${starts.size} is too small to vary", starts.size >= 4)
        assertEquals("shortlist should be unique", starts.size, starts.distinct().size)
    }

    @Test
    fun `material shorter than one segment still yields a start point`() {
        val analysis = MaterialAnalysis.analyse(percussive(sampleRate / 2), sampleRate)
        assertEquals(1, analysis.segments.size)
        assertTrue(analysis.bestStarts(MaterialPreference.TRANSIENT_RICH).isNotEmpty())
    }

    @Test
    fun `entirely silent material still returns something rather than nothing`() {
        // The caller must always get a usable start frame; refusing to answer
        // would strand the session.
        val analysis = MaterialAnalysis.analyse(silence(sampleRate * 8), sampleRate)
        assertTrue(analysis.bestStarts(MaterialPreference.TRANSIENT_RICH).isNotEmpty())
    }
}

class RenderCorePauseTest {

    private val sampleRate = 48_000
    private val blockFrames = 512

    private fun core(): Pair<RenderCore, FloatArray> {
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        val samples = PinkNoise.stereoBuffer(sampleRate)
        Loudness.normaliseInPlace(samples)
        core.setSource(LoopBuffer(samples, sampleRate, crossfadeMs = 0.0))
        return core to FloatArray(blockFrames * 2)
    }

    @Test
    fun `pausing silences the output`() {
        val (core, out) = core()
        repeat(4) { core.render(out, blockFrames) }
        assertTrue("should be playing", Loudness.rmsDbfs(out) > -60.0)

        core.isPaused = true
        // Allow the fade to complete.
        repeat(6) { core.render(out, blockFrames) }
        assertTrue("should be silent when paused", Loudness.rmsDbfs(out) < -100.0)
    }

    @Test
    fun `pausing holds the playback position`() {
        // A pause that lost the position would effectively restart the
        // question, which is the whole reason for having one.
        val frames = sampleRate
        val ramp = FloatArray(frames * 2) { (it / 2).toFloat() / frames }
        val core = RenderCore(blockFrames)
        core.prepare(sampleRate)
        val loop = LoopBuffer(ramp, sampleRate, crossfadeMs = 0.0)
        core.setSource(loop)
        val out = FloatArray(blockFrames * 2)

        repeat(4) { core.render(out, blockFrames) }
        val positionBefore = loop.position

        core.isPaused = true
        repeat(20) { core.render(out, blockFrames) }
        val positionAfterFade = loop.position

        // The fade consumes a little audio, but a long pause must not run on.
        repeat(40) { core.render(out, blockFrames) }
        assertEquals(
            "position drifted while paused",
            positionAfterFade,
            loop.position,
        )
        assertTrue("position should not have rewound", positionAfterFade >= positionBefore)
    }

    @Test
    fun `resuming returns to full level`() {
        val (core, out) = core()
        repeat(4) { core.render(out, blockFrames) }
        val playingRms = Loudness.rmsDbfs(out)

        core.isPaused = true
        repeat(6) { core.render(out, blockFrames) }

        core.isPaused = false
        repeat(8) { core.render(out, blockFrames) }
        assertEquals("level after resuming", playingRms, Loudness.rmsDbfs(out), 1.5)
    }

    @Test
    fun `pausing does not click`() {
        val (core, out) = core()
        repeat(6) { core.render(out, blockFrames) }

        var steadyState = 0.0
        for (i in 2 until blockFrames * 2) {
            steadyState = maxOf(steadyState, kotlin.math.abs(out[i] - out[i - 2]).toDouble())
        }

        core.isPaused = true
        var worst = 0.0
        repeat(4) {
            core.render(out, blockFrames)
            for (i in 2 until blockFrames * 2) {
                worst = maxOf(worst, kotlin.math.abs(out[i] - out[i - 2]).toDouble())
            }
        }
        assertTrue("pause step $worst exceeded steady state $steadyState", worst <= steadyState * 1.25)
    }
}
