package com.upmixtrainer.training

import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.DENSE_MIX
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.ELECTRONIC
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.FULL_BAND
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.FULL_BAND_2
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.GROOVE
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.PINK_NOISE_MONO
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.PINK_NOISE_STEREO
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.SPEECH
import com.upmixtrainer.media.BuiltInSignalProvider.Companion.VOICE_AND_GUITAR
import com.upmixtrainer.media.MaterialReference

/**
 * Which built-in tracks each exercise plays: those on which its effect can be
 * heard. Width does nothing to a mono recording, and a full band masks hum.
 *
 * The table follows measurements, which MaterialUsefulnessTest repeats.
 */
object MaterialChoice {

    private val music = setOf(GROOVE, VOICE_AND_GUITAR, FULL_BAND, FULL_BAND_2, ELECTRONIC, DENSE_MIX)
    private val pinkNoise = setOf(PINK_NOISE_STEREO, PINK_NOISE_MONO)

    private val tracks: Map<String, Set<String>> = mapOf(
        "cat01-lowpass" to music - VOICE_AND_GUITAR + pinkNoise,
        "cat02-highpass" to music - VOICE_AND_GUITAR + pinkNoise,
        "cat03-band-id" to music + pinkNoise,
        "cat06-interchannel-level" to music + pinkNoise,
        "cat07-interchannel-delay" to setOf(GROOVE, FULL_BAND_2, ELECTRONIC),
        "cat08-width" to music + PINK_NOISE_STEREO,
        "cat13-dynamics" to setOf(GROOVE, VOICE_AND_GUITAR, FULL_BAND_2),
        "attr-bright-dull" to music + pinkNoise,
        "attr-full-thin" to music + pinkNoise,
        "attr-coloured" to music + pinkNoise,
        "attr-reverberant" to setOf(SPEECH, GROOVE, ELECTRONIC),
        "attr-noisy" to setOf(SPEECH, VOICE_AND_GUITAR),
        "attr-hum" to setOf(SPEECH, VOICE_AND_GUITAR, GROOVE),
        "live-feedback-notch" to setOf(SPEECH, GROOVE, VOICE_AND_GUITAR),
        "live-room-modes" to setOf(GROOVE, ELECTRONIC, DENSE_MIX),
        "live-stage-wash" to music,
        "dyn-distortion" to setOf(GROOVE, VOICE_AND_GUITAR, DENSE_MIX),
        "dyn-level-match" to music + pinkNoise,
    )

    /** The built-in tracks for [exerciseId], or null for one that brings its own material. */
    fun builtInFor(exerciseId: String): Set<String>? = tracks[exerciseId]

    /** The listener's own tracks suit every exercise: the listener chose them. */
    fun accepts(exercise: Exercise, reference: MaterialReference): Boolean =
        reference.providerId != BuiltInSignalProvider.PROVIDER_ID ||
            builtInFor(exercise.id)?.contains(reference.externalId) ?: true
}
