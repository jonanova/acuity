package com.upmixtrainer.media

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.MaterialAnalysis
import com.upmixtrainer.language.Words

/**
 * How hard a piece of programme material makes an exercise.
 *
 * The adaptive engine uses this as a second difficulty axis: the same 1 kHz
 * low-pass is far easier to spot on pink noise than on a dense, bright master.
 */
enum class MaterialDifficulty { EASY, MEDIUM, HARD }

/** Broad content class, used to make sure a session varies the material. */
enum class MaterialKind { VOICE_AND_GUITAR, FULL_BAND, ELECTRONIC, DENSE_MIX, SPEECH, USER_IMPORT }

/**
 * Metadata for one piece of programme material (FR-20).
 *
 * [licence] is mandatory rather than nullable on purpose: bundling material
 * without a recorded licence is the most likely way this project acquires a
 * legal problem, so the type system asks the question every time.
 */
data class MaterialMetadata(
    val id: String,
    val title: Words,
    val artist: String? = null,
    val source: String,
    val licence: String,
    val kind: MaterialKind,
    val difficulty: MaterialDifficulty,
    val durationMs: Long,
    val sampleRate: Int,
    val channelCount: Int,
)

/**
 * What a provider can actually do with a track.
 *
 * This is the crux of the streaming question. A training exercise has to
 * compare an unprocessed reference against a DSP-processed version of the *same*
 * audio, sample-locked. That requires raw PCM.
 */
enum class MaterialCapability {
    /**
     * The provider can hand over decoded PCM, so the full A/B trainer works.
     * Local files and bundled signals are in this class.
     */
    FULL_DSP,

    /**
     * The provider can browse and identify tracks, but playback happens inside
     * another app's audio pipeline and no PCM is exposed. Usable for discovery
     * and for "listen to the reference", never for processed comparison.
     *
     * Spotify's Android SDK (App Remote) is in this class: it is a remote
     * control, not an audio source. YouTube Music has no supported audio API at
     * all. Extracting their streams would breach both services' terms and is
     * out of scope by policy, not by capability.
     */
    BROWSE_ONLY,
}

/**
 * Programme material that has been decoded and is ready to train on.
 *
 * [analysis] ranks the passages inside the file so an exercise can start
 * somewhere it can actually be heard. It is computed once at decode time
 * because measuring a minute of audio is far too slow to do between questions.
 */
class ProgramMaterial(
    val metadata: MaterialMetadata,
    val loop: LoopBuffer,
    val analysis: MaterialAnalysis? = null,
)

/** A track that a provider can offer, before any decoding has happened. */
data class MaterialReference(
    val providerId: String,
    val externalId: String,
    val title: String,
    val artist: String? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
)

/**
 * A source of programme material.
 *
 * Providers declare their [capability] so the UI can be honest: a track that
 * cannot be processed is shown, but the Test mode button is disabled with an
 * explanation instead of failing at playback time.
 */
interface MaterialProvider {

    val id: String

    val displayName: Words

    val capability: MaterialCapability

    /** Tracks this provider can currently offer. */
    suspend fun list(query: String? = null): List<MaterialReference>

    /**
     * Decodes [reference] into trainable material.
     *
     * @throws UnsupportedMaterialException if [capability] is not [MaterialCapability.FULL_DSP].
     */
    suspend fun load(reference: MaterialReference, targetSampleRate: Int): ProgramMaterial
}

/**
 * Raised when a caller asks a browse-only provider for PCM. Carries a message
 * intended to be shown to the user, because "Spotify cannot be processed" is a
 * product fact, not an error condition to hide.
 */
class UnsupportedMaterialException(
    val userFacingMessage: Words,
    cause: Throwable? = null,
) : Exception(userFacingMessage.en, cause) {

    companion object {
        /** For a file that failed in any of the many ways that mean the same to the listener. */
        fun unreadable(reference: MaterialReference, cause: Throwable) = UnsupportedMaterialException(
            Words("\"${reference.title}\" could not be read.", "„${reference.title}“ konnte nicht gelesen werden."),
            cause,
        )
    }
}

