package com.upmixtrainer.training

import com.upmixtrainer.language.Words
import java.util.Locale
import kotlin.random.Random

/**
 * What a session is for.
 *
 * The distinction that matters is between a run that counts and one that does
 * not. A listener who is trying out a new category, or warming up, or working
 * on a weakness, should be able to do that without it showing up as a dip in
 * their measured ability. If the only mode on offer is the scored one, people
 * stop using the tool to practise and start using it carefully, which is the
 * opposite of what it is for.
 */
enum class TrainingMode(
    /** Whether the difficulty ladder moves during the session. */
    val adaptsDifficulty: Boolean,
    /** Whether results and level changes are written to the lifetime history. */
    val isRecorded: Boolean,
    /** What the mode is called on screen. */
    val displayName: Words,
    /** One line explaining the consequence of choosing it. */
    val consequence: Words,
) {
    /**
     * Practice. Fully scored on screen and adaptive within the session, but
     * nothing is written to the statistics and the saved level is left alone.
     */
    PRACTICE(
        adaptsDifficulty = true,
        isRecorded = false,
        displayName = Words("Practice", "Üben"),
        consequence = Words("your score is shown but not saved", "dein Ergebnis wird gezeigt, aber nicht gespeichert"),
    ),

    /** Assessment. The run that counts (FR-3). */
    TEST(
        adaptsDifficulty = true,
        isRecorded = true,
        displayName = Words("Assessment", "Test"),
        consequence = Words("results and level changes are saved", "Ergebnisse und Stufen werden gespeichert"),
    ),

    /** Free comparison, labelled values, no scoring and no end (FR-4). */
    EXPLORE(
        adaptsDifficulty = false,
        isRecorded = false,
        displayName = Words("Explore", "Erkunden"),
        consequence = Words("labelled values, no scoring", "Werte sichtbar, ohne Wertung"),
    ),

    /** Replay of a past session with the correct answers shown (FR-7). */
    REVIEW(
        adaptsDifficulty = false,
        isRecorded = false,
        displayName = Words("Review", "Rückblick"),
        consequence = Words("revisit answered questions", "beantwortete Fragen noch einmal ansehen"),
    ),
}

data class SessionConfig(
    val questionCount: Int = 20,
    val mode: TrainingMode = TrainingMode.TEST,
    val taskType: TaskType = TaskType.IDENTIFY,
    val compensateLevel: Boolean = false,
    val adaptiveRule: AdaptiveRule = AdaptiveRule(),
    val startLevel: Int = 1,
) {
    init {
        require(questionCount in 10..50) { "A session is 10 to 50 questions, was $questionCount" }
    }
}

/** Per-question outcome as the session progresses. */
data class SessionProgress(
    val answered: Int,
    val total: Int,
    val correct: Int,
    val currentLevel: Int,
    /** Correct answers in a row, i.e. progress toward the next level. */
    val correctStreak: Int = 0,
    /** Correct answers in a row needed to advance. */
    val correctToAdvance: Int = 3,
    /** Wrong answers in a row that cause a drop. */
    val wrongToRegress: Int = 2,
    /** True when there is no harder level to move up to. */
    val atTopLevel: Boolean = false,
) {
    val wrong: Int get() = answered - correct
}

/**
 * Summary shown at the end of a session (FR-6) and persisted for the dashboard
 * (FR-29).
 */
data class SessionSummary(
    val exerciseId: String,
    val mode: TrainingMode,
    val answers: List<AnsweredQuestion>,
    val startLevel: Int,
    val endLevel: Int,
    val highestLevel: Int,
) {
    val questionCount: Int get() = answers.size
    val correctCount: Int get() = answers.count { it.isCorrect }
    val accuracy: Double get() = if (answers.isEmpty()) 0.0 else correctCount.toDouble() / answers.size
    val totalScore: Double get() = answers.sumOf { it.score }
    val medianResponseTimeMs: Long
        get() {
            if (answers.isEmpty()) return 0L
            val sorted = answers.map { it.responseTimeMs }.sorted()
            return sorted[sorted.size / 2]
        }

    /** Chosen-versus-correct counts for the confusion matrix (FR-29). */
    fun confusionMatrix(): Map<Pair<String, String>, Int> =
        answers.groupingBy { it.question.correctOption.label.en to it.chosenOption.label.en }
            .eachCount()
}

/**
 * Drives one training session for one [Exercise].
 *
 * The engine owns question sequencing, scoring and the ladder. It knows nothing
 * about audio or about any specific category, which is what makes a new
 * category a self-contained piece of work (objective O5).
 */
class SessionEngine(
    private val exercise: Exercise,
    private val config: SessionConfig = SessionConfig(),
    private val random: Random = Random.Default,
    /** Which tones the listener can hear, or null if nobody knows. */
    private val profile: ListeningProfile? = null,
) {

    private val ladder = LevelLadder(exercise.levels, config.adaptiveRule, config.startLevel)
    private val answers = mutableListOf<AnsweredQuestion>()
    private val startLevel = ladder.currentLevel

    private var current: Question? = null
    private var questionIndex = 0

    val isComplete: Boolean
        get() = config.mode != TrainingMode.EXPLORE && answers.size >= config.questionCount

    val currentQuestion: Question? get() = current

    fun progress(): SessionProgress = SessionProgress(
        answered = answers.size,
        total = config.questionCount,
        correct = answers.count { it.isCorrect },
        currentLevel = ladder.currentLevel,
        correctStreak = ladder.correctStreak,
        correctToAdvance = ladder.correctToAdvance,
        wrongToRegress = ladder.wrongToRegress,
        atTopLevel = ladder.isAtTop,
    )

    /**
     * Level [number] without the tones the listener cannot hear, as far as
     * [ProfileFilter] can leave them out. Whatever shows
     * the answers of a question has to take them from here, as the question does.
     */
    fun level(number: Int): LevelDefinition = ProfileFilter.apply(ladder.definitionFor(number), exercise, profile)

    /**
     * Produces the next question, or null when the session is finished.
     * In Explore mode the session never finishes.
     */
    fun nextQuestion(): Question? {
        if (isComplete) {
            current = null
            return null
        }
        val level = level(ladder.currentLevel)
        val question = generateSequence {
            exercise.nextQuestion(
                index = questionIndex,
                level = level,
                // The exercise decides: some switch to a two-interval task at the
                // rungs where "how much" stops being answerable.
                taskType = exercise.taskTypeFor(level),
                compensateLevel = config.compensateLevel,
                random = random,
            )
        }.first { !isThirdInARow(it) }
        questionIndex += 1
        current = question
        return question
    }

    /**
     * Whether [question] has the answer of the last two. Chance alone does this
     * once in sixteen times with four answers, and it feels like a fault.
     * With fewer answers, ruling one out would give the question away.
     */
    private fun isThirdInARow(question: Question): Boolean {
        val lastTwo = answers.takeLast(2).map { it.question }
        if (lastTwo.size < 2 || question.isMatch || question.options.size < 4) return false
        val subject = question.correctValue?.let(exercise::subjectOf)
        return lastTwo.all { !it.isMatch && it.correctValue?.let(exercise::subjectOf) == subject }
    }

    /**
     * Records an answer to the current question.
     *
     * @return the level change the answer caused, or null.
     * @throws IllegalStateException if there is no question in flight.
     */
    fun answer(chosenIndex: Int, responseTimeMs: Long): AnswerResult {
        val question = current ?: error("answer() called with no question in flight")
        require(chosenIndex in question.options.indices) { "Option $chosenIndex out of range" }

        val score = exercise.scoringRule.score(chosenIndex, question.correctIndex)
        val answered = AnsweredQuestion(question, chosenIndex, responseTimeMs, score)
        answers += answered
        current = null

        // Practice adapts just like an assessment, so the difficulty still
        // suits the listener; the difference is only that nothing is written
        // to their history afterwards.
        val levelChange = if (config.mode.adaptsDifficulty) {
            ladder.record(exercise.scoringRule.countsAsCorrect(chosenIndex, question.correctIndex))
        } else {
            null
        }

        return AnswerResult(
            answered = answered,
            levelChange = levelChange,
            errorInUnit = exercise.error(answered.chosenOption.value, question.correctOption.value),
            errorUnit = exercise.errorUnit,
        )
    }

    /**
     * Records an answer to a match question, where the listener set a control
     * rather than choosing from a list.
     *
     * Correctness is a tolerance rather than an exact hit, because a continuous
     * control has no exact hit. The tolerance is the category''s own: for a
     * notch filter, landing within a third of an octave is a successful
     * intervention on a real console.
     */
    fun answerMatch(value: Double, responseTimeMs: Long): AnswerResult {
        val question = current ?: error("answerMatch() called with no question in flight")
        val target = requireNotNull(question.matchTarget) { "Not a match question" }

        val error = exercise.error(value, target)
        val correct = error <= question.matchTolerance
        val score = if (correct) 1.0 else 0.0

        // A match answer is stored as a single-option question so that the rest
        // of the pipeline - statistics, confusion, review - needs no special
        // case for it.
        val chosenLabel = exercise.formatValue(value)
        val correctLabel = exercise.formatValue(target)
        val stored = question.copy(
            options = listOf(
                AnswerOption(value, chosenLabel, "set"),
                AnswerOption(target, correctLabel, "target"),
            ),
            correctIndex = 1,
        )
        val answered = AnsweredQuestion(
            question = stored,
            chosenIndex = if (correct) 1 else 0,
            responseTimeMs = responseTimeMs,
            score = score,
        )
        answers += answered
        current = null

        val levelChange = if (config.mode.adaptsDifficulty) ladder.record(correct) else null

        return AnswerResult(
            answered = answered,
            levelChange = levelChange,
            errorInUnit = error,
            errorUnit = exercise.errorUnit,
        )
    }

    fun summary(): SessionSummary = SessionSummary(
        exerciseId = exercise.id,
        mode = config.mode,
        answers = answers.toList(),
        startLevel = startLevel,
        endLevel = ladder.currentLevel,
        highestLevel = ladder.highestLevelReached,
    )
}

/** "Room modes: 9 of 20 correct, level 1 to 2", for the end of a session. */
val SessionSummary.resultLine: Words
    get() {
        val title = CategoryRegistry.entry(exerciseId).workingTitle
        val levels = if (startLevel == endLevel) Words("level $endLevel", "Stufe $endLevel")
        else Words("level $startLevel to $endLevel", "Stufe $startLevel bis $endLevel")
        return Words(
            "${title.en}: $correctCount of $questionCount correct, ${levels.en}",
            "${title.de}: $correctCount von $questionCount richtig, ${levels.de}",
        )
    }

/** "Your last session: 14 of 20 correct", over all categories of the session. */
val List<SessionSummary>.resultTitle: Words
    get() {
        val correct = sumOf { it.correctCount }
        val questions = sumOf { it.questionCount }
        return Words("Your last session: $correct of $questions correct", "Dein letztes Training: $correct von $questions richtig")
    }

data class AnswerResult(
    val answered: AnsweredQuestion,
    val levelChange: LevelChange?,
    val errorInUnit: Double,
    val errorUnit: String,
)

/**
 * ", out by 1.5 dB", where that says more than the two answers do.
 *
 * It does for frequencies and levels. "First" and "Second" are no distance
 * apart, nor are left and right, and with 2:1 and 8:1 anyone sees it.
 */
val AnswerResult.distancePhrase: Words
    get() {
        val answers = listOf(answered.question.correctOption, answered.chosenOption)
        val comparable = answered.question.isMatch ||
            answers.all { it.label.en.any(Char::isDigit) } && answers.map { it.value > 0 }.distinct().size == 1
        val amount = if (errorUnit == THIRD_OCTAVES) errorInUnit / 3 else errorInUnit
        val text = String.format(Locale.ROOT, "%.1f", amount).removeSuffix(".0")
        return when {
            !comparable || text == "0" -> Words.NONE
            errorUnit == THIRD_OCTAVES -> octavesInWords(amount).let { Words(", out by ${it.en}", ", um ${it.de} daneben") }
            errorUnit == "dB" -> Words.figure("$text dB").let { Words(", out by ${it.en}", ", um ${it.de} daneben") }
            else -> Words.NONE
        }
    }

/** The unit of errors between frequencies: people say it in octaves. */
internal const val THIRD_OCTAVES = "1/3 oct"
