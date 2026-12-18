package com.upmixtrainer.dsp

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/** Converts decibels to a linear amplitude factor. */
fun decibelsToLinear(db: Double): Double = 10.0.pow(db / 20.0)

/** Converts a linear amplitude factor to decibels, floored at [floorDb]. */
fun linearToDecibels(linear: Double, floorDb: Double = -200.0): Double {
    if (linear <= 0.0) return floorDb
    return max(floorDb, 20.0 * kotlin.math.log10(linear))
}

/**
 * Static broadband gain. Used on its own and as the level-compensation stage of
 * an [EffectChain] (FR-9), so that a low-pass trains timbre rather than loudness.
 */
class GainEffect(gainDb: Double) : StereoEffect, MagnitudeResponse {

    override val name: String = "gain-${gainDb}dB"

    override fun magnitudeDbAt(frequencyHz: Double): Double = gainDb

    var gainDb: Double = gainDb
        set(value) {
            field = value
            linear = decibelsToLinear(value).toFloat()
        }

    private var linear: Float = decibelsToLinear(gainDb).toFloat()

    override fun prepare(sampleRate: Int) = Unit

    override fun process(buffer: FloatArray, frames: Int) {
        val g = linear
        var i = 0
        while (i < frames * 2) {
            buffer[i] *= g
            buffer[i + 1] *= g
            i += 2
        }
    }

    override fun reset() = Unit
}

/**
 * Interchannel level difference: category 6 (pan).
 *
 * [differenceDb] is positive when the right channel is louder.
 *
 * The pair is applied symmetrically and then energy-normalised. A plain +/- half
 * the difference keeps the *decibel* sum constant but raises total energy (a
 * 6 dB difference gains almost 1 dB), which would let the listener answer from
 * loudness instead of position. Normalising to constant energy removes that cue
 * while leaving the level difference exact.
 */
class InterchannelLevelEffect(differenceDb: Double) : StereoEffect {

    override val name: String = "ild-${differenceDb}dB"

    var differenceDb: Double = differenceDb
        set(value) {
            field = value
            updateGains()
        }

    private var leftGain: Float = 1f
    private var rightGain: Float = 1f

    init {
        updateGains()
    }

    private fun updateGains() {
        val left = decibelsToLinear(-differenceDb / 2.0)
        val right = decibelsToLinear(differenceDb / 2.0)
        val normalisation = sqrt(2.0 / (left * left + right * right))
        leftGain = (left * normalisation).toFloat()
        rightGain = (right * normalisation).toFloat()
    }

    override fun prepare(sampleRate: Int) = Unit

    override fun process(buffer: FloatArray, frames: Int) {
        var i = 0
        while (i < frames * 2) {
            buffer[i] *= leftGain
            buffer[i + 1] *= rightGain
            i += 2
        }
    }

    override fun reset() = Unit
}

/**
 * Interchannel time difference: category 7 (precedence / Haas region).
 *
 * Delays are in microseconds and are interpolated, because the interesting
 * range for localisation starts below one sample at 48 kHz (about 21 us).
 * Linear interpolation is used: its low-pass error is below 0.1 dB up to 10 kHz
 * for the fractional part, which is well under the audibility of the cue being
 * trained.
 */
class InterchannelDelayEffect(
    delayMicroseconds: Double,
    private val maxDelayMilliseconds: Double = 50.0,
) : StereoEffect {

    override val name: String = "itd-${delayMicroseconds}us"

    var delayMicroseconds: Double = delayMicroseconds
        set(value) {
            field = value
            updateDelaySamples()
        }

    override val latencySamples: Int get() = 0

    private var sampleRate = 0
    private var line: FloatArray = FloatArray(0)
    private var writeIndex = 0
    private var delaySamples = 0.0

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        val capacity = (maxDelayMilliseconds / 1000.0 * sampleRate).toInt() + 4
        line = FloatArray(capacity)
        writeIndex = 0
        updateDelaySamples()
    }

    private fun updateDelaySamples() {
        if (sampleRate <= 0) return
        val maxSamples = (line.size - 3).toDouble()
        delaySamples = (abs(delayMicroseconds) / 1_000_000.0 * sampleRate).coerceIn(0.0, maxSamples)
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (line.isEmpty()) return
        // A positive delay lags the right channel, a negative delay lags the left.
        val delayRight = delayMicroseconds >= 0.0
        val capacity = line.size
        var i = 0
        while (i < frames * 2) {
            val sourceIndex = if (delayRight) i + 1 else i
            line[writeIndex] = buffer[sourceIndex]

            val readPosition = writeIndex - delaySamples
            val wrapped = if (readPosition < 0) readPosition + capacity else readPosition
            val i0 = wrapped.toInt()
            val frac = wrapped - i0
            val i1 = if (i0 + 1 >= capacity) 0 else i0 + 1
            buffer[sourceIndex] = (line[i0] * (1.0 - frac) + line[i1] * frac).toFloat()

            writeIndex = if (writeIndex + 1 >= capacity) 0 else writeIndex + 1
            i += 2
        }
    }

    override fun reset() {
        line.fill(0f)
        writeIndex = 0
    }
}

/**
 * Mid/side width control: category 8.
 *
 * [width] 0.0 is mono, 1.0 is unchanged, above 1.0 widens. The mid/side pair is
 * scaled with an equal-power law so that the overall energy of an uncorrelated
 * stereo signal stays roughly constant, again to avoid a loudness cue.
 */
class StereoWidthEffect(width: Double) : StereoEffect {

    override val name: String = "width-$width"

    var width: Double = width
        set(value) {
            field = value.coerceIn(0.0, 2.0)
            val normalisation = 1.0 / sqrt(1.0 + field * field).coerceAtLeast(1e-9) * sqrt(2.0)
            midGain = normalisation.toFloat()
            sideGain = (field * normalisation).toFloat()
        }

    private var midGain = 1f
    private var sideGain = 1f

    init {
        this.width = width
    }

    override fun prepare(sampleRate: Int) = Unit

    override fun process(buffer: FloatArray, frames: Int) {
        var i = 0
        while (i < frames * 2) {
            val l = buffer[i]
            val r = buffer[i + 1]
            val mid = (l + r) * 0.5f * midGain
            val side = (l - r) * 0.5f * sideGain
            buffer[i] = mid + side
            buffer[i + 1] = mid - side
            i += 2
        }
    }

    override fun reset() = Unit
}

/**
 * Feed-forward compressor with a linked (stereo) detector: category 13.
 *
 * The detector is linked so that compression does not move the stereo image;
 * the listener should hear "pumping", not a wandering phantom centre.
 */
class CompressorEffect(
    var thresholdDb: Double,
    var ratio: Double,
    var attackMs: Double,
    var releaseMs: Double,
    var makeupDb: Double = 0.0,
    var kneeDb: Double = 6.0,
) : StereoEffect {

    override val name: String = "comp-${thresholdDb}dB-${ratio}to1"

    private var attackCoefficient = 0.0
    private var releaseCoefficient = 0.0
    private var envelopeDb = -120.0

    override fun prepare(sampleRate: Int) {
        attackCoefficient = timeConstant(attackMs, sampleRate)
        releaseCoefficient = timeConstant(releaseMs, sampleRate)
        envelopeDb = -120.0
    }

    private fun timeConstant(milliseconds: Double, sampleRate: Int): Double {
        if (milliseconds <= 0.0) return 0.0
        return exp(-1.0 / (milliseconds / 1000.0 * sampleRate))
    }

    override fun process(buffer: FloatArray, frames: Int) {
        val makeup = decibelsToLinear(makeupDb).toFloat()
        var i = 0
        while (i < frames * 2) {
            val l = buffer[i].toDouble()
            val r = buffer[i + 1].toDouble()
            val detector = max(abs(l), abs(r))
            val inputDb = linearToDecibels(detector, -120.0)

            val coefficient = if (inputDb > envelopeDb) attackCoefficient else releaseCoefficient
            envelopeDb = inputDb + coefficient * (envelopeDb - inputDb)

            val gainDb = gainReductionDb(envelopeDb)
            val gain = decibelsToLinear(gainDb).toFloat()

            buffer[i] = (buffer[i] * gain * makeup)
            buffer[i + 1] = (buffer[i + 1] * gain * makeup)
            i += 2
        }
    }

    /** Soft-knee static curve; returns a value <= 0 dB. */
    fun gainReductionDb(levelDb: Double): Double {
        val overshoot = levelDb - thresholdDb
        if (kneeDb <= 0.0) {
            // Hard knee: nothing happens at or below the threshold.
            return if (overshoot <= 0.0) 0.0 else -overshoot * (1.0 - 1.0 / ratio)
        }
        val halfKnee = kneeDb / 2.0
        return when {
            overshoot < -halfKnee -> 0.0
            overshoot <= halfKnee -> {
                val x = overshoot + halfKnee
                -(1.0 - 1.0 / ratio) * x * x / (2.0 * kneeDb)
            }
            else -> -overshoot * (1.0 - 1.0 / ratio)
        }
    }

    override fun reset() {
        envelopeDb = -120.0
    }
}
