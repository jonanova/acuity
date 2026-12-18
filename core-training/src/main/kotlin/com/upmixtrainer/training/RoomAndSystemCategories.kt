package com.upmixtrainer.training

import com.upmixtrainer.dsp.ClippingEffect
import com.upmixtrainer.dsp.GainEffect
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.OpenMicsEffect
import com.upmixtrainer.dsp.RoomModeEffect
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.media.MaterialDifficulty
import kotlin.math.abs

/**
 * Room modes: which low frequency is the room ringing at.
 *
 * Not a measurement task. Measuring a room is a job for a microphone and a
 * sweep, and no listening trainer should pretend otherwise. What transfers is
 * the ear part: walking into a hall, hearing one note boom and hang on, and
 * knowing roughly where it is before opening a laptop. That is what tells you
 * whether to move the subs, retune the crossover or reach for a filter.
 *
 * Frequencies are the ones rooms of usable size actually resonate at. A 40 Hz
 * mode means a hall around 4 m in its shortest dimension; 200 Hz means a small
 * room or a corner.
 */
class RoomModeExercise : Exercise {

    override val id: String = "live-room-modes"
    override val titleKey: String = "category_room_modes_title"
    override val instructionKey: String = "instruction_room_modes"
    override val referenceLabel: String = "Flat"
    override val processedLabel: String = "In the room"
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule(nearMissCredit = 0.25)
    override val errorUnit: String = "steps"
    override val optionsAreFrequencies: Boolean = true
    override val levelCompensationAvailable: Boolean = true

    /** Bass-heavy programme, or there is nothing to excite the mode. */
    override val materialPreference: MaterialPreference = MaterialPreference.BROADBAND

    /**
     * Modes get closer together as levels rise, and the boost comes down.
     *
     * The gain matters as much as the spacing: a 14 dB mode is a fault anyone
     * can hear, while 6 dB is the one that quietly ruins a mix for a whole show
     * without ever announcing itself.
     */
    private data class Rung(
        val frequencies: List<Double>,
        val gainDb: Double,
        val q: Double,
        val description: String,
    )

    private val rungs = listOf(
        Rung(listOf(50.0, 125.0), 14.0, 24.0, "Two modes, an octave and a half apart"),
        Rung(listOf(40.0, 80.0, 160.0), 14.0, 24.0, "Three modes, octave spacing"),
        Rung(listOf(50.0, 80.0, 125.0, 200.0), 12.0, 28.0, "Four modes"),
        Rung(listOf(40.0, 63.0, 100.0, 160.0), 12.0, 28.0, "Four, two-thirds of an octave"),
        Rung(listOf(50.0, 63.0, 80.0, 100.0, 125.0), 10.0, 32.0, "Third-octave spacing"),
        Rung(listOf(63.0, 80.0, 100.0, 125.0, 160.0), 9.0, 36.0, "Third-octave, quieter"),
        Rung(listOf(50.0, 63.0, 80.0, 100.0, 125.0, 160.0), 7.0, 40.0, "Six modes, 7 dB"),
        Rung(listOf(63.0, 71.0, 80.0, 90.0, 100.0, 112.0), 6.0, 44.0, "Sixth-octave, 6 dB"),
    )

    override val levels: List<LevelDefinition> = rungs.mapIndexed { index, rung ->
        LevelDefinition(
            level = index + 1,
            optionValues = rung.frequencies,
            materialDifficulty = when {
                index < 3 -> MaterialDifficulty.EASY
                index < 6 -> MaterialDifficulty.MEDIUM
                else -> MaterialDifficulty.HARD
            },
            parameter = rung.gainDb,
            name = rung.description,
        )
    }

    private fun rungFor(level: LevelDefinition): Rung =
        rungs.getOrElse(level.level - 1) { rungs.first() }

    override fun formatValue(value: Double): String = ThirdOctave.format(value)

    override fun error(chosen: Double, correct: Double): Double =
        abs(kotlin.math.ln(chosen / correct) / kotlin.math.ln(2.0)) * 3.0

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val rung = rungFor(level)
        return RoomModeEffect(frequencyHz = value, gainDb = rung.gainDb, q = rung.q)
    }
}

/**
 * Stage wash: how many microphones are open.
 *
 * Every extra open mic picks up the same source again, later and quieter, and
 * the sum combs. The voice goes hollow and distant, intelligibility drops and
 * gain before feedback goes with it — but nothing sounds broken, so the cause
 * is easy to miss and easy to blame on the PA.
 *
 * The answer is a count rather than an amount because that is the decision:
 * how many channels should be down. Guessing "some wash" changes nothing;
 * knowing that four mics are open that need not be is an action.
 */
class StageWashExercise : Exercise {

    override val id: String = "live-stage-wash"
    override val titleKey: String = "category_stage_wash_title"
    override val instructionKey: String = "instruction_stage_wash"
    override val referenceLabel: String = "One mic"
    override val processedLabel: String = "The stage"
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule(nearMissCredit = 0.3)
    override val errorUnit: String = "mics"

    /** Speech and close-mic sources are what this actually happens to. */
    override val materialPreference: MaterialPreference = MaterialPreference.BROADBAND

    /** Level rises with every added mic, so it must be taken back out. */
    override val levelCompensationAvailable: Boolean = true

/**
 * The reference is a single microphone, so a "one mic" answer would be the
 * reference itself: nothing to hear and nothing to decide. Counts start at two.
 */
    private val ladder = listOf(
        listOf(2.0, 8.0),
        listOf(2.0, 4.0, 8.0),
        listOf(2.0, 3.0, 5.0, 8.0),
        listOf(2.0, 3.0, 4.0, 6.0),
        listOf(3.0, 4.0, 5.0, 6.0),
        listOf(2.0, 3.0, 4.0, 5.0, 6.0),
        listOf(3.0, 4.0, 5.0, 6.0, 7.0),
        listOf(4.0, 5.0, 6.0, 7.0, 8.0),
    )

    override val levels: List<LevelDefinition> = ladder.mapIndexed { index, values ->
        LevelDefinition(
            level = index + 1,
            optionValues = values,
            materialDifficulty = when {
                index < 3 -> MaterialDifficulty.EASY
                index < 6 -> MaterialDifficulty.MEDIUM
                else -> MaterialDifficulty.HARD
            },
            name = "${values.size} counts, ${values.min().toInt()} to ${values.max().toInt()} mics",
        )
    }

    override fun formatValue(value: Double): String {
        val count = value.toInt()
        return if (count == 1) "1 mic" else "$count mics"
    }

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        // Seeded from the count so a given answer always sounds the same
        // within a question, but different counts get different arrival
        // patterns rather than one pattern simply getting louder.
        return OpenMicsEffect(micCount = value.toInt(), seed = value.toInt() * 7919)
    }
}

/**
 * Distortion: how hard the system is being driven.
 *
 * Absent until now, which was a real gap: judging whether a rig is loud or
 * breaking is a nightly decision, and it is the one that decides whether you
 * turn it down or turn it up.
 *
 * Measured as decibels into clipping. See [ClippingEffect] for why that is the
 * honest unit rather than a percentage of total harmonic distortion.
 */
class DistortionExercise : Exercise {

    override val id: String = "dyn-distortion"
    override val titleKey: String = "category_distortion_title"
    override val instructionKey: String = "instruction_distortion"
    override val referenceLabel: String = "Clean"
    override val processedLabel: String = "Driven"
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule(nearMissCredit = 0.3)
    override val errorUnit: String = "dB"
    override val materialPreference: MaterialPreference = MaterialPreference.TRANSIENT_RICH

    /** The effect restores level itself, so there is nothing left to compensate. */
    override val levelCompensationAvailable: Boolean = false

    private val ladder = listOf(
        listOf(1.0, 12.0),
        listOf(1.0, 6.0, 12.0),
        listOf(1.0, 4.0, 8.0, 12.0),
        listOf(1.0, 3.0, 6.0, 9.0),
        listOf(0.5, 2.0, 4.0, 8.0),
        listOf(0.5, 1.5, 3.0, 6.0),
        listOf(0.5, 1.0, 2.0, 4.0),
        listOf(0.25, 0.75, 1.5, 3.0),
    )

    /**
     * Below this rung the question becomes "is anything wrong at all".
     *
     * A quarter of a decibel into clipping touches only the highest peaks.
     * Grading that is guesswork; detecting it is a real, answerable question.
     */
    private val discriminationFromLevel = 7

    override val levels: List<LevelDefinition> = ladder.mapIndexed { index, values ->
        LevelDefinition(
            level = index + 1,
            optionValues = values,
            materialDifficulty = when {
                index < 3 -> MaterialDifficulty.EASY
                index < 6 -> MaterialDifficulty.MEDIUM
                else -> MaterialDifficulty.HARD
            },
            name = "${values.size} amounts, down to ${values.min()} dB in",
        )
    }

    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= discriminationFromLevel) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override fun formatValue(value: Double): String =
        "${if (value < 1.0) "%.2f".format(value) else "%.1f".format(value)} dB in"

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = ClippingEffect(driveDb = value, hard = true)
}

/**
 * Level match: how much louder, and which way.
 *
 * The most basic listening skill there is, and it was missing. Every fader
 * move, every gain stage and every A/B comparison rests on it, and it is the
 * one that separates a trained ear from a confident one: most people are
 * reliable to about 1 dB on programme material and believe they are better.
 *
 * It is also the discipline behind every other category here. Louder is
 * reliably preferred, so an engineer who cannot detect a small level
 * difference will mistake it for an improvement — which is precisely why every
 * other exercise in this application compensates loudness.
 *
 * Signed, because direction is half the judgement. Answering "2 dB" when it was
 * 2 dB down is not a correct answer.
 */
class LevelMatchExercise : Exercise {

    override val id: String = "dyn-level-match"
    override val titleKey: String = "category_level_match_title"
    override val instructionKey: String = "instruction_level_match"
    override val referenceLabel: String = "A"
    override val processedLabel: String = "B"
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule(nearMissCredit = 0.25)
    override val errorUnit: String = "dB"
    override val materialPreference: MaterialPreference = MaterialPreference.ANY

    /**
     * Never compensated, for the only time in the application.
     *
     * Level is the thing being judged. Compensating it would remove the answer.
     */
    override val levelCompensationAvailable: Boolean = false

    private val ladder = listOf(
        // Starts as a direction-only question, which is the honest easy rung:
        // louder or quieter, no magnitude.
        listOf(-6.0, 6.0),
        listOf(-6.0, -3.0, 3.0, 6.0),
        listOf(-4.0, -2.0, 2.0, 4.0),
        listOf(-3.0, -1.5, 1.5, 3.0),
        listOf(-2.0, -1.0, 1.0, 2.0),
        listOf(-1.5, -0.75, 0.75, 1.5),
        // Below about half a decibel on programme material the answer stops
        // being a magnitude and becomes "can you tell at all". Three tenths of
        // a decibel is around the best a trained listener manages on music;
        // going lower would be unanswerable rather than merely hard.
        listOf(-1.0, -0.5, 0.5, 1.0),
        listOf(-0.6, -0.3, 0.3, 0.6),
    )

    private val discriminationFromLevel = 7

    override val levels: List<LevelDefinition> = ladder.mapIndexed { index, values ->
        LevelDefinition(
            level = index + 1,
            optionValues = values,
            materialDifficulty = when {
                index < 3 -> MaterialDifficulty.EASY
                index < 6 -> MaterialDifficulty.MEDIUM
                else -> MaterialDifficulty.HARD
            },
            name = "down to ${values.minOf { abs(it) }} dB",
        )
    }

    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= discriminationFromLevel) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override fun formatValue(value: Double): String {
        val sign = if (value > 0) "+" else "\u2212"
        val magnitude = abs(value)
        val text = if (magnitude < 1.0) "%.2f".format(magnitude) else "%.1f".format(magnitude)
        return "$sign$text dB"
    }

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = GainEffect(gainDb = value)
}

