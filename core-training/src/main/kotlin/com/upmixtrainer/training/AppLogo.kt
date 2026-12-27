package com.upmixtrainer.training

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The logo: two level meters, the right one a step louder. It is the question
 * the app asks: two versions, what is different?
 *
 * This is the only place that says what it looks like. The screens of both apps
 * draw these steps, and every icon file is made from them: `IconFilesTest` in
 * `desktop` writes the files, and fails when one of them shows something else.
 */
object AppLogo {
    /** The square behind the meters, where the logo stands alone as an icon. */
    const val TILE_COLOUR = 0xFF1C1512
    /** The corner radius of the square, as a share of its side. */
    const val CORNER = 0.225

    private const val LIT = 0xFFFFB000
    private const val LOUDER = 0xFFFF5A1F
    private const val DARK = 0xFF42342B

    /** One step of a meter, in whole pixels from the top left corner. */
    data class Step(val x: Int, val y: Int, val width: Int, val height: Int, val colour: Long)

    /** The meters on a square with sides of [tile] pixels. Small ones get fewer, thicker steps. */
    fun steps(tile: Int): List<Step> {
        fun pixels(share: Double) = max(1, (share * tile).roundToInt())
        val count = if (tile >= 48) 7 else if (tile >= 24) 5 else 4
        val lit = if (tile >= 48) 4 else if (tile >= 24) 3 else 2
        val height = pixels(if (tile >= 48) 0.068 else if (tile >= 24) 0.11 else 0.14)
        val gap = pixels(if (tile >= 48) 0.032 else if (tile >= 24) 0.05 else 0.07)
        val width = pixels(if (tile >= 24) 0.28 else 0.3)
        val between = max(2, pixels(0.07) / 2 * 2)
        val below = (tile - (count * height + (count - 1) * gap)) / 2
        return listOf(tile / 2 - between / 2 - width to lit, tile / 2 + between / 2 to lit + 1).flatMap { (x, on) ->
            (0 until count).map { step ->
                val colour = if (step >= on) DARK else if (step == lit) LOUDER else LIT
                Step(x, tile - below - step * (height + gap) - height, width, height, colour)
            }
        }
    }

    /** The meters alone, for a dark background: as large as they fit into [width] by [height] pixels, in the middle. */
    fun stepsIn(width: Int, height: Int): List<Step> {
        val steps = (2 * max(width, height) downTo 8).asSequence().map(::steps).firstOrNull { it.wide <= width && it.high <= height }
            ?: return emptyList()
        val (x, y) = (width - steps.wide) / 2 - steps.left to (height - steps.high) / 2 - steps.top
        return steps.map { it.copy(x = it.x + x, y = it.y + y) }
    }

    private val List<Step>.left get() = minOf { it.x }
    private val List<Step>.top get() = minOf { it.y }
    private val List<Step>.wide get() = maxOf { it.x + it.width } - left
    private val List<Step>.high get() = maxOf { it.y + it.height } - top
}
