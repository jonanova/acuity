package com.upmixtrainer.dsp

import com.upmixtrainer.language.Words
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min

/**
 * An effect that can report its own magnitude response.
 *
 * This exists so the UI can draw the candidate answers as response curves, the
 * way desktop critical-listening trainers do, instead of listing them as text.
 * Drawing the curve the listener is about to choose turns an abstract "1 kHz"
 * into a shape they can connect to what they hear.
 *
 * Only effects with a meaningful frequency response implement this; spatial and
 * dynamics effects deliberately do not, and their exercises fall back to a
 * different visualisation.
 */
interface MagnitudeResponse {
    /** Magnitude at [frequencyHz] in dB, relative to unity. */
    fun magnitudeDbAt(frequencyHz: Double): Double
}

/**
 * Logarithmically spaced frequency grid for plotting.
 *
 * Log spacing matches both how the axis is drawn and how hearing works, so a
 * fixed point count gives even visual resolution across the whole range.
 */
class ResponseGrid(
    val minHz: Double = 20.0,
    val maxHz: Double = 20_000.0,
    val points: Int = 256,
) {
    init {
        require(minHz > 0.0 && maxHz > minHz) { "Invalid frequency range" }
        require(points >= 2) { "Need at least two points" }
    }

    val frequenciesHz: DoubleArray = DoubleArray(points) { i ->
        val t = i.toDouble() / (points - 1)
        exp(ln(minHz) + t * (ln(maxHz) - ln(minHz)))
    }

    companion object {
        val DEFAULT = ResponseGrid()
    }
}

/**
 * A sampled magnitude response, ready to be drawn.
 *
 * [badge] is the short label printed on the curve ("1", "2", "-1"), matching the
 * convention listeners already know from desktop trainers.
 */
class ResponseCurve(
    val badge: Words,
    val frequenciesHz: DoubleArray,
    val magnitudesDb: DoubleArray,
) {
    init {
        require(frequenciesHz.size == magnitudesDb.size) { "Grid and magnitude sizes differ" }
    }

    val minDb: Double get() = magnitudesDb.min()
    val maxDb: Double get() = magnitudesDb.max()

    /**
     * Where the badge goes, as the index of a point on the curve.
     *
     * A bell is numbered at its peak and a shelf where it levels out. A filter
     * that lets nothing through on one side is numbered at its cutoff: at the
     * far end all of them meet, and so did their numbers.
     */
    private val badgeIndex: Int by lazy {
        val largest = magnitudesDb.maxOf(::abs)
        val furthest = magnitudesDb.indices.first { abs(magnitudesDb[it]) == largest }
        val level = if (cutsOff) CUTOFF_DB else largest * 0.98
        fun beyond(index: Int) = abs(magnitudesDb[index]) >= level
        val first = (furthest downTo 0).takeWhile(::beyond).last()
        val last = (furthest..magnitudesDb.lastIndex).takeWhile(::beyond).last()
        when {
            first == 0 && last == magnitudesDb.lastIndex -> last / 2
            first == 0 -> last
            last == magnitudesDb.lastIndex -> first
            else -> furthest
        }
    }

    /** Whether one side of the curve falls out of the picture. */
    private val cutsOff: Boolean get() = min(magnitudesDb.first(), magnitudesDb.last()) < GONE_DB

    val badgeFrequencyHz: Double get() = frequenciesHz[badgeIndex]

    /** The height of the badge: on the curve, or on the 0 dB line above a cutoff. */
    val badgeMagnitudeDb: Double get() = if (cutsOff) 0.0 else magnitudesDb[badgeIndex]

    companion object {
        private const val CUTOFF_DB = 3.0
        private const val GONE_DB = -15.0

        /** Samples [response] over [grid]. The effect must already be prepared. */
        fun sample(
            response: MagnitudeResponse,
            badge: Words,
            grid: ResponseGrid = ResponseGrid.DEFAULT,
            floorDb: Double = -30.0,
        ): ResponseCurve {
            val magnitudes = DoubleArray(grid.points) { i ->
                response.magnitudeDbAt(grid.frequenciesHz[i]).coerceAtLeast(floorDb)
            }
            return ResponseCurve(badge, grid.frequenciesHz.copyOf(), magnitudes)
        }

        /** The flat reference line drawn behind the candidates. */
        fun flat(badge: Words = Words.NONE, grid: ResponseGrid = ResponseGrid.DEFAULT): ResponseCurve =
            ResponseCurve(badge, grid.frequenciesHz.copyOf(), DoubleArray(grid.points))
    }
}
