package com.upmixtrainer.training

import com.upmixtrainer.dsp.CompressorEffect
import com.upmixtrainer.dsp.InterchannelDelayEffect
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.InterchannelLevelEffect
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.dsp.StereoWidthEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Category 6: interchannel level difference (pan).
 *
 * Values are the right-minus-left level difference in dB, and every option is
 * a real offset. An earlier version offered "Centre (0 dB)" as an answer, which
 * made a third of level-1 trials bit-identical between A and B; the listener
 * heard nothing and reasonably concluded the effect was broken.
 *
 * The ladder gets harder by halving the spacing, not by adding a null option.
 */
class InterchannelLevelExercise : Exercise {

    override val id: String = "cat06-interchannel-level"
    override val titleKey: String = "category_interchannel_level_title"
    override val instructionKey: String = "instruction_interchannel_level"
    override val referenceLabel: Words = Words("Centred", "Mittig")
    override val processedLabel: Words = Words("Panned", "Verschoben")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = "dB"

    // Pan is judged from where the image sits, which needs real stereo content
    // rather than a near-mono passage.
    override val materialPreference: MaterialPreference = MaterialPreference.STEREO_RICH

    override val levels: List<LevelDefinition> = listOf(
        LevelDefinition(1, listOf(-12.0, 12.0), MaterialDifficulty.EASY, title = Words("Hard left or right", "Ganz links oder ganz rechts")),
        LevelDefinition(2, listOf(-12.0, -6.0, 6.0, 12.0), MaterialDifficulty.EASY, title = Words("Four positions", "Vier Positionen")),
        LevelDefinition(3, listOf(-9.0, -6.0, -3.0, 3.0, 6.0, 9.0), MaterialDifficulty.EASY, title = Words("3 dB steps", "3-dB-Schritte")),
        LevelDefinition(4, listOf(-6.0, -4.0, -2.0, 2.0, 4.0, 6.0), MaterialDifficulty.MEDIUM, title = Words("2 dB steps", "2-dB-Schritte")),
        LevelDefinition(5, listOf(-3.0, -2.0, -1.0, 1.0, 2.0, 3.0), MaterialDifficulty.MEDIUM, title = Words("1 dB steps", "1-dB-Schritte")),
        LevelDefinition(6, listOf(-2.0, -1.5, -1.0, -0.5, 0.5, 1.0, 1.5, 2.0), MaterialDifficulty.MEDIUM, title = Words("0.5 dB steps", "0,5-dB-Schritte")),
        LevelDefinition(7, listOf(-1.0, -0.75, -0.5, -0.25, 0.25, 0.5, 0.75, 1.0), MaterialDifficulty.HARD, title = Words("0.25 dB steps", "0,25-dB-Schritte")),
        LevelDefinition(8, listOf(-0.5, -0.4, -0.3, -0.2, -0.1, 0.1, 0.2, 0.3, 0.4, 0.5), MaterialDifficulty.HARD, title = Words("0.1 dB steps", "0,1-dB-Schritte")),
    )

    /**
     * The last rung asks whether the image moved at all.
     *
     * A tenth of a decibel of interchannel difference is around the threshold
     * for a shift in a phantom image. Offering ten graded answers there is
     * asking for a guess, so the top rung becomes a two-interval forced choice.
     */
    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= 8) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override fun formatValue(value: Double): Words =
        // Right and left start with the same letters in German.
        Words.figure(if (value > 0.0) "R +${trim(value)} dB" else "L +${trim(-value)} dB")

    private fun trim(value: Double): String =
        if (value == value.roundToInt().toDouble()) value.roundToInt().toString() else value.toString()

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = InterchannelLevelEffect(value)
}

/**
 * Category 7: interchannel delay, the precedence (Haas) cue.
 *
 * Values are in microseconds. The ladder walks from clearly audible echo-like
 * delays down towards the roughly 10 to 20 us localisation threshold.
 */
class InterchannelDelayExercise : Exercise {

    override val id: String = "cat07-interchannel-delay"
    override val titleKey: String = "category_interchannel_delay_title"
    override val instructionKey: String = "instruction_interchannel_delay"
    override val referenceLabel: Words = Words("Aligned", "Gleichzeitig")
    override val processedLabel: Words = Words("Delayed", "Verzögert")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = "us"

    override val materialPreference: MaterialPreference = MaterialPreference.STEREO_RICH

    override val levels: List<LevelDefinition> = listOf(
        // The ladder follows the three perceptual regions, which are three
        // different tasks that happen to share one control.
        //
        // Above roughly 30 ms the delay is a distinct repeat and can simply be
        // counted. Between about 1 and 30 ms it is fused with the original —
        // no separate echo — and the only cue is the comb filtering it causes,
        // which is a timbral judgement that varies enormously with material.
        // Below 1 ms the image is already fully collapsed to the early side,
        // so extra delay no longer moves it and the cue is pure position.
        //
        // That means difficulty is *not* monotonic in delay time: naming 3 ms
        // against 10 ms is harder than hearing a 300 microsecond shift,
        // because position is an immediate cue and comb filtering is not. The
        // hardest rungs are therefore the middle ones, and the shortest delays
        // are asked as detection rather than identification.
        LevelDefinition(1, listOf(-100_000.0, 100_000.0), MaterialDifficulty.EASY, title = Words("100 ms slapback, left or right", "Echo nach 100 ms, links oder rechts")),
        LevelDefinition(2, listOf(-100_000.0, -30_000.0, 30_000.0, 100_000.0), MaterialDifficulty.EASY, title = Words("30 and 100 ms, distinct repeats", "30 und 100 ms, deutliches Echo")),
        LevelDefinition(3, listOf(-100_000.0, -30_000.0, -10_000.0, 10_000.0, 30_000.0, 100_000.0), MaterialDifficulty.EASY, title = Words("10 to 100 ms", "10 bis 100 ms")),
        LevelDefinition(4, listOf(-30_000.0, -10_000.0, -3000.0, 3000.0, 10_000.0, 30_000.0), MaterialDifficulty.MEDIUM, title = Words("3 to 30 ms, echo turning into colour", "3 bis 30 ms, aus Echo wird Klangfarbe")),
        LevelDefinition(5, listOf(-10_000.0, -3000.0, -1000.0, 1000.0, 3000.0, 10_000.0), MaterialDifficulty.MEDIUM, title = Words("1 to 10 ms, comb filtering only", "1 bis 10 ms, nur noch Klangfarbe")),
        LevelDefinition(6, listOf(-3000.0, -1000.0, -300.0, 300.0, 1000.0, 3000.0), MaterialDifficulty.HARD, title = Words("0.3 to 3 ms, colour into position", "0,3 bis 3 ms, aus Klangfarbe wird Richtung")),
        LevelDefinition(7, listOf(-300.0, 300.0), MaterialDifficulty.HARD, title = Words("300 \u00b5s: is the image off centre at all", "300 \u00b5s: Ist der Klang überhaupt aus der Mitte?")),
        LevelDefinition(8, listOf(-100.0, 100.0), MaterialDifficulty.HARD, title = Words("100 \u00b5s, near the threshold", "100 \u00b5s, kaum noch hörbar")),
    )

    /**
     * The last two rungs ask whether anything moved, not by how much.
     *
     * At a few hundred microseconds there is no echo and no timbre change to
     * grade — only a slight lean in the image. Asking for a value there would
     * be asking the listener to guess; a two-interval forced choice asks the
     * question that actually has an answer.
     */
    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= 7) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override fun formatValue(value: Double): Words {
        val side = if (value > 0.0) "R" else "L"
        val magnitude = abs(value)
        val delay = Words.figure(
            if (magnitude >= 1000.0) "${((magnitude / 100.0).roundToInt() / 10.0).toString().removeSuffix(".0")} ms"
            else "${magnitude.roundToInt()} \u00b5s",
        )
        return Words("$side lags ${delay.en}", "$side ${delay.de} später")
    }

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = InterchannelDelayEffect(
        delayMicroseconds = value,
        // The default 50 ms line would silently clamp the slapback rungs, so
        // the two longest delays would have sounded identical. Sized from the
        // ladder rather than hard-coded, so extending the ladder cannot
        // reintroduce that.
        maxDelayMilliseconds = MAX_DELAY_MS,
    )

    private companion object {
        /** Longest delay any rung asks for, with a little room above it. */
        val MAX_DELAY_MS = 120.0
    }
}

/**
 * Category 8: stereo width / decorrelation.
 *
 * Values are the mid/side ratio: 0.0 mono, 1.0 unchanged, 2.0 very wide. The
 * effect is energy-normalised, so the listener must judge image size rather
 * than level.
 *
 * 1.0 is excluded from every ladder because it is the identity: it would leave
 * A and B identical.
 */
class StereoWidthExercise : Exercise {

    override val id: String = "cat08-width"
    override val titleKey: String = "category_width_title"
    override val instructionKey: String = "instruction_width"
    override val referenceLabel: Words = Words.same("Original")
    override val processedLabel: Words = Words("Processed", "Bearbeitet")
    // IDENTIFY only. A match control for width was declared here once but
    // never implemented, which meant the exercise advertised a mode the
    // engine could never produce.
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = "width"

    override val materialPreference: MaterialPreference = MaterialPreference.STEREO_RICH

    override val levels: List<LevelDefinition> = listOf(
        LevelDefinition(1, listOf(0.0, 2.0), MaterialDifficulty.EASY, title = Words("Mono or very wide", "Mono oder sehr breit")),
        LevelDefinition(2, listOf(0.0, 0.5, 1.5, 2.0), MaterialDifficulty.EASY, title = Words("Four widths", "Vier Breiten")),
        LevelDefinition(3, listOf(0.0, 0.25, 0.5, 0.75, 1.5, 2.0), MaterialDifficulty.EASY, title = Words("Narrow side detail", "Feine Stufen im Schmalen")),
        LevelDefinition(4, listOf(0.4, 0.6, 0.8, 1.2, 1.4, 1.6), MaterialDifficulty.MEDIUM, title = Words("20 % steps", "20-%-Schritte")),
        LevelDefinition(5, listOf(0.6, 0.7, 0.8, 0.9, 1.1, 1.2, 1.3, 1.4), MaterialDifficulty.MEDIUM, title = Words("10 % steps", "10-%-Schritte")),
        LevelDefinition(6, listOf(0.75, 0.8, 0.85, 0.9, 0.95, 1.05, 1.1, 1.15, 1.2), MaterialDifficulty.MEDIUM, title = Words("5 % steps", "5-%-Schritte")),
        LevelDefinition(7, listOf(0.85, 0.9, 0.95, 1.05, 1.1, 1.15), MaterialDifficulty.HARD, title = Words("Close to unchanged", "Fast unverändert")),
        LevelDefinition(8, listOf(0.9, 0.94, 0.97, 1.03, 1.06, 1.1), MaterialDifficulty.HARD, title = Words("3 % steps", "3-%-Schritte")),
    )

    override fun formatValue(value: Double): Words = when {
        value == 0.0 -> Words.same("Mono")
        value < 1.0 -> Words("Narrow", "Schmal") + " ${(value * 100).roundToInt()} %"
        else -> Words("Wide", "Breit") + " ${(value * 100).roundToInt()} %"
    }

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = StereoWidthEffect(value)
}

/**
 * Category 13: dynamics.
 *
 * The hidden parameter is the ratio at a fixed threshold; makeup gain restores
 * the level so the listener trains on "pumping" and density rather than on
 * loudness.
 *
 * A ratio of 1.0 is excluded because it is no compression at all.
 */
class DynamicsExercise : Exercise {

    override val id: String = "cat13-dynamics"
    override val titleKey: String = "category_dynamics_title"
    override val instructionKey: String = "instruction_dynamics"
    override val referenceLabel: Words = Words("Uncompressed", "Unkomprimiert")
    override val processedLabel: Words = Words("Compressed", "Komprimiert")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = ":1"
    override val levelCompensationAvailable: Boolean = true

    // Compression is only audible where the level actually moves. On a
    // sustained pad even a 20:1 ratio is inaudible, so questions must start in
    // a passage with peaks and decays or the exercise is unanswerable rather
    // than merely hard.
    override val materialPreference: MaterialPreference = MaterialPreference.TRANSIENT_RICH

    private val thresholdDb = -30.0
    private val attackMs = 5.0

    override val levels: List<LevelDefinition> = listOf(
        LevelDefinition(1, listOf(2.0, 20.0), MaterialDifficulty.EASY, 50.0, Words("Gentle or crushed", "Sanft oder platt gedrückt")),
        LevelDefinition(2, listOf(2.0, 4.0, 20.0), MaterialDifficulty.EASY, 50.0, Words("Three ratios", "Drei Stärken")),
        LevelDefinition(3, listOf(1.5, 2.0, 4.0, 8.0, 20.0), MaterialDifficulty.EASY, 100.0, Words("Five ratios", "Fünf Stärken")),
        LevelDefinition(4, listOf(1.5, 2.0, 3.0, 4.0, 8.0), MaterialDifficulty.MEDIUM, 100.0, Words("Closer ratios", "Stärken dichter beieinander")),
        LevelDefinition(5, listOf(1.25, 1.5, 2.0, 2.5, 3.0, 4.0), MaterialDifficulty.MEDIUM, 200.0, Words("Slower release", "Lässt langsamer los")),
        LevelDefinition(6, listOf(1.2, 1.4, 1.6, 2.0, 2.5, 3.0), MaterialDifficulty.MEDIUM, 200.0, Words("Fine ratios", "Feine Stufen")),
        LevelDefinition(7, listOf(1.1, 1.2, 1.4, 1.6, 1.8, 2.0), MaterialDifficulty.HARD, 400.0, Words("Very gentle", "Sehr sanft")),
        LevelDefinition(8, listOf(1.05, 1.1, 1.2, 1.3, 1.5), MaterialDifficulty.HARD, 400.0, Words("Near transparent", "Fast nicht zu hören")),
    )

    /**
     * The top rung asks whether the compressor is working at all.
     *
     * A ratio of 1.05:1 is barely processing. Grading it against 1.1:1 is
     * guesswork; detecting that anything is happening is a real question.
     */
    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= 8) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override fun formatValue(value: Double): Words = Words.figure("${trim(value)}:1")

    private fun trim(value: Double): String =
        if (value == value.roundToInt().toDouble()) value.roundToInt().toString() else value.toString()

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val releaseMs = level.parameter ?: 100.0
        val compressor = CompressorEffect(
            thresholdDb = thresholdDb,
            ratio = value,
            attackMs = attackMs,
            releaseMs = releaseMs,
        )
        if (!compensateLevel) return compressor

        // Makeup is derived from the static curve at the programme level rather
        // than measured, because the measurement signal (pink noise) has a very
        // different crest factor from music and would over-compensate.
        compressor.makeupDb = -compressor.gainReductionDb(PROGRAMME_LEVEL_DBFS)
        return compressor
    }

    private companion object {
        /** Nominal RMS of normalised programme material (FR-19). */
        const val PROGRAMME_LEVEL_DBFS = -20.0
    }
}



