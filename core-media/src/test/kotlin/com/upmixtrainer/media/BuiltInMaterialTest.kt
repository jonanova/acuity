package com.upmixtrainer.media

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialPreference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The built-in set has to be good enough to train on, because for a new user it
 * is the only material there is.
 */
class BuiltInMaterialTest {

    private val provider = BuiltInSignalProvider(durationSeconds = 6)
    private val sampleRate = 48_000

    @Test
    fun `the fallback pool is the seven recordings and stereo pink noise`() {
        val pool = BuiltInSignalProvider.FALLBACK_POOL.map { it.externalId }
        val recordings =
            listOf("groove", "voice-guitar", "speech", "full-band", "full-band-2", "electronic", "dense-mix")
        assertEquals(recordings, RECORDINGS.map { it.externalId })
        assertEquals(recordings + BuiltInSignalProvider.PINK_NOISE_STEREO, pool)
    }

    @Test
    fun `the library ends with both kinds of pink noise`() {
        assertEquals(
            RECORDINGS.map { it.externalId } +
                listOf(BuiltInSignalProvider.PINK_NOISE_STEREO, BuiltInSignalProvider.PINK_NOISE_MONO),
            BuiltInSignalProvider.SIGNALS.map { it.externalId },
        )
    }

    @Test
    fun `every recording loads as it is described`() = runBlocking {
        for (recording in RECORDINGS) {
            val reference = BuiltInSignalProvider.SIGNALS.first { it.externalId == recording.externalId }
            // A different target rate: recordings keep their own.
            val material = provider.load(reference, 44_100)
            val metadata = material.metadata
            val wav = readWav(resource(recording.file).readBytes())
            val seconds = wav.samples.size / 2 / 48_000.0

            assertEquals(recording.title, 48_000, material.loop.sampleRate)
            assertEquals(recording.title, 48_000, metadata.sampleRate)
            assertEquals(recording.title, seconds, metadata.durationMs / 1000.0, 0.1)
            assertEquals(recording.title, seconds, reference.durationMs / 1000.0, 0.1)
            assertEquals(recording.title, recording.channels, metadata.channelCount)
            assertEquals(recording.title, recording.channels, wav.channels)
            assertEquals(recording.title, reference.title)
            assertEquals(recording.artist, reference.artist)
            assertEquals(recording.artist, metadata.artist)
            assertEquals(recording.sourceUrl, metadata.source)
            assertEquals("${recording.licence}, ${recording.licenceUrl}", metadata.licence)
            assertEquals(recording.kind, metadata.kind)
            assertEquals(recording.difficulty, metadata.difficulty)

            val frames = material.loop.loopFrames
            val block = FloatArray(frames * 2)
            material.loop.read(block, frames)
            assertTrue("${recording.title} produced non-finite audio", block.all { it.isFinite() })
            assertEquals(
                "${recording.title} is not at the common level",
                Loudness.DEFAULT_TARGET_DBFS_RMS,
                Loudness.rmsDbfs(block, frames),
                2.0,
            )

            val analysis = material.analysis!!
            assertTrue(analysis.bestStarts(MaterialPreference.BROADBAND).isNotEmpty())
            if (recording.channels == 1) {
                for (i in 0 until frames) assertEquals(block[i * 2], block[i * 2 + 1], 0f)
            } else {
                val stereo = analysis.segments.map { it.stereoRatio }.average()
                assertTrue("${recording.title} stereo ratio was only $stereo", stereo > 0.05)
            }
        }
    }

    @Test
    fun `speech is the only mono recording`() {
        assertEquals(listOf("speech"), RECORDINGS.filter { it.channels == 1 }.map { it.externalId })
    }

    @Test
    fun `every file in the list is bundled and nothing else is`() {
        val bundled = File(resource(RECORDINGS.first().file).toURI()).parentFile.list()!!
        assertEquals(RECORDINGS.map { it.file }.sorted(), bundled.sorted())
    }

    @Test
    fun `a missing recording is reported to the listener`() {
        val missing = RECORDINGS.first().copy(file = "nothing.wav")
        val error = runCatching { readRecording(missing) }.exceptionOrNull()
        assertTrue(error is UnsupportedMaterialException)
        assertTrue((error as UnsupportedMaterialException).userFacingMessage.contains(missing.title))
    }

    @Test
    fun `a damaged recording is reported to the listener`() {
        val recording = RECORDINGS.first()
        val whole = resource(recording.file).readBytes()
        val damaged = mapOf(
            "empty" to ByteArray(0),
            "not a WAV" to "not audio at all".toByteArray(),
            "cut off" to whole.copyOf(whole.size / 2),
        )
        for ((what, bytes) in damaged) {
            val error = runCatching { decodeRecording(recording, bytes) }.exceptionOrNull()
            assertTrue("$what: $error", error is UnsupportedMaterialException)
            assertEquals(
                what,
                "The built-in track \"${recording.title}\" is missing or damaged. " +
                    "Reinstalling the app should restore it.",
                (error as UnsupportedMaterialException).userFacingMessage,
            )
        }
    }

    private fun resource(file: String) =
        requireNotNull(javaClass.getResource("/recordings/$file")) { "$file is not bundled" }

    @Test
    fun `the library covers the material types the specification asks for`() = runBlocking {
        val kinds = provider.list().map { provider.load(it, sampleRate).metadata.kind }.toSet()
        for (required in listOf(
            MaterialKind.VOICE_AND_GUITAR,
            MaterialKind.FULL_BAND,
            MaterialKind.ELECTRONIC,
            MaterialKind.DENSE_MIX,
            MaterialKind.SPEECH,
            MaterialKind.PINK_NOISE,
        )) {
            assertTrue("missing $required", kinds.contains(required))
        }
    }

    @Test
    fun `every item decodes to normalised audio`() = runBlocking {
        for (reference in provider.list()) {
            val material = provider.load(reference, sampleRate)
            // Measured over the whole item: material with a plucked envelope is
            // much louder in its first fraction of a second than on average,
            // so a short window would measure the attack rather than the level.
            val frames = material.loop.loopFrames
            val block = FloatArray(frames * 2)
            material.loop.read(block, frames)

            assertTrue("${reference.title} produced no audio", frames > 1000)
            assertTrue("${reference.title} produced non-finite audio", block.all { it.isFinite() })
            assertEquals(
                "${reference.title} is not at the common level",
                Loudness.DEFAULT_TARGET_DBFS_RMS,
                Loudness.rmsDbfs(block, frames),
                2.0,
            )
        }
    }

    @Test
    fun `every item is analysed so questions can start where the effect is audible`() = runBlocking {
        for (reference in provider.list()) {
            val material = provider.load(reference, sampleRate)
            assertNotNull("${reference.title} has no analysis", material.analysis)
            assertTrue(
                "${reference.title} offers no usable start point",
                material.analysis!!.bestStarts(MaterialPreference.BROADBAND).isNotEmpty(),
            )
        }
    }

    @Test
    fun `the dense mix is harder material than voice and guitar`() = runBlocking {
        val sparse = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.VOICE_AND_GUITAR },
            sampleRate,
        )
        val dense = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.DENSE_MIX },
            sampleRate,
        )
        assertEquals(MaterialDifficulty.EASY, sparse.metadata.difficulty)
        assertEquals(MaterialDifficulty.HARD, dense.metadata.difficulty)
    }

    @Test
    fun `the dense mix has energy across the spectrum`() = runBlocking {
        // Filter exercises need broadband material; a fallback that was all
        // bass would make half the answers inaudible.
        val dense = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.DENSE_MIX },
            sampleRate,
        )
        val spread = dense.analysis!!.segments.map { it.spectralSpread }.average()
        assertTrue("dense mix spectral spread was only $spread", spread > 0.55)
    }

    @Test
    fun `speech puts its energy in the voice band`() = runBlocking {
        val speech = provider.load(
            BuiltInSignalProvider.SIGNALS.first { it.externalId == BuiltInSignalProvider.SPEECH },
            sampleRate,
        )
        val block = FloatArray(16_384 * 2)
        // The reading opens with a pause, so measure where a question would start.
        speech.loop.seek(speech.analysis!!.bestStarts(MaterialPreference.BROADBAND).first())
        speech.loop.read(block, 16_384)

        fun bandLevel(low: Double, high: Double): Double {
            val slice = block.copyOf()
            val band = com.upmixtrainer.dsp.EffectChain(
                listOf(
                    com.upmixtrainer.dsp.CascadedFilterEffect(
                        com.upmixtrainer.dsp.FilterKind.HIGHPASS, low,
                        com.upmixtrainer.dsp.FilterSlope.SLOPE_48,
                    ),
                    com.upmixtrainer.dsp.CascadedFilterEffect(
                        com.upmixtrainer.dsp.FilterKind.LOWPASS, high,
                        com.upmixtrainer.dsp.FilterSlope.SLOPE_48,
                    ),
                ),
            )
            band.prepare(sampleRate)
            band.process(slice, 16_384)
            return Loudness.rmsDbfs(slice, 16_384)
        }

        val voice = bandLevel(300.0, 3000.0)
        val veryHigh = bandLevel(10_000.0, 16_000.0)
        assertTrue("voice band $voice should dominate the top $veryHigh", voice > veryHigh + 12.0)
    }

    @Test
    fun `noise questions keep the passages with pauses in speech and in voice with guitar`() = runBlocking {
        for (id in listOf(BuiltInSignalProvider.SPEECH, BuiltInSignalProvider.VOICE_AND_GUITAR)) {
            val material = provider.load(BuiltInSignalProvider.SIGNALS.first { it.externalId == id }, sampleRate)
            val segments = material.analysis!!.segments
            val starts = material.analysis!!.bestStarts(MaterialPreference.QUIET_MOMENTS)
            val chosen = segments.filter { it.startFrame in starts }.map { it.quietness }
            val average = segments.map { it.quietness }.average()
            assertTrue("$id: $chosen, average $average", chosen.all { it > average })
        }
    }

    @Test
    fun `every recording is credited and licensed for redistribution`() {
        val allowed = setOf("CC0 1.0", "Public domain", "CC BY 4.0")
        for (recording in RECORDINGS) {
            assertTrue("${recording.title} has no artist", recording.artist.isNotBlank())
            assertTrue("${recording.title} has no source", recording.sourceUrl.startsWith("https://"))
            assertTrue("${recording.title} has no licence link", recording.licenceUrl.startsWith("https://"))
            assertTrue("${recording.title}: ${recording.licence}", recording.licence in allowed)
        }
    }

    @Test
    fun `every generated item is free of third-party rights`() = runBlocking {
        val recorded = RECORDINGS.map { it.externalId }.toSet()
        for (reference in provider.list().filter { it.externalId !in recorded }) {
            val licence = provider.load(reference, sampleRate).metadata.licence
            assertTrue(
                "${reference.title} should be free of third-party rights",
                licence.contains("no third-party rights"),
            )
        }
    }
}
