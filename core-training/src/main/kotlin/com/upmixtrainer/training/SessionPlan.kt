package com.upmixtrainer.training

import com.upmixtrainer.language.Words
import kotlin.random.Random

/** How a session chooses which category each question comes from. */
enum class RotationMode(val title: Words, val description: Words) {
    /** One category for the whole session. */
    FOCUS(
        Words("Focus \u2014 one exercise", "Fokus \u2014 eine Übung"),
        Words("Practise one thing you find hard, then go back to mixed.", "Übe gezielt, was dir schwerfällt. Danach wieder gemischt."),
    ),

    /** Several categories, switching every few questions. */
    MIXED(
        Words("Mixed \u2014 changes every 7\u201310 questions", "Gemischt \u2014 Wechsel alle 7\u201310 Fragen"),
        Words("Harder, and closer to real listening. Each exercise keeps its own level.", "Schwerer und näher am echten Hören. Jede Übung behält ihre eigene Stufe."),
    ),
}

/**
 * Decides which category each question of a session belongs to.
 *
 * Mixed sessions interleave categories in blocks rather than shuffling every
 * question. Two reasons:
 *
 * - Switching what you are listening for has a cost. A block of seven to ten
 *   questions is long enough to settle into a cue and short enough that the
 *   listener never stops having to re-orient, which is the part that builds
 *   transferable skill.
 * - Every category keeps its own difficulty ladder, so a block is also what
 *   makes promotion within a category meaningful.
 */
sealed interface SessionPlan {

    val mode: RotationMode

    /** Every category this plan can draw on. */
    val categoryIds: List<String>

    /** The category that question [questionIndex] (zero based) belongs to. */
    fun categoryAt(questionIndex: Int): String

    companion object {
        /** Block length range for mixed sessions. */
        val DEFAULT_BLOCK_SIZE: IntRange = 7..10
    }
}

/** A single category for the whole session. */
class FocusPlan(private val categoryId: String) : SessionPlan {

    override val mode: RotationMode = RotationMode.FOCUS

    override val categoryIds: List<String> = listOf(categoryId)

    override fun categoryAt(questionIndex: Int): String = categoryId
}

/**
 * Several categories in blocks of [blockSize] questions.
 *
 * The order is shuffled once and then cycled, so a listener meets every chosen
 * category before meeting any of them twice. A purely random choice per block
 * could repeat one category three times before another appeared at all.
 */
class MixedPlan(
    categoryIds: List<String>,
    private val blockSize: IntRange = SessionPlan.DEFAULT_BLOCK_SIZE,
    private val random: Random = Random.Default,
) : SessionPlan {

    override val mode: RotationMode = RotationMode.MIXED

    override val categoryIds: List<String> = categoryIds.distinct()

    init {
        require(this.categoryIds.isNotEmpty()) { "A mixed plan needs at least one category" }
        require(blockSize.first >= 1 && blockSize.last >= blockSize.first) {
            "Invalid block size range: $blockSize"
        }
    }

    /** Category per question index, grown on demand. */
    private val assignments = mutableListOf<String>()
    private var order: List<String> = this.categoryIds.shuffled(random)
    private var orderPosition = 0

    override fun categoryAt(questionIndex: Int): String {
        while (assignments.size <= questionIndex) {
            appendBlock()
        }
        return assignments[questionIndex]
    }

    private fun appendBlock() {
        if (orderPosition >= order.size) {
            // Reshuffle each time round so the sequence does not become
            // predictable in a long session, but never repeat the category that
            // has just been played.
            val previous = order.lastOrNull()
            var next = categoryIds.shuffled(random)
            if (previous != null && next.size > 1 && next.first() == previous) {
                next = next.drop(1) + next.first()
            }
            order = next
            orderPosition = 0
        }

        val category = order[orderPosition]
        orderPosition += 1

        val length = if (blockSize.first == blockSize.last) {
            blockSize.first
        } else {
            random.nextInt(blockSize.first, blockSize.last + 1)
        }
        repeat(length) { assignments += category }
    }

    /**
     * Where each block starts, for showing session structure in the UI.
     * Only the blocks already assigned are reported.
     */
    fun blockBoundaries(): List<Int> {
        val boundaries = mutableListOf<Int>()
        var previous: String? = null
        for ((index, category) in assignments.withIndex()) {
            if (category != previous) {
                boundaries += index
                previous = category
            }
        }
        return boundaries
    }
}
