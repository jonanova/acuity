package com.upmixtrainer.dsp

import kotlin.math.ln
import kotlin.math.exp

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
    val badge: String,
    val frequenciesHz: DoubleArray,
    val magnitudesDb: DoubleArray,
) {
    init {
        require(frequenciesHz.size == magnitudesDb.size) { "Grid and magnitude sizes differ" }
    }

    val minDb: Double get() = magnitudesDb.min()
    val maxDb: Double get() = magnitudesDb.max()

    /**
     * Frequency at which the curve deviates furthest from flat. Used to place
     * the badge at the visually obvious point of the curve.
     */
    val badgeFrequencyHz: Double
        get() {
            var index = 0
            var largest = 0.0
            for (i in magnitudesDb.indices) {
                val magnitude = kotlin.math.abs(magnitudesDb[i])
                if (magnitude > largest) {
                    largest = magnitude
                    index = i
                }
            }
            return frequenciesHz[index]
        }

    val badgeMagnitudeDb: Double
        get() {
            var index = 0
            var largest = 0.0
            for (i in magnitudesDb.indices) {
                val magnitude = kotlin.math.abs(magnitudesDb[i])
                if (magnitude > largest) {
                    largest = magnitude
                    index = i
                }
            }
            return magnitudesDb[index]
        }

    companion object {
        /** Samples [response] over [grid]. The effect must already be prepared. */
        fun sample(
            response: MagnitudeResponse,
            badge: String,
            grid: ResponseGrid = ResponseGrid.DEFAULT,
            floorDb: Double = -30.0,
        ): ResponseCurve {
            val magnitudes = DoubleArray(grid.points) { i ->
                response.magnitudeDbAt(grid.frequenciesHz[i]).coerceAtLeast(floorDb)
            }
            return ResponseCurve(badge, grid.frequenciesHz.copyOf(), magnitudes)
        }

        /** The flat reference line drawn behind the candidates. */
        fun flat(badge: String = "", grid: ResponseGrid = ResponseGrid.DEFAULT): ResponseCurve =
            ResponseCurve(badge, grid.frequenciesHz.copyOf(), DoubleArray(grid.points))
    }
}
