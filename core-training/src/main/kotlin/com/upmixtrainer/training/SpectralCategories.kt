package com.upmixtrainer.training

import com.upmixtrainer.dsp.CascadedFilterEffect
import com.upmixtrainer.dsp.EffectChain
import com.upmixtrainer.dsp.FilterKind
import com.upmixtrainer.dsp.FilterSlope
import com.upmixtrainer.dsp.GainEffect
import com.upmixtrainer.dsp.LevelCompensation
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.PeakingEqEffect
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import kotlin.math.abs
import kotlin.math.roundToInt

/** Sample rate used when designing and measuring effects outside the audio thread. */
const val REFERENCE_SAMPLE_RATE: Int = 48_000

/**
 * Shared behaviour for the spectral categories 1 to 5: they all present a set of
 * 1/3-octave frequencies and report error in 1/3-octave steps.
 */
abstract class FrequencyExercise : Exercise {

    override val errorUnit: String = THIRD_OCTAVES

    override val optionsAreFrequencies: Boolean = true

    // Filters and EQ need energy in the band being changed. A bass-only or
    // cymbal-only passage makes half the answer options inaudible.
    override val materialPreference: MaterialPreference = MaterialPreference.BROADBAND

    override val referenceLabel: Words = Words("Flat", "Neutral")
    override val processedLabel: Words = Words.same("EQ")

    override fun formatValue(value: Double): Words = ThirdOctave.format(value)

    override fun error(chosen: Double, correct: Double): Double =
        abs(ThirdOctave.stepsBetween(correct, chosen))
}

/**
 * Category 1: low-pass cutoff identification.
 *
 * Level compensation matters here more than anywhere else. A low-pass removes
 * energy, so without compensation the listener can win by spotting "B is
 * quieter" and never learn to hear the cutoff at all (Stage 1, Appendix E).
 */
class LowpassIdExercise : FrequencyExercise() {

    override val id: String = "cat01-lowpass"
    override val titleKey: String = "category_lowpass_title"
    override val instructionKey: String = "instruction_lowpass"
    override val processedLabel: Words = Words("Filtered", "Gefiltert")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule()
    override val levelCompensationAvailable: Boolean = true

    override val levels: List<LevelDefinition> = listOf(
        // Early levels: few options, octaves apart, steep slope, easy material.
        LevelDefinition(1, listOf(250.0, 1000.0, 4000.0), MaterialDifficulty.EASY, 48.0, Words("3 cutoffs, 2 octaves apart", "3 Frequenzen, 2 Oktaven Abstand")),
        LevelDefinition(2, listOf(250.0, 500.0, 1000.0, 2000.0, 4000.0), MaterialDifficulty.EASY, 48.0, Words("5 cutoffs, 1 octave apart", "5 Frequenzen, 1 Oktave Abstand")),
        LevelDefinition(3, listOf(250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0), MaterialDifficulty.EASY, 48.0, Words("6 cutoffs, 1 octave apart", "6 Frequenzen, 1 Oktave Abstand")),
        LevelDefinition(4, ThirdOctave.centresIn(250.0..8000.0).filterIndexed { i, _ -> i % 2 == 0 }, MaterialDifficulty.MEDIUM, 48.0, Words("2/3-octave spacing", "2/3 Oktave Abstand")),
        LevelDefinition(5, ThirdOctave.centresIn(160.0..12500.0).filterIndexed { i, _ -> i % 2 == 0 }, MaterialDifficulty.MEDIUM, 24.0, Words("Wider range, 24 dB/oct", "Größerer Bereich, 24 dB/Oktave")),
        LevelDefinition(6, ThirdOctave.centresIn(160.0..12500.0), MaterialDifficulty.MEDIUM, 24.0, Words("1/3 octave apart", "1/3 Oktave Abstand")),
        LevelDefinition(7, ThirdOctave.centresIn(125.0..12500.0), MaterialDifficulty.HARD, 24.0, Words("Full range, dense material", "Ganzer Bereich, dichte Musik")),
        // Hardest: full range, gentlest slope, dense material.
        LevelDefinition(8, ThirdOctave.centresIn(100.0..12500.0), MaterialDifficulty.HARD, 12.0, Words("Gentlest 12 dB/oct slope", "Sanftester Filter, 12 dB/Oktave"))
    )

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val slope = FilterSlope.ofDecibelsPerOctave((level.parameter ?: 48.0).roundToInt())
        val filter = CascadedFilterEffect(FilterKind.LOWPASS, value, slope)
        if (!compensateLevel) return filter

        val gainDb = LevelCompensation.measureGainDb(
            CascadedFilterEffect(FilterKind.LOWPASS, value, slope),
            REFERENCE_SAMPLE_RATE,
        )
        return EffectChain(listOf(filter, GainEffect(gainDb)))
    }
}

/** Category 2: high-pass cutoff identification. */
class HighpassIdExercise : FrequencyExercise() {

    override val id: String = "cat02-highpass"
    override val titleKey: String = "category_highpass_title"
    override val instructionKey: String = "instruction_highpass"
    override val processedLabel: Words = Words("Filtered", "Gefiltert")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule()
    override val levelCompensationAvailable: Boolean = true

    /** From 100 Hz: small speakers play so little below it that nothing seems to be missing. */
    override val levels: List<LevelDefinition> = listOf(
        LevelDefinition(1, listOf(100.0, 400.0, 1600.0), MaterialDifficulty.EASY, 48.0, Words("3 cutoffs, 2 octaves apart", "3 Frequenzen, 2 Oktaven Abstand")),
        LevelDefinition(2, listOf(100.0, 200.0, 400.0, 800.0, 1600.0), MaterialDifficulty.EASY, 48.0, Words("5 cutoffs, 1 octave apart", "5 Frequenzen, 1 Oktave Abstand")),
        LevelDefinition(3, listOf(100.0, 200.0, 400.0, 800.0, 1600.0, 3150.0), MaterialDifficulty.EASY, 48.0, Words("6 cutoffs, 1 octave apart", "6 Frequenzen, 1 Oktave Abstand")),
        LevelDefinition(4, ThirdOctave.centresIn(100.0..2500.0).filterIndexed { i, _ -> i % 2 == 0 }, MaterialDifficulty.MEDIUM, 48.0, Words("2/3-octave spacing", "2/3 Oktave Abstand")),
        LevelDefinition(5, ThirdOctave.centresIn(100.0..4000.0).filterIndexed { i, _ -> i % 2 == 0 }, MaterialDifficulty.MEDIUM, 24.0, Words("Wider range, 24 dB/oct", "Größerer Bereich, 24 dB/Oktave")),
        LevelDefinition(6, ThirdOctave.centresIn(100.0..4000.0), MaterialDifficulty.MEDIUM, 24.0, Words("1/3 octave apart", "1/3 Oktave Abstand")),
        LevelDefinition(7, ThirdOctave.centresIn(100.0..5000.0), MaterialDifficulty.HARD, 24.0, Words("Full range, dense material", "Ganzer Bereich, dichte Musik")),
        LevelDefinition(8, ThirdOctave.centresIn(100.0..5000.0), MaterialDifficulty.HARD, 12.0, Words("Gentlest 12 dB/oct slope", "Sanftester Filter, 12 dB/Oktave"))
    )

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val slope = FilterSlope.ofDecibelsPerOctave((level.parameter ?: 48.0).roundToInt())
        val filter = CascadedFilterEffect(FilterKind.HIGHPASS, value, slope)
        if (!compensateLevel) return filter

        val gainDb = LevelCompensation.measureGainDb(
            CascadedFilterEffect(FilterKind.HIGHPASS, value, slope),
            REFERENCE_SAMPLE_RATE,
        )
        return EffectChain(listOf(filter, GainEffect(gainDb)))
    }
}

/**
 * Category 3: band identification.
 *
 * The listener compares "Flat" against "EQ" and picks which of the plotted
 * bands is being applied. Difficulty rises along three axes: the number of
 * bands, how close together they are, and whether boosts and cuts are mixed.
 *
 * Option values are *signed frequencies*: a positive value is a boost at that
 * frequency, a negative value a cut at its magnitude. Encoding polarity in the
 * sign keeps the option type a plain Double, so the generic session engine,
 * persistence and CSV export need no special case for this category.
 */
class BandIdExercise : FrequencyExercise() {

    override val id: String = "cat03-band-id"
    override val titleKey: String = "category_band_id_title"
    override val instructionKey: String = "instruction_band_id"
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule()
    override val levelCompensationAvailable: Boolean = true

    /** Q of the trained band. 1.4 gives roughly the one-octave bell shown in desktop trainers. */
    private val q = 1.4

    override val levels: List<LevelDefinition> = listOf(
        // Two wide-apart boosts, large gain: the shape from the screenshots.
        LevelDefinition(1, listOf(100.0, 3150.0), MaterialDifficulty.EASY, 6.0, Words("Two boosts", "Zwei Bänder, lauter")),
        // Same bands as cuts; cuts are harder to hear than boosts.
        LevelDefinition(2, listOf(-100.0, -3150.0), MaterialDifficulty.EASY, 6.0, Words("Two cuts", "Zwei Bänder, leiser")),
        // Boosts and cuts mixed: polarity now matters as well as frequency.
        LevelDefinition(3, listOf(100.0, 3150.0, -100.0, -3150.0), MaterialDifficulty.EASY, 6.0, Words("Two bands, boost or cut", "Zwei Bänder, lauter oder leiser")),
        LevelDefinition(4, listOf(63.0, 250.0, 1000.0, 4000.0), MaterialDifficulty.MEDIUM, 6.0, Words("Four boosts", "Vier Bänder, lauter")),
        LevelDefinition(5, listOf(63.0, 250.0, 1000.0, 4000.0, -63.0, -250.0, -1000.0, -4000.0), MaterialDifficulty.MEDIUM, 6.0, Words("Four bands, boost or cut", "Vier Bänder, lauter oder leiser")),
        LevelDefinition(6, ThirdOctave.centresIn(63.0..8000.0).filterIndexed { i, _ -> i % 3 == 0 }, MaterialDifficulty.MEDIUM, 4.0, Words("1 octave apart, +4 dB", "1 Oktave Abstand, +4 dB")),
        LevelDefinition(7, ThirdOctave.centresIn(80.0..12500.0).filterIndexed { i, _ -> i % 2 == 0 }, MaterialDifficulty.HARD, 3.0, Words("2/3-octave spacing, +3 dB", "2/3 Oktave Abstand, +3 dB")),
        LevelDefinition(8, ThirdOctave.centresIn(100.0..12500.0), MaterialDifficulty.HARD, 3.0, Words("1/3 octave apart, +3 dB", "1/3 Oktave Abstand, +3 dB"))
    )

    override fun badgeFor(index: Int, value: Double, level: LevelDefinition): String {
        val bands = level.optionValues.map { abs(it) }.distinct().sorted()
        val ordinal = bands.indexOf(abs(value)) + 1
        val mixedPolarity = level.optionValues.any { it < 0 } && level.optionValues.any { it > 0 }
        return if (mixedPolarity && value < 0) "-$ordinal" else "$ordinal"
    }

    override fun formatValue(value: Double): Words {
        val frequency = ThirdOctave.format(abs(value))
        return frequency + if (value < 0) Words(" cut", " leiser") else Words(" boost", " lauter")
    }

    /**
     * Frequency distance only. Polarity is not folded into the number because
     * "you were two thirds of an octave out" and "you had the right band but
     * called a boost a cut" are different mistakes; the feedback screen shows
     * the chosen and correct labels side by side to make the second one obvious.
     */
    override fun error(chosen: Double, correct: Double): Double =
        abs(ThirdOctave.stepsBetween(abs(correct), abs(chosen)))

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val magnitudeDb = level.parameter ?: 6.0
        val gainDb = if (value < 0) -magnitudeDb else magnitudeDb
        val eq = PeakingEqEffect(abs(value), q, gainDb)
        if (!compensateLevel) return eq

        val compensation = LevelCompensation.measureGainDb(
            PeakingEqEffect(abs(value), q, gainDb),
            REFERENCE_SAMPLE_RATE,
        )
        return EffectChain(listOf(eq, GainEffect(compensation)))
    }
}



