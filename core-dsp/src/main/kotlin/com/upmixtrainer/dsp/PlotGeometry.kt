package com.upmixtrainer.dsp

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * Maps between frequency/decibel values and plot pixels.
 *
 * This lives in the DSP module, with no UI dependency, so the Windows and
 * Android front-ends draw the answer plot from one tested implementation
 * instead of two hand-written copies that drift apart.
 */
class PlotGeometry(
    val minHz: Double = 20.0,
    val maxHz: Double = 20_000.0,
    val rangeDb: Double = 12.0,
) {

    private val logMin = log10(minHz)
    private val logSpan = log10(maxHz) - logMin

    /** Horizontal position of [frequencyHz] in a plot [width] pixels wide. */
    fun xFor(frequencyHz: Double, width: Float): Float {
        val t = (log10(frequencyHz.coerceIn(minHz, maxHz)) - logMin) / logSpan
        return (t * width).toFloat()
    }

    /** Vertical position of [db] in a plot [height] pixels tall; 0 dB is centred. */
    fun yFor(db: Double, height: Float): Float {
        val clamped = db.coerceIn(-rangeDb, rangeDb)
        return (height * (0.5 - clamped / (2.0 * rangeDb))).toFloat()
    }

    /**
     * Left edge of the number or name of [curve], [badgeWidth] pixels wide. It is
     * centred beyond the tip of the curve. A tip that reaches the edge of the plot
     * leaves no room beyond it: beside it, then, on the right if it fits there.
     */
    fun badgeLeft(curve: ResponseCurve, badgeWidth: Int, width: Float): Float {
        val x = xFor(curve.badgeFrequencyHz, width)
        val left = when {
            abs(curve.badgeMagnitudeDb) < rangeDb - 1 -> x - badgeWidth / 2f
            x + BESIDE + badgeWidth <= width -> x + BESIDE
            else -> x - BESIDE - badgeWidth
        }
        return left.coerceIn(0f, width - badgeWidth)
    }

    /** The frequency at horizontal position [x]. */
    fun frequencyAt(x: Float, width: Float): Double {
        if (width <= 0f) return minHz
        val t = (x / width).coerceIn(0f, 1f)
        return 10.0.pow(logMin + t * logSpan)
    }

    /** Gridline frequencies, with the subset that should carry a label. */
    val gridFrequencies: List<Double> = listOf(
        20.0, 30.0, 50.0, 100.0, 200.0, 300.0, 500.0,
        1000.0, 2000.0, 3000.0, 5000.0, 10_000.0, 20_000.0,
    )

    val labelledFrequencies: Set<Double> =
        setOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10_000.0, 20_000.0)

    /** Decibel gridlines, spaced so the plot never becomes a stack of lines. */
    fun gridDecibels(): List<Double> {
        val step = when {
            rangeDb <= 6.0 -> 2.0
            rangeDb <= 12.0 -> 3.0
            else -> 6.0
        }
        val values = mutableListOf<Double>()
        var db = -rangeDb
        while (db <= rangeDb + 1e-9) {
            values += db
            db += step
        }
        return values
    }

    /** "500", "2k". Short, because axis labels compete with the curves. */
    fun formatFrequencyLabel(frequencyHz: Double): String =
        if (frequencyHz >= 1000.0) "${(frequencyHz / 1000).toInt()}k" else "${frequencyHz.toInt()}"

    /**
     * Finds the curve nearest a tap or click, or null if the pointer was not
     * close to any of them.
     *
     * Distance is measured vertically at the pointed-at frequency rather than
     * perpendicular to the curve. That matches how someone reads a plot: at
     * this frequency, which line am I nearest? It is also far cheaper, and it
     * behaves sensibly on the steep sections where perpendicular distance
     * would jump to a neighbouring curve.
     *
     * @param tolerance fraction of the plot height within which a pointer
     *   counts as being on a curve. Pointer events further away than this
     *   select nothing, so a stray click does not commit an answer.
     */
    fun curveAt(
        curves: List<ResponseCurve>,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        tolerance: Float = 0.15f,
    ): Int? {
        if (curves.isEmpty() || width <= 0f || height <= 0f) return null
        curves.indices.map { it to fromBadge(curves[it], x, y, width, height) }.filter { it.second <= 1f }
            .minByOrNull { it.second }?.let { return it.first }

        val frequency = frequencyAt(x, width)
        var best: Int? = null
        var bestDistance = Float.MAX_VALUE

        for ((index, curve) in curves.withIndex()) {
            val sampleIndex = curve.frequenciesHz
                .indexOfFirst { it >= frequency }
                .takeIf { it >= 0 }
                ?: (curve.frequenciesHz.size - 1)
            val distance = abs(yFor(curve.magnitudesDb[sampleIndex], height) - y)
            if (distance < bestDistance) {
                bestDistance = distance
                best = index
            }
        }

        return if (bestDistance <= height * tolerance) best else null
    }

    /**
     * How far a click is from the number of a curve, up to 1 at its edge. The
     * number belongs to its curve, also where another one runs behind it.
     */
    private fun fromBadge(curve: ResponseCurve, x: Float, y: Float, width: Float, height: Float): Float {
        val beyond = if (curve.badgeMagnitudeDb >= 0) -0.035f else 0.035f
        val down = abs(y / height - yFor(curve.badgeMagnitudeDb, height) / height - beyond) / 0.04f
        val across = abs(x - xFor(curve.badgeFrequencyHz, width)) / width / 0.012f
        return max(down, across)
    }

    companion object {
        val DEFAULT = PlotGeometry()

        /** Pixels between the tip of a curve and a name beside it. */
        private const val BESIDE = 8f
    }
}
