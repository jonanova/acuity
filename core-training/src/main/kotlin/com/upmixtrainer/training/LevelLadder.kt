package com.upmixtrainer.training

/**
 * Adaptive difficulty rule (FR-3).
 *
 * A transformed up/down staircase: [correctToAdvance] consecutive correct
 * answers raise the level, [wrongToRegress] consecutive wrong answers lower it.
 * The default 3-up / 2-down converges near the 70 to 80 % correct region, which
 * is where training is productive without being demoralising.
 */
data class AdaptiveRule(
    val correctToAdvance: Int = 3,
    val wrongToRegress: Int = 2,
) {
    init {
        require(correctToAdvance >= 1) { "correctToAdvance must be >= 1" }
        require(wrongToRegress >= 1) { "wrongToRegress must be >= 1" }
    }
}

/**
 * Tracks the current level within a category and applies the [rule].
 *
 * Deliberately a plain state machine with no I/O so it can be exhaustively unit
 * tested; persistence is the caller's problem.
 */
class LevelLadder(
    private val levels: List<LevelDefinition>,
    private val rule: AdaptiveRule = AdaptiveRule(),
    startLevel: Int = 1,
) {
    init {
        require(levels.isNotEmpty()) { "A ladder needs at least one level" }
    }

    val minLevel: Int = levels.minOf { it.level }
    val maxLevel: Int = levels.maxOf { it.level }

    var currentLevel: Int = startLevel.coerceIn(minLevel, maxLevel)
        private set

    private var consecutiveCorrect = 0
    private var consecutiveWrong = 0

    /** Correct answers in a row, i.e. progress toward the next level. */
    val correctStreak: Int get() = consecutiveCorrect

    /** Wrong answers in a row, i.e. how close the listener is to dropping back. */
    val wrongStreak: Int get() = consecutiveWrong

    /** How many correct answers in a row are needed to advance. */
    val correctToAdvance: Int get() = rule.correctToAdvance

    /** How many wrong answers in a row cause a drop. */
    val wrongToRegress: Int get() = rule.wrongToRegress

    val isAtTop: Boolean get() = currentLevel >= maxLevel

    /** Highest level the listener has ever reached; drives the unlock state (FR-2). */
    var highestLevelReached: Int = currentLevel
        private set

    fun currentDefinition(): LevelDefinition =
        levels.first { it.level == currentLevel }

    fun definitionFor(level: Int): LevelDefinition =
        levels.first { it.level == level.coerceIn(minLevel, maxLevel) }

    /** Records an answer and returns the level change, or null if unchanged. */
    fun record(correct: Boolean): LevelChange? {
        if (correct) {
            consecutiveCorrect += 1
            consecutiveWrong = 0
        } else {
            consecutiveWrong += 1
            consecutiveCorrect = 0
        }

        if (correct && consecutiveCorrect >= rule.correctToAdvance) {
            consecutiveCorrect = 0
            if (currentLevel < maxLevel) {
                val from = currentLevel
                currentLevel += 1
                highestLevelReached = maxOf(highestLevelReached, currentLevel)
                return LevelChange(from, currentLevel)
            }
        }

        if (!correct && consecutiveWrong >= rule.wrongToRegress) {
            consecutiveWrong = 0
            if (currentLevel > minLevel) {
                val from = currentLevel
                currentLevel -= 1
                return LevelChange(from, currentLevel)
            }
        }

        return null
    }

    fun reset(level: Int = minLevel) {
        currentLevel = level.coerceIn(minLevel, maxLevel)
        highestLevelReached = currentLevel
        consecutiveCorrect = 0
        consecutiveWrong = 0
    }
}

data class LevelChange(val from: Int, val to: Int) {
    val isPromotion: Boolean get() = to > from
}
