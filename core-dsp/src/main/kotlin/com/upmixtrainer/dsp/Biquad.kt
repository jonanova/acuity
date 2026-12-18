package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Normalised biquad coefficients, i.e. the `a0` term has already been divided out.
 *
 * Transfer function:
 * ```
 *          b0 + b1*z^-1 + b2*z^-2
 * H(z) = ---------------------------
 *           1 + a1*z^-1 + a2*z^-2
 * ```
 */
data class BiquadCoefficients(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
) {
    /** Linear magnitude of the section at [frequencyHz]. */
    fun magnitudeAt(frequencyHz: Double, sampleRate: Int): Double {
        val w = 2.0 * PI * frequencyHz / sampleRate
        val cw = cos(w)
        val sw = sin(w)
        val c2w = cos(2.0 * w)
        val s2w = sin(2.0 * w)

        val numRe = b0 + b1 * cw + b2 * c2w
        val numIm = -(b1 * sw + b2 * s2w)
        val denRe = 1.0 + a1 * cw + a2 * c2w
        val denIm = -(a1 * sw + a2 * s2w)

        val numSq = numRe * numRe + numIm * numIm
        val denSq = denRe * denRe + denIm * denIm
        return sqrt(numSq / denSq)
    }

    companion object {
        val IDENTITY = BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)
    }
}

/**
 * Single double-precision biquad section in transposed direct form II.
 *
 * Transposed DF-II is used because it has the best numerical behaviour of the
 * direct forms for the low cutoff frequencies this trainer needs (down to 20 Hz
 * at 48 kHz), and because it needs only two state words per section.
 */
class Biquad(coefficients: BiquadCoefficients = BiquadCoefficients.IDENTITY) {

    var coefficients: BiquadCoefficients = coefficients
        set(value) {
            field = value
        }

    private var z1 = 0.0
    private var z2 = 0.0

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }

    fun process(x: Double): Double {
        val c = coefficients
        val y = c.b0 * x + z1
        z1 = c.b1 * x - c.a1 * y + z2
        z2 = c.b2 * x - c.a2 * y

        // Denormal guard: sub-normal state values can stall the audio thread on
        // some ARM cores. Flushing to zero is inaudible at -600 dBFS.
        if (abs(z1) < DENORMAL_THRESHOLD) z1 = 0.0
        if (abs(z2) < DENORMAL_THRESHOLD) z2 = 0.0

        return y
    }

    private companion object {
        const val DENORMAL_THRESHOLD = 1e-30
    }
}

/**
 * Coefficient designs following the Audio EQ Cookbook (Robert Bristow-Johnson).
 *
 * All designs pre-warp the cutoff with the bilinear transform, so the response
 * is exact at [frequencyHz] and deviates from the analogue prototype only as it
 * approaches Nyquist. That deviation is inherent to the bilinear transform and
 * is documented rather than corrected (see NFR-1).
 */
object BiquadDesign {

    /** Q of a maximally flat (Butterworth) second order section. */
    const val BUTTERWORTH_Q: Double = 0.7071067811865476

    fun lowpass(frequencyHz: Double, sampleRate: Int, q: Double = BUTTERWORTH_Q): BiquadCoefficients {
        val w0 = omega(frequencyHz, sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val b0 = (1.0 - cosW0) / 2.0
        val b1 = 1.0 - cosW0
        val b2 = (1.0 - cosW0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return normalise(b0, b1, b2, a0, a1, a2)
    }

    fun highpass(frequencyHz: Double, sampleRate: Int, q: Double = BUTTERWORTH_Q): BiquadCoefficients {
        val w0 = omega(frequencyHz, sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val b0 = (1.0 + cosW0) / 2.0
        val b1 = -(1.0 + cosW0)
        val b2 = (1.0 + cosW0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return normalise(b0, b1, b2, a0, a1, a2)
    }

    fun peaking(frequencyHz: Double, sampleRate: Int, q: Double, gainDb: Double): BiquadCoefficients {
        val a = Math.pow(10.0, gainDb / 40.0)
        val w0 = omega(frequencyHz, sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a
        return normalise(b0, b1, b2, a0, a1, a2)
    }

    fun lowShelf(frequencyHz: Double, sampleRate: Int, gainDb: Double, slope: Double = 1.0): BiquadCoefficients {
        val a = Math.pow(10.0, gainDb / 40.0)
        val w0 = omega(frequencyHz, sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
        return normalise(b0, b1, b2, a0, a1, a2)
    }

    fun highShelf(frequencyHz: Double, sampleRate: Int, gainDb: Double, slope: Double = 1.0): BiquadCoefficients {
        val a = Math.pow(10.0, gainDb / 40.0)
        val w0 = omega(frequencyHz, sampleRate)
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
        return normalise(b0, b1, b2, a0, a1, a2)
    }

    /**
     * Q values of the cascaded second order sections that form a Butterworth
     * filter of [order]. Order must be even; odd orders would need a real pole.
     */
    fun butterworthSectionQs(order: Int): DoubleArray {
        require(order >= 2 && order % 2 == 0) { "Butterworth order must be even and >= 2, was $order" }
        val sections = order / 2
        return DoubleArray(sections) { k ->
            1.0 / (2.0 * cos((2.0 * k + 1.0) * PI / (2.0 * order)))
        }
    }

    private fun omega(frequencyHz: Double, sampleRate: Int): Double {
        require(sampleRate > 0) { "sampleRate must be positive" }
        val nyquist = sampleRate / 2.0
        val clamped = frequencyHz.coerceIn(MIN_FREQUENCY_HZ, nyquist * MAX_FREQUENCY_FRACTION_OF_NYQUIST)
        return 2.0 * PI * clamped / sampleRate
    }

    private fun normalise(
        b0: Double,
        b1: Double,
        b2: Double,
        a0: Double,
        a1: Double,
        a2: Double,
    ) = BiquadCoefficients(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)

    private const val MIN_FREQUENCY_HZ = 1.0
    private const val MAX_FREQUENCY_FRACTION_OF_NYQUIST = 0.999
}
