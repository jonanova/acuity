package com.upmixtrainer.training

import com.upmixtrainer.dsp.ColourationEffect
import com.upmixtrainer.dsp.EffectChain
import com.upmixtrainer.dsp.GainEffect
import com.upmixtrainer.dsp.HumEffect
import com.upmixtrainer.dsp.LevelCompensation
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.NoiseInjectionEffect
import com.upmixtrainer.dsp.ReverbEffect
import com.upmixtrainer.dsp.ShelfEffect
import com.upmixtrainer.dsp.ShelfKind
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import kotlin.math.abs

/**
 * Attribute exercises: naming the character of a change rather than its value.
 *
 * These come in two shapes, and the difference matters.
 *
 * **Direction attributes** (bright/dull, full/thin) have a genuine opposite.
 * The processed version can be brighter *or* duller than the reference, so the
 * listener is asked which, and difficulty is the size of the shift. This is the
 * same task the desktop trainers present.
 *
 * **Presence attributes** (colouration, reverberation, noise, hum) have no
 * opposite: you cannot make a signal less reverberant than dry. A faithful
 * version of that task needs a two- or three-interval forced choice, where the
 * listener is told one of several presentations differs and must say which.
 * That task type (T3 in the specification) is not yet implemented, so these are
 * presented as magnitude estimation instead: the fault is always present and
 * the listener judges how much. The ladder runs down toward the threshold of
 * audibility, so the hardest levels are close to a detection task in practice.
 * This is an adaptation, not the original design, and is worth revisiting when
 * T3 lands.
 */
abstract class DirectionAttributeExercise(
    private val positiveLabel: Words,
    private val negativeLabel: Words,
) : Exercise {

    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = "dB"
    override val levelCompensationAvailable: Boolean = true
    override val materialPreference: MaterialPreference = MaterialPreference.BROADBAND

    override val referenceLabel: Words = Words("Reference", "Original")
    override val processedLabel: Words = Words("Altered", "Verändert")

    /** Shelf magnitudes, from obvious down to near threshold. */
    protected open val magnitudes: List<Double> =
        listOf(8.0, 6.0, 4.5, 3.0, 2.0, 1.5, 1.0, 0.7)

    override val levels: List<LevelDefinition> by lazy {
        magnitudes.mapIndexed { index, magnitude ->
            LevelDefinition(
                level = index + 1,
                optionValues = listOf(magnitude, -magnitude),
                materialDifficulty = when {
                    index < 3 -> MaterialDifficulty.EASY
                    index < 6 -> MaterialDifficulty.MEDIUM
                    else -> MaterialDifficulty.HARD
                },
                parameter = magnitude,
                title = Words.figure("${formatMagnitude(magnitude)} dB ") + Words("shift", "Unterschied"),
            )
        }
    }

    private fun formatMagnitude(value: Double): String =
        if (value == Math.floor(value)) value.toInt().toString() else value.toString()

    override fun badgeFor(index: Int, value: Double, level: LevelDefinition): String =
        if (value > 0) "+" else "-"

    override fun formatValue(value: Double): Words =
        if (value > 0) positiveLabel else negativeLabel

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    /** Builds the shelf for a signed [value]; sign is the direction. */
    protected abstract fun buildShelf(value: Double): StereoEffect

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val shelf = buildShelf(value)
        if (!compensateLevel) return shelf
        val gainDb = LevelCompensation.measureGainDb(buildShelf(value), REFERENCE_SAMPLE_RATE)
        return EffectChain(listOf(shelf, GainEffect(gainDb)))
    }
}

/** Bright / dull: a high shelf, up or down. */
class BrightDullExercise : DirectionAttributeExercise(Words("Brighter", "Heller"), Words("Duller", "Dumpfer")) {

    override val id: String = "attr-bright-dull"
    override val titleKey: String = "category_bright_dull_title"
    override val instructionKey: String = "instruction_bright_dull"

    override fun buildShelf(value: Double): StereoEffect =
        ShelfEffect(ShelfKind.HIGH, CORNER_HZ, value)

    private companion object {
        /** Above the presence region, so this reads as air rather than as EQ. */
        const val CORNER_HZ = 4000.0
    }
}

/** Full / thin: a low shelf, up or down. */
class FullThinExercise : DirectionAttributeExercise(Words("Fuller", "Voller"), Words("Thinner", "Dünner")) {

    override val id: String = "attr-full-thin"
    override val titleKey: String = "category_full_thin_title"
    override val instructionKey: String = "instruction_full_thin"

    override fun buildShelf(value: Double): StereoEffect =
        ShelfEffect(ShelfKind.LOW, CORNER_HZ, value)

    private companion object {
        /** Body and warmth rather than deep bass, which headphones vary on. */
        const val CORNER_HZ = 250.0
    }
}

/**
 * Magnitude-estimation attributes: the fault is always present, and the
 * listener judges how much of it there is.
 */
abstract class AmountAttributeExercise : Exercise {

    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = "dB"
    override val materialPreference: MaterialPreference = MaterialPreference.BROADBAND

    override val referenceLabel: Words = Words("Reference", "Original")

    /** Amounts offered at each rung, loudest first, narrowing as levels rise. */
    protected abstract val ladder: List<List<Double>>

    /**
     * The rung at which' the question changes from "how much" to "which one".
     *
     * Near the threshold of audibility a magnitude estimate is not a real
     * judgement: the listener can barely tell the fault is there at all, so
     * asking them to grade it invites guessing. A two-interval forced choice
     * asks the question that actually has an answer down there.
     */
    protected open val discriminationFromLevel: Int = 7

    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= discriminationFromLevel) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    /** Describes what changes at a rung; overridden where the unit differs. */
    protected open fun levelName(values: List<Double>): Words =
        Words("${values.size} amounts, down to ", "${values.size} Stärken, bis ") + "${values.min().toInt()} dB"

    override val levels: List<LevelDefinition> by lazy {
        ladder.mapIndexed { index, values ->
            LevelDefinition(
                level = index + 1,
                optionValues = values,
                materialDifficulty = when {
                    index < 3 -> MaterialDifficulty.EASY
                    index < 6 -> MaterialDifficulty.MEDIUM
                    else -> MaterialDifficulty.HARD
                },
                // From there on only one amount is asked about; see intervalValue.
                title = if (index + 1 < discriminationFromLevel) levelName(values)
                else Words("Which of two has it, ", "Wo ist es zu hören? ") + formatValue(values.min()),
            )
        }
    }

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)
}

/** Coloured / uncoloured: narrow resonant peaks and dips. */
class ColouredExercise : AmountAttributeExercise() {

    override val id: String = "attr-coloured"
    override val titleKey: String = "category_coloured_title"
    override val instructionKey: String = "instruction_coloured"
    override val processedLabel: Words = Words("Coloured", "Verfärbt")
    override val levelCompensationAvailable: Boolean = true

    override val ladder: List<List<Double>> = listOf(
        listOf(3.0, 12.0),
        listOf(3.0, 6.0, 12.0),
        listOf(2.0, 4.0, 8.0, 12.0),
        listOf(2.0, 3.0, 4.5, 6.0),
        listOf(1.5, 2.5, 3.5, 5.0),
        listOf(1.0, 1.75, 2.5, 3.5),
        listOf(0.75, 1.25, 2.0, 3.0),
        listOf(0.5, 1.0, 1.5, 2.0),
    )

    override fun formatValue(value: Double): Words =
        trim(value).let { Words("$it dB peaks", Words.figure(it).de + "-dB-Spitzen") }

    private fun trim(value: Double): String =
        if (value == Math.floor(value)) value.toInt().toString() else value.toString()

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val colouration = ColourationEffect(value)
        if (!compensateLevel) return colouration
        val gainDb = LevelCompensation.measureGainDb(ColourationEffect(value), REFERENCE_SAMPLE_RATE)
        return EffectChain(listOf(colouration, GainEffect(gainDb)))
    }
}

/**
 * Reverberant / dry: how much reverberation is present.
 *
 * Expressed as a wet/dry mix percentage, the control every reverb plugin has,
 * so a larger number means more reverberant. The ladder runs downward toward
 * the point where a tail is only just detectable.
 */
class ReverberantExercise : AmountAttributeExercise() {

    override val id: String = "attr-reverberant"
    override val titleKey: String = "category_reverberant_title"
    override val instructionKey: String = "instruction_reverberant"
    override val processedLabel: Words = Words("Reverberant", "Mit Hall")
    override val errorUnit: String = "%"

    // Reverb tails show up in the gaps between notes, so this needs material
    // with transients and decays rather than a continuous wall of sound.
    override val materialPreference: MaterialPreference = MaterialPreference.TRANSIENT_RICH

    override val ladder: List<List<Double>> = listOf(
        listOf(8.0, 30.0),
        listOf(8.0, 16.0, 30.0),
        listOf(5.0, 10.0, 18.0, 30.0),
        listOf(4.0, 8.0, 14.0, 22.0),
        listOf(3.0, 6.0, 10.0, 16.0),
        listOf(2.5, 4.5, 7.0, 11.0),
        listOf(2.5, 4.0, 6.0, 8.0),
        listOf(2.0, 3.0, 4.5, 6.0),
    )

    override fun levelName(values: List<Double>): Words =
        Words("${values.size} amounts, down to ", "${values.size} Stärken, bis ") + Words.figure("${trim(values.min())} %")

    override fun formatValue(value: Double): Words =
        Words.figure("${trim(value)} % ") + Words("wet", "Hall")

    private fun trim(value: Double): String =
        if (value == Math.floor(value)) value.toInt().toString() else value.toString()

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = ReverbEffect(mixPercent = value)
}

/**
 * Noisy / noise-free: broadband noise under the programme.
 *
 * Stated as how far the noise sits *below* the programme, which is how a noise
 * floor or signal-to-noise figure is quoted. A larger number therefore means a
 * cleaner signal, and the value never carries a minus sign that has to be
 * mentally inverted.
 */
class NoisyExercise : AmountAttributeExercise() {

    override val id: String = "attr-noisy"
    override val titleKey: String = "category_noisy_title"
    override val instructionKey: String = "instruction_noisy"
    override val processedLabel: Words = Words("Noisy", "Mit Rauschen")

    // A full passage hides the noise; the gaps in the programme show it.
    override val materialPreference: MaterialPreference = MaterialPreference.QUIET_MOMENTS

    override val ladder: List<List<Double>> = listOf(
        // Harder means closer together, not quieter: at an ordinary volume
        // noise much more than 40 dB down is under the threshold of hearing or
        // the noise of the room. OneVolumeTest holds the ladder to that.
        listOf(18.0, 36.0),
        listOf(18.0, 27.0, 36.0),
        listOf(18.0, 24.0, 30.0, 36.0),
        listOf(21.0, 26.0, 31.0, 36.0),
        listOf(24.0, 28.0, 32.0, 36.0),
        listOf(24.0, 27.0, 30.0, 33.0, 36.0),
        listOf(39.0, 42.0),
        listOf(42.0, 45.0),
    )

    override fun levelName(values: List<Double>): Words =
        quieterThanMusic(values)

    override fun formatValue(value: Double): Words = belowMusic(value)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = NoiseInjectionEffect(noiseLevelDb = -value)
}

/**
 * Audible hum: mains hum and its harmonics.
 *
 * Stated as how far the hum sits below the programme, for the same reason as
 * the noise exercise.
 */
class HumExercise : AmountAttributeExercise() {

    override val id: String = "attr-hum"
    override val titleKey: String = "category_hum_title"
    override val instructionKey: String = "instruction_hum"
    override val processedLabel: Words = Words("Hum", "Mit Brummen")

    // As with noise: hum is heard in the gaps.
    override val materialPreference: MaterialPreference = MaterialPreference.QUIET_MOMENTS

    /** European mains. North American material would use 60 Hz. */
    private val fundamentalHz = 50.0

    override val ladder: List<List<Double>> = listOf(
        // Closer together rather than quieter, as with noise, and louder than
        // noise: hearing is far less sensitive down where hum lives.
        listOf(9.0, 24.0),
        listOf(9.0, 16.0, 24.0),
        listOf(9.0, 14.0, 19.0, 24.0),
        listOf(12.0, 16.0, 20.0, 24.0),
        listOf(15.0, 18.0, 21.0, 24.0),
        listOf(12.0, 15.0, 18.0, 21.0, 24.0),
        listOf(24.0, 27.0),
        listOf(27.0, 30.0),
    )

    override fun levelName(values: List<Double>): Words =
        quieterThanMusic(values)

    override fun formatValue(value: Double): Words = belowMusic(value)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = HumEffect(humLevelDb = -value, fundamentalHz = fundamentalHz)
}

/** How far noise and hum are under the music. */
private fun belowMusic(decibels: Double): Words =
    Words("${decibels.toInt()} dB below", "${decibels.toInt()} dB leiser")

private fun quieterThanMusic(values: List<Double>): Words {
    val quietest = values.max().toInt()
    return Words("${values.size} amounts, up to $quietest dB down", "${values.size} Stärken, bis $quietest dB leiser")
}
