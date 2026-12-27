package com.upmixtrainer.training

/**
 * What the training screen tells the listener to do, found by
 * [Exercise.instructionKey].
 */
object Instructions {

    /** Added where the version to compare with would give the answer away. */
    const val REFERENCE_HIDDEN = "The balanced mix stays hidden until you answer."

    /** Under the faders once the answer is in. */
    const val FADER_MARKS = "The mark on each fader is where it belonged. It is one good balance, not the only one."

    /** For a new exercise that has no text of its own yet. */
    const val GENERIC = "Compare the two versions and choose which setting is applied."

    /** The other texts ask about a setting; this question is about which version has one. */
    const val TWO_INTERVALS = "One of the two versions has been changed. Which one, 1 or 2?"

    fun of(exercise: Exercise, question: Question): String =
        if (question.isDiscrimination) TWO_INTERVALS else TEXTS[exercise.instructionKey] ?: GENERIC

    private val TEXTS = mapOf(
        "instruction_lowpass" to "Listen to both versions and choose the cutoff frequency of the " +
            "low-pass filter being applied.",
        "instruction_highpass" to "Listen to both versions and choose the cutoff frequency of the " +
            "high-pass filter being applied.",
        "instruction_band_id" to "Listen to both \"Flat\" and \"EQ\" and select which band represents " +
            "the equalisation being applied.",
        "instruction_interchannel_level" to "Listen to both versions and choose how far the image has " +
            "moved left or right.",
        "instruction_interchannel_delay" to "Listen to both versions and choose the delay between left " +
            "and right.",
        "instruction_width" to "Listen to both versions and choose how wide the processed version is.",
        "instruction_dynamics" to "Listen to both versions and choose the compression ratio being applied.",
        "instruction_bright_dull" to "Is the altered version brighter or duller than the reference?",
        "instruction_full_thin" to "Is the altered version fuller or thinner than the reference?",
        "instruction_coloured" to "How much resonant colouration has been added? Larger means more coloured.",
        "instruction_reverberant" to "How reverberant is it? The value is the wet/dry mix, so larger " +
            "means more reverberant.",
        "instruction_noisy" to "How far below the programme does the noise sit? Larger means cleaner.",
        "instruction_hum" to "How far below the programme does the hum sit? Larger means cleaner.",
        "instruction_feedback" to "The system is ringing. Which frequency is feeding back?",
        "instruction_room_modes" to "One low note is ringing longer and louder than the rest. " +
            "Which frequency is the room resonating at?",
        "instruction_stage_wash" to "Several microphones are open on the same source. How many?",
        "instruction_distortion" to "The system is being driven into clipping. How far in? " +
            "Levels are matched, so loudness is not the cue.",
        "instruction_level_match" to "How much louder or quieter is B than A?",
        "instruction_mix_balance" to "One or more channels are out of balance. Set them so every " +
            "instrument is clearly audible and sits with the rest, then commit and compare " +
            "against the reference.",
        "instruction_mix_check" to "One part of this mix is at the wrong level. Which one? The answers " +
            "say whether it is too loud or too quiet. Loudness is matched, so it is not a clue.",
    )
}
