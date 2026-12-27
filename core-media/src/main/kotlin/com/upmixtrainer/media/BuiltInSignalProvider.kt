package com.upmixtrainer.media

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialAnalysis
import com.upmixtrainer.language.Words
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Material that ships with the app and needs no files, no permissions and no
 * network: the [RECORDINGS].
 *
 * It exists so the trainer works the moment it is installed. Only recordings
 * whose licences allow redistribution are bundled, because a track being free
 * to download does not make it free to redistribute inside an application.
 *
 * It is a fallback rather than the intended diet. Training on music you know
 * well is what makes the skill transfer to real work. Not every item suits
 * every question; the caller says which do, through [MaterialPool.next].
 */
class BuiltInSignalProvider : MaterialProvider {

    override val id: String = PROVIDER_ID
    override val displayName: Words = Words("Built-in material", "Eingebaute Musik")
    override val capability: MaterialCapability = MaterialCapability.FULL_DSP

    override suspend fun list(query: String?): List<MaterialReference> =
        SIGNALS.filter { query.isNullOrBlank() || it.title.contains(query, ignoreCase = true) }

    override suspend fun load(reference: MaterialReference, targetSampleRate: Int): ProgramMaterial {
        require(reference.providerId == id) { "Not built-in material: ${reference.externalId}" }
        val recording = RECORDINGS.firstOrNull { it.externalId == reference.externalId }
            ?: throw UnsupportedMaterialException(
                Words(
                    "Unknown built-in track: ${reference.externalId}",
                    "Unbekannter eingebauter Titel: ${reference.externalId}",
                ),
            )

        return withContext(Dispatchers.IO) { recorded(recording) }
    }

    /** Keeps its own sample rate, as the listener's files do. */
    private fun recorded(recording: Recording): ProgramMaterial {
        val wav = readRecording(recording)
        val frames = wav.samples.size / 2
        Loudness.normaliseInPlace(wav.samples)
        return ProgramMaterial(
            metadata = MaterialMetadata(
                id = recording.externalId,
                title = recording.title,
                artist = recording.artist,
                source = recording.sourceUrl,
                licence = "${recording.licence}, ${recording.licenceUrl}",
                kind = recording.kind,
                difficulty = recording.difficulty,
                durationMs = frames * 1000L / wav.sampleRate,
                sampleRate = wav.sampleRate,
                channelCount = wav.channels,
            ),
            loop = LoopBuffer(wav.samples, wav.sampleRate),
            analysis = MaterialAnalysis.analyse(wav.samples, wav.sampleRate),
        )
    }

    companion object {
        const val PROVIDER_ID = "builtin"
        const val GROOVE = "groove"
        const val VOICE_AND_GUITAR = "voice-guitar"
        const val SPEECH = "speech"
        const val FULL_BAND = "full-band"
        const val FULL_BAND_2 = "full-band-2"
        const val ELECTRONIC = "electronic"
        const val DENSE_MIX = "dense-mix"

        /** Everything built in, and the pool used when the listener has supplied nothing. */
        val SIGNALS: List<MaterialReference> = RECORDINGS.map {
            MaterialReference(PROVIDER_ID, it.externalId, it.title.en, it.artist, it.durationMs)
        }

        /** A built-in track is called by its name in the language of the app, any other by that of its file. */
        fun titleOf(track: MaterialReference): Words =
            RECORDINGS.firstOrNull { track.providerId == PROVIDER_ID && it.externalId == track.externalId }?.title
                ?: Words.same(track.title)
    }
}

internal fun readRecording(recording: Recording): Wav {
    // The class path, so the same line works in the desktop jar and in the APK.
    val stream = BuiltInSignalProvider::class.java.getResourceAsStream("/recordings/${recording.file}")
        ?: throw broken(recording.title)
    val bytes = try {
        stream.use { it.readBytes() }
    } catch (e: java.io.IOException) {
        throw broken(recording.title, e)
    }
    return decodeRecording(recording, bytes)
}

internal fun decodeRecording(recording: Recording, bytes: ByteArray): Wav = try {
    readWav(bytes)
} catch (e: IllegalArgumentException) {
    throw broken(recording.title, e)
}

internal fun broken(title: Words, cause: Throwable? = null) = UnsupportedMaterialException(
    Words(
        "The built-in track \"${title.en}\" is missing or damaged. Reinstalling the app should restore it.",
        "Der eingebaute Titel „${title.de}“ fehlt oder ist beschädigt. Installiere die App neu, dann ist er wieder da.",
    ),
    cause,
)
