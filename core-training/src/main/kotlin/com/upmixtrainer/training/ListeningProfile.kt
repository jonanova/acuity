package com.upmixtrainer.training

import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Words
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.ln

/** The usable frequency range of one ear on one setup. */
@Serializable
data class EarRange(
    val lowestHz: Double = ListeningProfile.DEFAULT_LOW_HZ,
    val highestHz: Double = ListeningProfile.DEFAULT_HIGH_HZ,
) {
    fun canHear(frequencyHz: Double): Boolean =
        frequencyHz >= lowestHz && frequencyHz <= highestHz

    fun describe(): Words =
        ThirdOctave.format(lowestHz) + Words(" to ", " bis ") + ThirdOctave.format(highestHz)
}

/** Which ear a calibration step is testing, and so which sides play. */
enum class Ear(val label: Words, val left: Boolean, val right: Boolean) {
    LEFT(Words("Left", "Links"), left = true, right = false),
    RIGHT(Words("Right", "Rechts"), left = false, right = true),
    BOTH(Words("Both", "Beide"), left = true, right = true),
}

/**
 * The usable frequency range of one listening setup, measured per ear.
 *
 * This is deliberately a property of the *setup*, not of the listener. A
 * "can you hear this tone" test cannot separate the ear from the transducer,
 * and for the purpose the result is put to it does not need to: what the
 * trainer has to know is whether this person, on these headphones, can hear
 * 16 kHz at all.
 *
 * The two ears are measured separately because they are often not the same.
 * Asymmetric high-frequency loss is common, and averaging it away would give a
 * profile that is wrong for both ears at once. On headphones each side can be
 * driven independently, so there is no reason to approximate.
 */
@Serializable
data class ListeningProfile(
    /** What the listener calls this setup, e.g. "HD 650" or "Laptop". */
    val name: String = "Default",
    /** True for headphones, where each ear can be tested on its own. */
    val perEar: Boolean = true,
    val left: EarRange = EarRange(),
    val right: EarRange = EarRange(),
    /**
     * Output trim the listener settled on during the level step, in dB.
     *
     * Recorded because the rest of the calibration is only meaningful at the
     * level it was measured at: a range measured with the volume far too low
     * says more about the volume than about the setup.
     */
    val referenceTrimDb: Double = -12.0,
    val calibratedEpochMs: Long = 0,
) {
    val isCalibrated: Boolean get() = calibratedEpochMs > 0

    /**
     * Whether a frequency is usable for training.
     *
     * The better ear decides. A change at 15 kHz that only one ear can hear is
     * still a change the listener can detect, so excluding it because the other
     * ear cannot would remove a question they are able to answer.
     */
    fun canHear(frequencyHz: Double): Boolean =
        left.canHear(frequencyHz) || right.canHear(frequencyHz)

    /** True where both ears agree, which spatial exercises rely on. */
    fun bothEarsHear(frequencyHz: Double): Boolean =
        left.canHear(frequencyHz) && right.canHear(frequencyHz)

    /**
     * Difference between the ears at the top end, in octaves.
     *
     * Worth surfacing: a large asymmetry makes the spatial categories harder in
     * a way that is nothing to do with skill, and the listener should know.
     */
    val highEndAsymmetryOctaves: Double
        get() {
            if (left.highestHz <= 0 || right.highestHz <= 0) return 0.0
            return abs(ln(left.highestHz / right.highestHz) / ln(2.0))
        }

    val hasNotableAsymmetry: Boolean get() = highEndAsymmetryOctaves >= 0.5

    /**
     * Removes options this setup cannot reproduce or this listener cannot hear.
     *
     * Never returns fewer than [MINIMUM_OPTIONS]: a ladder with one answer is
     * not an exercise, so a very restricted profile widens back out rather than
     * collapsing. Returning the original list is the honest failure here,
     * because a guessable question is better than no question.
     */
    fun filterFrequencies(values: List<Double>): List<Double> {
        val audible = values.filter { canHear(it) }
        return if (audible.size >= MINIMUM_OPTIONS) audible else values
    }

    /**
     * The usable range in one short line, for the start screen.
     *
     * The better ear sets both ends, matching [canHear]: this is the range the
     * exercises will actually draw from, so it is the honest thing to show
     * next to "Calibrated". [describe] stays the long form for Preferences,
     * where there is room to report each ear separately.
     */
    val usableRangeLabel: Words
        get() {
            val low = minOf(left.lowestHz, right.lowestHz)
            val high = maxOf(left.highestHz, right.highestHz)
            return ThirdOctave.format(low) + " \u2013 " + ThirdOctave.format(high)
        }

    /** The same setup without its measurement. */
    fun cleared(): ListeningProfile = untested(name, perEar)

    /** Human-readable summary for the settings screen. */
    fun describe(): Words = when {
        !isCalibrated -> Words("Not measured yet: you get questions about all sounds.", "Noch nicht gemessen: Du bekommst Fragen zu allen Tönen.")
        perEar && hasNotableAsymmetry -> eachEar() + Words(" (your ears differ)", " (deine Ohren sind verschieden)")
        perEar -> eachEar()
        else -> left.describe()
    }

    private fun eachEar(): Words =
        Words("Left ", "Links ") + left.describe() + Words(", right ", ", rechts ") + right.describe()

    companion object {
        const val DEFAULT_LOW_HZ = 20.0
        const val DEFAULT_HIGH_HZ = 20_000.0
        const val MINIMUM_OPTIONS = 3

        /**
         * Digital level of the calibration reference signal.
         *
         * The level step asks the listener to set their volume so that this is
         * comfortably audible. Everything after that is measured relative to
         * it, which is what makes the result mean anything.
         */
        const val REFERENCE_LEVEL_DBFS = -20.0

        /**
         * High-end sweep, from the top down.
         *
         * Third-octave steps, with extra points inserted between 12.5 kHz and
         * 20 kHz. The ISO grid jumps straight from 16 kHz to 20 kHz, and that
         * is precisely the region where setups and ears differ most: a single
         * coarse step there can place someone's limit nearly half an octave
         * away from where it really is, which then removes options they could
         * have answered.
         */
        val HIGH_TEST_FREQUENCIES: List<Double> =
            (ThirdOctave.CENTRES.filter { it >= 5000.0 } + listOf(14_000.0, 18_000.0))
                .sortedDescending()

        /** Low-end sweep, third-octave steps from the bottom up. */
        val LOW_TEST_FREQUENCIES: List<Double> =
            ThirdOctave.CENTRES.filter { it <= 160.0 }.sorted()

        /** A profile that restricts nothing, used until the listener calibrates. */
        fun untested(name: String = "Default", perEar: Boolean = true) =
            ListeningProfile(name = name, perEar = perEar)
    }
}

/**
 * Chooses which exercises and options a profile applies to.
 *
 * Only categories whose answers *are* frequencies can be filtered this way.
 * Narrowing a pan or dynamics ladder because someone cannot hear 16 kHz would
 * make no sense, so exercises declare whether their options are frequencies and
 * the filter leaves everything else alone.
 */
object ProfileFilter {

    /**
     * Returns [level] with any inaudible options removed, or unchanged if the
     * exercise's options are not frequencies, or if fewer than
     * [ListeningProfile.MINIMUM_OPTIONS] would be left. The app and the manual
     * tell the listener about that exception.
     */
    fun apply(level: LevelDefinition, exercise: Exercise, profile: ListeningProfile?): LevelDefinition {
        if (profile == null || !profile.isCalibrated) return level
        if (!exercise.optionsAreFrequencies) return level

        // Band ID encodes polarity in the sign, so the magnitude is what has to
        // be checked against the profile.
        val filtered = level.optionValues.filter { profile.canHear(abs(it)) }
        if (filtered.size < ListeningProfile.MINIMUM_OPTIONS) return level
        if (filtered.size == level.optionValues.size) return level

        return level.copy(optionValues = filtered)
    }
}
