package com.upmixtrainer.media

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialAnalysis
import com.upmixtrainer.dsp.PinkNoise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Material that ships with the app and needs no files, no permissions and no
 * network: the [RECORDINGS], and pink noise generated on demand.
 *
 * It exists so the trainer works the moment it is installed. Only recordings
 * whose licences allow redistribution are bundled, because a track being free
 * to download does not make it free to redistribute inside an application.
 *
 * It is a fallback rather than the intended diet. Training on music you know
 * well is what makes the skill transfer to real work. Not every item suits
 * every question; the caller says which do, through [MaterialPool.next].
 *
 * @param durationSeconds length of the pink noise; a recording has its own.
 */
class BuiltInSignalProvider(
    private val durationSeconds: Int = 12,
) : MaterialProvider {

    override val id: String = PROVIDER_ID
    override val displayName: String = "Built-in material"
    override val capability: MaterialCapability = MaterialCapability.FULL_DSP

    override suspend fun list(query: String?): List<MaterialReference> =
        SIGNALS.filter { query.isNullOrBlank() || it.title.contains(query, ignoreCase = true) }

    override suspend fun load(reference: MaterialReference, targetSampleRate: Int): ProgramMaterial {
        require(reference.providerId == id) { "Not built-in material: ${reference.externalId}" }

        return withContext(Dispatchers.IO) {
            val recording = RECORDINGS.firstOrNull { it.externalId == reference.externalId }
            when {
                recording != null -> recorded(recording)
                reference.externalId == PINK_NOISE_STEREO -> pinkNoise(reference, targetSampleRate, 2)
                reference.externalId == PINK_NOISE_MONO -> pinkNoise(reference, targetSampleRate, 1)
                else -> throw UnsupportedMaterialException(
                    "Unknown built-in item: ${reference.externalId}",
                )
            }
        }
    }

    /** Keeps its own sample rate, as the listener's files do. */
    private fun recorded(recording: Recording): ProgramMaterial {
        val wav = readRecording(recording)
        val frames = wav.samples.size / 2
        return material(
            wav.samples,
            MaterialMetadata(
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
        )
    }

    /** The left channel uses seed 1, so a [rightSeed] of 1 gives mono and 2 gives stereo. */
    private fun pinkNoise(reference: MaterialReference, sampleRate: Int, rightSeed: Int) = material(
        PinkNoise.stereoBuffer(durationSeconds * sampleRate, 1, rightSeed),
        MaterialMetadata(
            id = reference.externalId,
            title = reference.title,
            source = displayName,
            licence = "Generated at runtime; no third-party rights",
            kind = MaterialKind.PINK_NOISE,
            difficulty = MaterialDifficulty.EASY,
            durationMs = durationSeconds * 1000L,
            sampleRate = sampleRate,
            channelCount = 2,
        ),
    )

    private fun material(samples: FloatArray, metadata: MaterialMetadata): ProgramMaterial {
        Loudness.normaliseInPlace(samples)
        return ProgramMaterial(
            metadata = metadata,
            loop = LoopBuffer(samples, metadata.sampleRate),
            analysis = MaterialAnalysis.analyse(samples, metadata.sampleRate),
        )
    }

    companion object {
        const val PROVIDER_ID = "builtin"
        const val PINK_NOISE_STEREO = "pink-stereo"
        const val PINK_NOISE_MONO = "pink-mono"
        const val GROOVE = "groove"
        const val VOICE_AND_GUITAR = "voice-guitar"
        const val SPEECH = "speech"
        const val FULL_BAND = "full-band"
        const val FULL_BAND_2 = "full-band-2"
        const val ELECTRONIC = "electronic"
        const val DENSE_MIX = "dense-mix"

        private val pinkStereo =
            MaterialReference(PROVIDER_ID, PINK_NOISE_STEREO, "Pink noise (decorrelated stereo)")
        private val pinkMono =
            MaterialReference(PROVIDER_ID, PINK_NOISE_MONO, "Pink noise (mono, phantom centre)")

        private val recorded: List<MaterialReference> = RECORDINGS.map {
            MaterialReference(PROVIDER_ID, it.externalId, it.title, it.artist, it.durationMs)
        }

        /** Everything built in: the recordings, then the pink noise. */
        val SIGNALS: List<MaterialReference> = recorded + pinkStereo + pinkMono

        /** The default pool used when the listener has supplied nothing. */
        val FALLBACK_POOL: List<MaterialReference> = recorded + pinkStereo
    }
}

internal fun readRecording(recording: Recording): Wav {
    // The class path, so the same line works in the desktop jar and in the APK.
    val stream = BuiltInSignalProvider::class.java.getResourceAsStream("/recordings/${recording.file}")
        ?: throw broken(recording)
    val bytes = try {
        stream.use { it.readBytes() }
    } catch (e: java.io.IOException) {
        throw broken(recording, e)
    }
    return decodeRecording(recording, bytes)
}

internal fun decodeRecording(recording: Recording, bytes: ByteArray): Wav = try {
    readWav(bytes)
} catch (e: IllegalArgumentException) {
    throw broken(recording, e)
}

private fun broken(recording: Recording, cause: Throwable? = null) = UnsupportedMaterialException(
    "The built-in track \"${recording.title}\" is missing or damaged. " +
        "Reinstalling the app should restore it.",
    cause,
)
