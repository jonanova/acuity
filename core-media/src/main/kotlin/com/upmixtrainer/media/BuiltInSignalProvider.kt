package com.upmixtrainer.media

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialAnalysis
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.dsp.SyntheticMaterial

/**
 * Material that ships with the app and needs no files, no permissions and no
 * network.
 *
 * It exists so the trainer works the moment it is installed. It is generated
 * rather than bundled because commercial recordings are copyrighted, and a
 * track being free to download does not make it free to redistribute inside an
 * application.
 *
 * It is a fallback rather than the intended diet. Training on music you know
 * well is what makes the skill transfer to real work, and synthetic material
 * cannot teach you how a real mix fails.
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

        val (samples, kind, difficulty) = when (reference.externalId) {
            PINK_NOISE_STEREO -> Triple(
                PinkNoise.stereoBuffer(durationSeconds * targetSampleRate, 1, 2)
                    .also { Loudness.normaliseInPlace(it) },
                MaterialKind.PINK_NOISE,
                MaterialDifficulty.EASY,
            )

            PINK_NOISE_MONO -> Triple(
                PinkNoise.stereoBuffer(durationSeconds * targetSampleRate, 1, 1)
                    .also { Loudness.normaliseInPlace(it) },
                MaterialKind.PINK_NOISE,
                MaterialDifficulty.EASY,
            )

            SOLO_INSTRUMENT -> Triple(
                SyntheticMaterial.soloInstrument(targetSampleRate, durationSeconds),
                MaterialKind.SOLO_INSTRUMENT,
                MaterialDifficulty.EASY,
            )

            FULL_BAND -> Triple(
                SyntheticMaterial.fullBand(targetSampleRate, durationSeconds),
                MaterialKind.FULL_BAND,
                MaterialDifficulty.MEDIUM,
            )

            DENSE_MIX -> Triple(
                SyntheticMaterial.denseMix(targetSampleRate, durationSeconds),
                MaterialKind.DENSE_MIX,
                MaterialDifficulty.HARD,
            )

            SPEECH -> Triple(
                SyntheticMaterial.speech(targetSampleRate, durationSeconds),
                MaterialKind.SPEECH,
                MaterialDifficulty.MEDIUM,
            )

            else -> throw UnsupportedMaterialException(
                "Unknown built-in item: ${reference.externalId}",
            )
        }

        return ProgramMaterial(
            metadata = MaterialMetadata(
                id = reference.externalId,
                title = reference.title,
                source = displayName,
                licence = "Generated at runtime; no third-party rights",
                kind = kind,
                difficulty = difficulty,
                durationMs = durationSeconds * 1000L,
                sampleRate = targetSampleRate,
                channelCount = 2,
            ),
            loop = LoopBuffer(samples, targetSampleRate),
            analysis = MaterialAnalysis.analyse(samples, targetSampleRate),
        )
    }

    companion object {
        const val PROVIDER_ID = "builtin"
        const val PINK_NOISE_STEREO = "pink-stereo"
        const val PINK_NOISE_MONO = "pink-mono"
        const val SOLO_INSTRUMENT = "solo-instrument"
        const val FULL_BAND = "full-band"
        const val DENSE_MIX = "dense-mix"
        const val SPEECH = "speech"

        private fun reference(externalId: String, title: String) =
            MaterialReference(PROVIDER_ID, externalId, title)

        /**
         * The fallback set.
         *
         * Ordered from easiest to hardest, because that is also the order in
         * which a listener should meet them.
         */
        val SIGNALS: List<MaterialReference> = listOf(
            reference(SOLO_INSTRUMENT, "Solo instrument (synthesised)"),
            reference(SPEECH, "Speech-like (synthesised)"),
            reference(FULL_BAND, "Full band (synthesised)"),
            reference(DENSE_MIX, "Dense mix (synthesised)"),
            reference(PINK_NOISE_STEREO, "Pink noise (decorrelated stereo)"),
            reference(PINK_NOISE_MONO, "Pink noise (mono, phantom centre)"),
        )

        /** The five-item default pool used when the listener has supplied nothing. */
        val FALLBACK_POOL: List<MaterialReference> = listOf(
            reference(SOLO_INSTRUMENT, "Solo instrument (synthesised)"),
            reference(SPEECH, "Speech-like (synthesised)"),
            reference(FULL_BAND, "Full band (synthesised)"),
            reference(DENSE_MIX, "Dense mix (synthesised)"),
            reference(PINK_NOISE_STEREO, "Pink noise (decorrelated stereo)"),
        )
    }
}
