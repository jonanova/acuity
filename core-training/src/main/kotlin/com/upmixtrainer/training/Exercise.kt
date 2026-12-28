package com.upmixtrainer.training

import com.upmixtrainer.dsp.MagnitudeResponse
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.ResponseCurve
import com.upmixtrainer.dsp.ResponseGrid
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.ProgramMaterial
import kotlin.math.abs
import kotlin.random.Random

/** Task types from section 5.1 of the specification. */
enum class TaskType {
    /** Hear A and B, pick the hidden setting from a list. */
    IDENTIFY,

    /** Adjust a control until B matches a target. */
    MATCH,

    /** Decide which of two or three presentations differs. */
    DISCRIMINATE,
}

/** The two presentations of a question that asks which one has the change. */
val FIRST = Words("First", "Erstes")
val SECOND = Words("Second", "Zweites")

/** One selectable value in an [Question]. */
data class AnswerOption(
    /** Machine-readable value, e.g. the cutoff in Hz. */
    val value: Double,
    /** What the listener sees, e.g. "1 kHz". */
    val label: Words,
    /**
     * Short badge printed on the option's response curve, e.g. "1", "2", "-1".
     *
     * Desktop trainers label candidate curves with a number and ask the listener
     * to pick the number. Keeping the badge separate from [label] lets the plot
     * stay uncluttered while the answer list stays readable.
     */
    val badge: String,
)

/**
 * A single question put to the listener.
 *
 * [correctIndex] indexes [options]. The effect is carried with the question so
 * the session engine never has to know what a category does.
 */
data class Question(
    val index: Int,
    val taskType: TaskType,
    val options: List<AnswerOption>,
    val correctIndex: Int,
    val effect: StereoEffect,
    val level: Int,
    val materialDifficulty: MaterialDifficulty,
    /**
     * For two-interval questions: true when the processed audio is the first
     * presentation rather than the second.
     */
    val presentationSwapped: Boolean = false,
    /**
     * For match questions: the value the listener is trying to find, and the
     * range of the control they are given.
     */
    val matchTarget: Double? = null,
    val matchRange: ClosedFloatingPointRange<Double>? = null,
    /** How close counts as correct, in the category's own error unit. */
    val matchTolerance: Double = 0.0,
) {
    val correctOption: AnswerOption get() = options[correctIndex]

    /**
     * The value that was correct, whichever kind of question this is.
     *
     * A match question carries its answer in [matchTarget] and may have no
     * options at all, so reading [correctOption] on one throws. Anything that
     * can be handed either kind of question should use this instead.
     */
    val correctValue: Double?
        get() = if (isMatch) matchTarget else options.getOrNull(correctIndex)?.value

    /** True when the listener is choosing between presentations, not values. */
    val isDiscrimination: Boolean get() = taskType == TaskType.DISCRIMINATE

    /** True when the listener adjusts a control rather than picking an option. */
    val isMatch: Boolean get() = taskType == TaskType.MATCH
}

/** What the listener answered, and how it scored. */
data class AnsweredQuestion(
    val question: Question,
    val chosenIndex: Int,
    val responseTimeMs: Long,
    val score: Double,
) {
    val chosenOption: AnswerOption get() = question.options[chosenIndex]
    val isCorrect: Boolean get() = chosenIndex == question.correctIndex
    /** Distance in ladder steps between the chosen and the correct option. */
    val stepError: Int get() = kotlin.math.abs(chosenIndex - question.correctIndex)
}

/**
 * Scoring rule (FR-10).
 *
 * Exact hits always score 1.0. Near misses optionally score partial credit,
 * which keeps beginners engaged at fine spacings without making the level
 * ladder meaningless.
 */
class ScoringRule(
    val nearMissCredit: Double = 0.0,
    val nearMissSteps: Int = 1,
) {
    fun score(chosenIndex: Int, correctIndex: Int): Double {
        val error = kotlin.math.abs(chosenIndex - correctIndex)
        return when {
            error == 0 -> 1.0
            nearMissCredit > 0.0 && error <= nearMissSteps -> nearMissCredit
            else -> 0.0
        }
    }

    /** Whether an answer counts as "correct" for the adaptive ladder. */
    fun countsAsCorrect(chosenIndex: Int, correctIndex: Int): Boolean = chosenIndex == correctIndex
}

/**
 * One rung of a category's difficulty ladder.
 *
 * Difficulty is raised by narrowing [optionValues] (more options, closer
 * together), by reducing the size of the effect, and by moving to harder
 * programme material. A category declares its rungs; the engine does not
 * invent them.
 *
 * Every option must audibly change the sound. An identity option ("no change")
 * makes a question unanswerable: the listener hears nothing between A and B and
 * cannot tell "nothing was applied" from "I cannot hear it yet". This is
 * enforced by `AudibleDifferenceTest`.
 */
data class LevelDefinition(
    val level: Int,
    val optionValues: List<Double>,
    val materialDifficulty: MaterialDifficulty = MaterialDifficulty.EASY,
    /** Optional per-level parameter, e.g. filter slope or EQ gain. */
    val parameter: Double? = null,
    /** The [name], with [TONES] in place of the number of tones to choose from. */
    private val title: Words = Words.NONE,
) {
    /**
     * Short description of what changes at this rung, e.g. "2 boosts".
     * Shown next to the level number so the listener knows what got harder.
     * It counts the tones that are really offered: [ProfileFilter] may leave some out.
     */
    val name: Words
        get() {
            // Louder and quieter are two answers about one tone.
            val tones = optionValues.distinctBy { abs(it) }.size.toString()
            return Words(title.en.replace(TONES, tones), title.de.replace(TONES, tones))
        }

    companion object {
        const val TONES = "#"
    }
}

/**
 * A training category.
 *
 * Adding a category means implementing this interface and registering it
 * (FR-1). No engine or UI change is required, which is the O5 maintainability
 * objective.
 */
interface Exercise {

    val id: String

    /** Localisation key for the category title. */
    val titleKey: String

    /**
     * What to call the unprocessed and processed paths in the UI.
     *
     * "Flat" and "EQ" say far more to a listener than "A" and "B", and the
     * right words differ per category: a width exercise wants "Original" and
     * "Processed", not "Flat" and "EQ".
     */
    val referenceLabel: Words get() = Words("Reference", "Original")
    val processedLabel: Words get() = Words("Changed", "Verändert")

    /** One-line instruction shown beside the plot. */
    val instructionKey: String get() = "instruction_generic"

    /**
     * Material this exercise generates for itself, or null to use the tracks
     * the listener supplied.
     *
     * Most categories process the user's own music, which is what makes the
     * training transfer. A few cannot: judging whether one channel of a mix is
     * audible needs the separate channels, and a finished stereo master no
     * longer has them. Those exercises build their own material instead of
     * asking the user to find multitrack stems.
     */
    fun buildMaterial(sampleRate: Int, random: Random): ProgramMaterial? = null

    /**
     * The kind of passage this exercise needs to be answerable.
     *
     * Declaring it here rather than hard-coding a rule in the session engine
     * means a new category states its own requirement and the engine does not
     * have to know why.
     */
    val materialPreference: MaterialPreference get() = MaterialPreference.ANY

    val taskTypes: Set<TaskType>

    val levels: List<LevelDefinition>

    val scoringRule: ScoringRule

    /**
     * Whether processing changes loudness enough to be an unintended cue, and
     * therefore needs level compensation (FR-9).
     */
    val levelCompensationAvailable: Boolean get() = false

    /** Whether the listener is asked about loudness itself, so that it must not be matched. */
    val asksAboutLoudness: Boolean get() = false

    /** Formats a raw parameter value for display, e.g. 1000.0 -> "1 kHz". */
    fun formatValue(value: Double): Words

    /**
     * Badge for the option at [index]. The default is a 1-based ordinal;
     * categories with signed options override it to produce "+1" / "-1" pairs.
     */
    fun badgeFor(index: Int, value: Double, level: LevelDefinition): String = (index + 1).toString()

    /**
     * True when the exercise renders both the reference and the processed
     * version itself, instead of the processed version being derived from the
     * reference by an effect.
     *
     * Needed where the difference cannot be expressed as processing applied to
     * a finished signal. Moving one channel''s fader is the clear case: once
     * the channels are summed, nothing done to the stereo master can single one
     * of them out again.
     */
    val suppliesOwnComparison: Boolean get() = false

    /**
     * Whether [LevelDefinition.optionValues] are frequencies in Hz.
     *
     * Used to decide whether a listening profile can narrow the ladder; see
     * [ProfileFilter].
     */
    val optionsAreFrequencies: Boolean get() = false

    /**
     * Task type used at a given rung.
     *
     * Some categories change task as they get harder. Asking "how much
     * reverberation" stops being meaningful near the threshold of audibility,
     * where the only answerable question is "which of these two has it".
     */
    fun taskTypeFor(level: LevelDefinition): TaskType = taskTypes.first()

    /**
     * Seconds the listener has to answer, or null for no limit.
     *
     * Only worth setting where speed is part of the skill. Ringing out a
     * system is the clear case: an engineer has seconds, not minutes.
     */
    fun timeLimitSecondsFor(level: LevelDefinition): Int? = null

    /** The unit used when reporting error, e.g. "1/3 oct" or "dB". */
    val errorUnit: String

    /** Error between two values in [errorUnit]. */
    fun error(chosen: Double, correct: Double): Double

    /**
     * Builds the processing for a given parameter value.
     *
     * @param compensateLevel apply level compensation if the category supports it.
     */
    fun createEffect(value: Double, level: LevelDefinition, compensateLevel: Boolean): StereoEffect

    /**
     * Effect used when auditioning an answer after the reveal (FR-5).
     *
     * Defaults to simply rebuilding the chosen option. Categories where the
     * answer is a *correction* rather than a setting override this, so that
     * auditioning demonstrates whether the correction actually worked.
     */
    fun createAuditionEffect(
        chosenValue: Double,
        correctValue: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = createEffect(chosenValue, level, compensateLevel)

    /**
     * Response curves for every option at [level], for the answer plot.
     *
     * Returns an empty list for categories whose parameter has no frequency
     * response (width, delay, dynamics); those get a different visualisation
     * rather than a misleading flat line.
     *
     * Level compensation is deliberately excluded: the plot should show the
     * shape the listener is asked to identify, not the makeup gain applied to
     * hide the loudness cue.
     */
    fun responseCurves(level: LevelDefinition, grid: ResponseGrid = ResponseGrid.DEFAULT): List<ResponseCurve> =
        level.optionValues.mapIndexedNotNull { index, value ->
            val effect = createEffect(value, level, compensateLevel = false)
            if (effect !is MagnitudeResponse) return emptyList()
            effect.prepare(REFERENCE_SAMPLE_RATE)
            ResponseCurve.sample(effect, Words.same(badgeFor(index, value, level)), grid)
        }

    /**
     * Renders the reference and the versions of [question] for an exercise that
     * [suppliesOwnComparison], or returns null when the usual effect applies.
     */
    fun renderComparison(question: Question, level: LevelDefinition, sampleRate: Int, random: Random): RenderedComparison? = null

    /** What an answer is about. Questions about the same thing count as repeats, even with different answers. */
    fun subjectOf(value: Double): Double = value

    /** Generates the next question at [level]. */
    fun nextQuestion(
        index: Int,
        level: LevelDefinition,
        taskType: TaskType,
        compensateLevel: Boolean,
        random: Random,
    ): Question {
        if (taskType == TaskType.DISCRIMINATE) {
            return discriminationQuestion(index, level, compensateLevel, random)
        }

        val options = level.optionValues.mapIndexed { optionIndex, value ->
            AnswerOption(value, formatValue(value), badgeFor(optionIndex, value, level))
        }
        val correctIndex = random.nextInt(options.size)
        return Question(
            index = index,
            taskType = taskType,
            options = options,
            correctIndex = correctIndex,
            effect = createEffect(options[correctIndex].value, level, compensateLevel),
            level = level.level,
            materialDifficulty = level.materialDifficulty,
        )
    }

    /**
     * Builds the processing for a match question as the listener moves the
     * control, so they hear the result of their adjustment immediately.
     *
     * Default is the question''s own effect, unchanged. Categories where the
     * listener is applying a *correction* override this: the fault stays, and
     * their setting is applied on top of it.
     */
    fun createMatchEffect(
        value: Double,
        level: LevelDefinition,
        question: Question,
        compensateLevel: Boolean,
    ): StereoEffect = createEffect(value, level, compensateLevel)

    /**
     * The setting a two-interval question at [level] is about.
     *
     * At threshold the amount is fixed by the rung; the question is only which
     * interval carries it. Its options are numbers of intervals, never settings.
     */
    fun intervalValue(level: LevelDefinition): Double =
        level.optionValues.minByOrNull { kotlin.math.abs(it) } ?: level.optionValues.first()

    /**
     * Two-interval forced choice: both presentations are offered and the
     * listener says which one carries the change (task type T3, FR-8).
     *
     * The processed side is assigned at random, so the listener cannot learn
     * that "the second one is always the odd one out". This is the only honest
     * way to ask about a fault with no opposite: you cannot be less
     * reverberant than dry, but you can say which of two things has reverb.
     */
    private fun discriminationQuestion(
        index: Int,
        level: LevelDefinition,
        compensateLevel: Boolean,
        random: Random,
    ): Question {
        val swapped = random.nextBoolean()

        return Question(
            index = index,
            taskType = TaskType.DISCRIMINATE,
            options = listOf(
                AnswerOption(0.0, FIRST, "1"),
                AnswerOption(1.0, SECOND, "2"),
            ),
            // The processed path is the second presentation unless swapped.
            correctIndex = if (swapped) 0 else 1,
            effect = createEffect(intervalValue(level), level, compensateLevel),
            level = level.level,
            materialDifficulty = level.materialDifficulty,
            presentationSwapped = swapped,
        )
    }
}







