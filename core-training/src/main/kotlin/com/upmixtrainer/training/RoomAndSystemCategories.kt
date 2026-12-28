package com.upmixtrainer.training

import com.upmixtrainer.dsp.ClippingEffect
import com.upmixtrainer.dsp.EffectChain
import com.upmixtrainer.dsp.GainEffect
import com.upmixtrainer.dsp.LevelCompensation
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.OpenMicsEffect
import com.upmixtrainer.dsp.RoomModeEffect
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Words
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
 * Frequencies are ones that rooms resonate at and ordinary speakers still play.
 * Rooms have modes below 80 Hz too, but at an ordinary volume those are lost on
 * small speakers and close to the threshold of hearing on large ones.
 */
class RoomModeExercise : Exercise {

    override val id: String = "live-room-modes"
    override val titleKey: String = "category_room_modes_title"
    override val instructionKey: String = "instruction_room_modes"
    override val referenceLabel: Words = Words("Flat", "Neutral")
    override val processedLabel: Words = Words("In the room", "Im Raum")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule(nearMissCredit = 0.25)
    override val errorUnit: String = THIRD_OCTAVES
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
        val description: Words,
    )

    private val rungs = listOf(
        Rung(listOf(100.0, 250.0), 14.0, 24.0, Words("Two notes, far apart", "Zwei Töne, weit auseinander")),
        Rung(listOf(80.0, 160.0, 315.0), 14.0, 24.0, Words("Three notes, 1 octave apart", "Drei Töne, 1 Oktave Abstand")),
        Rung(listOf(80.0, 125.0, 200.0, 315.0), 14.0, 24.0, Words("Four notes, 2/3 octave apart", "Vier Töne, 2/3 Oktave Abstand")),
        Rung(listOf(80.0, 125.0, 200.0, 315.0), 11.0, 28.0, Words("Four, quieter", "Vier Töne, leiser")),
        Rung(listOf(100.0, 125.0, 160.0, 200.0, 250.0), 11.0, 28.0, Words("1/3 octave apart", "1/3 Oktave Abstand")),
        Rung(listOf(100.0, 125.0, 160.0, 200.0, 250.0), 9.0, 32.0, Words("1/3 octave apart, quieter", "1/3 Oktave Abstand, leiser")),
        Rung(listOf(100.0, 125.0, 160.0, 200.0, 250.0, 315.0), 8.0, 32.0, Words("Six modes, 8 dB", "Sechs Töne, 8 dB")),
        Rung(listOf(100.0, 112.0, 125.0, 140.0, 160.0, 180.0), 8.0, 32.0, Words("1/6 octave apart, 8 dB", "1/6 Oktave Abstand, 8 dB")),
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
            title = rung.description,
        )
    }

    private fun rungFor(level: LevelDefinition): Rung =
        rungs.getOrElse(level.level - 1) { rungs.first() }

    override fun formatValue(value: Double): Words = ThirdOctave.format(value)

    override fun error(chosen: Double, correct: Double): Double =
        abs(kotlin.math.ln(chosen / correct) / kotlin.math.ln(2.0)) * 3.0

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val rung = rungFor(level)
        return compensated(compensateLevel) { RoomModeEffect(frequencyHz = value, gainDb = rung.gainDb, q = rung.q) }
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
 * It plays on voices: a finished mix never went through one microphone, and
 * everybody knows what a voice should sound like.
 *
 * The answer is a count rather than an amount because that is the decision:
 * how many channels should be down. Guessing "some wash" changes nothing;
 * knowing that four mics are open that need not be is an action.
 */
class StageWashExercise : Exercise {

    override val id: String = "live-stage-wash"
    override val titleKey: String = "category_stage_wash_title"
    override val instructionKey: String = "instruction_stage_wash"
    override val referenceLabel: Words = Words("One mic", "Ein Mikrofon")
    override val processedLabel: Words = Words("The stage", "Die Bühne")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule(nearMissCredit = 0.3)
    override val errorUnit: String = "mics"

    override val materialPreference: MaterialPreference = MaterialPreference.BROADBAND

    /** Level rises with every added mic, so it must be taken back out. */
    override val levelCompensationAvailable: Boolean = true

    /** How many mics, and how much further down than usual the extra ones are. */
    private class Rung(val counts: List<Double>, val spillDb: Double, val description: Words)

    /**
     * The reference is a single microphone, so a "one mic" answer would be the
     * reference itself: nothing to hear and nothing to decide. Counts start at two.
     *
     * Counts that differ by one mic only do so audibly at the bottom: the
     * eighth adds half a decibel. So harder means quieter spill, not closer
     * counts, and at the end only whether there is any.
     */
    private val rungs = listOf(
        Rung(listOf(2.0, 8.0), 0.0, Words("2 or 8 mics", "2 oder 8 Mikrofone")),
        Rung(listOf(2.0, 4.0, 8.0), 0.0, Words("Three counts, 2 to 8 mics", "Drei Anzahlen, 2 bis 8 Mikrofone")),
        Rung(listOf(2.0, 3.0, 5.0, 8.0), 0.0, Words("Four counts, 2 to 8 mics", "Vier Anzahlen, 2 bis 8 Mikrofone")),
        Rung(listOf(2.0, 3.0, 5.0, 8.0), -1.0, Words("Four counts, less spill", "Vier Anzahlen, weniger Übersprechen")),
        Rung(listOf(2.0, 3.0, 5.0, 8.0), -2.5, Words("Four counts, little spill", "Vier Anzahlen, wenig Übersprechen")),
        Rung(listOf(2.0, 3.0, 5.0, 8.0), -4.0, Words("Four counts, faint spill", "Vier Anzahlen, sehr wenig Übersprechen")),
        Rung(listOf(2.0, 3.0), -3.0, Words("Which of two has a second mic", "Wo ist ein zweites Mikrofon offen?")),
        Rung(listOf(2.0, 3.0), -5.0, Words("Which of two, faint spill", "Wo ist eins offen? Sehr wenig Übersprechen")),
    )

    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= 7) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override val levels: List<LevelDefinition> = rungs.mapIndexed { index, rung ->
        LevelDefinition(
            level = index + 1,
            optionValues = rung.counts,
            materialDifficulty = when {
                index < 3 -> MaterialDifficulty.EASY
                index < 6 -> MaterialDifficulty.MEDIUM
                else -> MaterialDifficulty.HARD
            },
            parameter = rung.spillDb,
            title = rung.description,
        )
    }

    override fun formatValue(value: Double): Words {
        val count = value.toInt()
        return if (count == 1) Words("1 mic", "1 Mikrofon") else Words("$count mics", "$count Mikrofone")
    }

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        // One stage for every count: three mics are the two there were and one
        // more, so a higher count is always more spill.
        return compensated(compensateLevel) {
            OpenMicsEffect(micCount = value.toInt(), seed = STAGE, spillDb = level.parameter ?: 0.0)
        }
    }

    private companion object {
        /** A stage on which every count asked about adds at least 3 dB of spill to the one before. */
        const val STAGE = 180
    }
}

/** What [create] makes, brought back to the level it started from if asked. */
private fun compensated(compensate: Boolean, create: () -> StereoEffect): StereoEffect =
    if (!compensate) create()
    else EffectChain(listOf(create(), GainEffect(LevelCompensation.measureGainDb(create(), REFERENCE_SAMPLE_RATE))))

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
    override val referenceLabel: Words = Words("Clean", "Sauber")
    override val processedLabel: Words = Words("Driven", "Übersteuert")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY, TaskType.DISCRIMINATE)
    override val scoringRule: ScoringRule = ScoringRule(nearMissCredit = 0.3)
    override val errorUnit: String = "dB"
    override val materialPreference: MaterialPreference = MaterialPreference.TRANSIENT_RICH

    /** The effect restores level itself, so there is nothing left to compensate. */
    override val levelCompensationAvailable: Boolean = false

    private val ladder = listOf(
        // Less than this into clipping, some tracks have no peak that shows it.
        listOf(2.0, 12.0),
        listOf(2.0, 6.0, 12.0),
        listOf(2.0, 5.0, 8.0, 12.0),
        listOf(2.0, 4.0, 7.0, 10.0),
        listOf(2.0, 3.5, 5.5, 8.0),
        listOf(2.0, 3.0, 4.5, 6.0),
        listOf(2.0, 3.0, 4.0, 5.0),
        listOf(1.5, 2.5, 3.5, 4.5),
    )

    /**
     * Below this rung the question becomes "is anything wrong at all".
     *
     * A decibel or two into clipping touches only the highest peaks.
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
            title = formatValue(values.min()).let { smallest ->
                if (index + 1 >= discriminationFromLevel) Words("Which of two has it, ", "Wo ist es zu hören? ") + smallest
                else Words("${values.size} amounts, down to ", "${values.size} Stärken, bis ") + smallest
            },
        )
    }

    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= discriminationFromLevel) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override fun formatValue(value: Double): Words =
        decibels(value) + Words(" in", " drüber")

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
    override val asksAboutLoudness: Boolean = true
    override val instructionKey: String = "instruction_level_match"
    override val referenceLabel: Words = Words("Reference", "Original")
    override val processedLabel: Words = Words("Changed", "Verändert")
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
            title = Words("Down to ", "Bis hinunter zu ") + decibels(values.minOf(::abs)),
        )
    }

    override fun taskTypeFor(level: LevelDefinition): TaskType =
        if (level.level >= discriminationFromLevel) TaskType.DISCRIMINATE else TaskType.IDENTIFY

    override fun formatValue(value: Double): Words {
        val sign = if (value > 0) "+" else "\u2212"
        return Words.same(sign) + decibels(abs(value))
    }

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = GainEffect(gainDb = value)
}

