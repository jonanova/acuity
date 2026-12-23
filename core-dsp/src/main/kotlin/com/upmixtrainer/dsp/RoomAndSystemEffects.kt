package com.upmixtrainer.dsp

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * A room ringing at its dominant low-frequency mode.
 *
 * Distinct from feedback, which is a loop through a microphone and builds on
 * its own. A room mode is passive: the room stores energy at frequencies set
 * by its dimensions and gives it back slowly. The programme excites it, a note
 * at that pitch booms and hangs on, and every other note sounds fine. That
 * unevenness — one note far louder and longer than its neighbours — is the cue,
 * not a general lack of bass.
 *
 * Three modes rather than one. A real room has many, and the strongest is
 * rarely alone; giving the listener a single perfect resonance would train them
 * to find something that does not occur. The dominant one is well clear of the
 * others so the question still has one answer.
 */
class RoomModeEffect(
    val frequencyHz: Double,
    /** How much the dominant mode is lifted, in dB. */
    var gainDb: Double = 12.0,
    /**
     * Sharpness of the mode, which sets how long it rings.
     *
     * Decay time is roughly `2.2 * Q / f`, so Q 30 at 80 Hz rings for about
     * 0.8 s: a small hall. Larger rooms hold on longer.
     */
    var q: Double = 30.0,
) : StereoEffect, MagnitudeResponse {

    override val name: String = "room-mode-${frequencyHz.toInt()}Hz"

    /**
     * The neighbours, as ratios of the dominant mode.
     *
     * Axial modes in a rectangular room fall near whole-number multiples of
     * the fundamental, so these are close to 2:3 and 3:2 rather than
     * arbitrary. They are 8 dB down: present enough to stop the boom being a
     * pure tone, quiet enough that the dominant frequency is unambiguous.
     */
    private val neighbours = listOf(0.66 to -8.0, 1.51 to -8.0)

    private var sampleRate = 0
    private val left = ArrayList<Biquad>()
    private val right = ArrayList<Biquad>()
    private val designed = ArrayList<Triple<Double, Double, Double>>()

    /** How long the mode takes to fall 60 dB, in seconds. */
    val decaySeconds: Double get() = 2.2 * q / frequencyHz

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        left.clear()
        right.clear()
        designed.clear()

        val nyquist = sampleRate / 2.0
        fun add(centre: Double, gain: Double, sharpness: Double) {
            if (centre < 15.0 || centre > nyquist * 0.9) return
            val coefficients = BiquadDesign.peaking(centre, sampleRate, sharpness, gain)
            left += Biquad(coefficients)
            right += Biquad(coefficients)
            designed += Triple(centre, gain, sharpness)
        }

        add(frequencyHz, gainDb, q)
        for ((ratio, relativeDb) in neighbours) {
            add(frequencyHz * ratio, gainDb + relativeDb, q * 0.7)
        }
        reset()
    }

    override fun magnitudeDbAt(frequencyHz: Double): Double {
        if (designed.isEmpty()) return 0.0
        var total = 0.0
        for ((centre, gain, sharpness) in designed) {
            // Gaussian in log frequency: close enough to a peaking filter for a
            // plot, and it costs nothing to evaluate.
            val bandwidth = 1.0 / sharpness
            val offset = abs(ln(frequencyHz / centre)) / bandwidth
            total += gain * exp(-offset * offset)
        }
        return total
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (left.isEmpty()) return
        var i = 0
        while (i < frames * 2) {
            var l = buffer[i].toDouble()
            var r = buffer[i + 1].toDouble()
            for (index in left.indices) {
                l = left[index].process(l)
                r = right[index].process(r)
            }
            buffer[i] = l.toFloat()
            buffer[i + 1] = r.toFloat()
            i += 2
        }
    }

    override fun reset() {
        left.forEach { it.reset() }
        right.forEach { it.reset() }
    }
}

/**
 * Several open microphones picking up the same source.
 *
 * The everyday reason a live mix loses clarity. Each extra open mic adds the
 * same sound again, arriving later and quieter, and the sum combs: peaks and
 * deep notches every few hundred hertz. Nothing sounds obviously broken, the
 * voice just becomes hollow, distant and harder to understand, and the system
 * feeds back sooner.
 *
 * This is the 3:1 rule made audible. The skill being trained is noticing that
 * a channel nobody is using is costing you the mix.
 */
class OpenMicsEffect(
    /** Total open microphones, including the one actually being used. */
    val micCount: Int,
    seed: Int = 0,
    /** Everything the extra mics pick up, up or down, in dB. */
    spillDb: Double = 0.0,
) : StereoEffect {

    override val name: String = "open-mics-$micCount"

    private val random = Random(seed)

    /**
     * Distance of each spill mic, expressed as its delay in milliseconds.
     *
     * Spread widely and irregularly on purpose. Evenly spaced taps would produce
     * one tidy comb with an obvious pitch, which is a flanger, not a stage.
     */
    private val delaysMs = DoubleArray(maxOf(0, micCount - 1)) {
        4.0 + random.nextDouble() * 26.0
    }

    /** How far down each spill mic sits: further away, so quieter. */
    private val gainsDb = DoubleArray(maxOf(0, micCount - 1)) { index ->
        spillDb - 4.0 - (delaysMs[index] / 30.0) * 7.0
    }

    private var sampleRate = 0
    private var lineLeft = FloatArray(0)
    private var lineRight = FloatArray(0)
    private var writeIndex = 0
    private var delaySamples = IntArray(0)
    private var gains = DoubleArray(0)

    /** Spill mics are further away, so they lose top end. */
    private val tilt = ArrayList<Biquad>()

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        delaySamples = IntArray(delaysMs.size) { (delaysMs[it] / 1000.0 * sampleRate).toInt() }
        gains = DoubleArray(gainsDb.size) { decibelsToLinear(gainsDb[it]) }

        val longest = (delaySamples.maxOrNull() ?: 0) + 4
        lineLeft = FloatArray(longest)
        lineRight = FloatArray(longest)

        tilt.clear()
        if (delaysMs.isNotEmpty()) {
            val coefficients = BiquadDesign.highShelf(4000.0, sampleRate, -5.0)
            tilt += Biquad(coefficients)
            tilt += Biquad(coefficients)
        }
        reset()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (lineLeft.isEmpty() || delaySamples.isEmpty()) return
        val length = lineLeft.size

        var i = 0
        while (i < frames * 2) {
            val dryLeft = buffer[i].toDouble()
            val dryRight = buffer[i + 1].toDouble()

            lineLeft[writeIndex] = dryLeft.toFloat()
            lineRight[writeIndex] = dryRight.toFloat()

            var spillLeft = 0.0
            var spillRight = 0.0
            for (tap in delaySamples.indices) {
                var read = writeIndex - delaySamples[tap]
                if (read < 0) read += length
                spillLeft += lineLeft[read] * gains[tap]
                spillRight += lineRight[read] * gains[tap]
            }

            if (tilt.size == 2) {
                spillLeft = tilt[0].process(spillLeft)
                spillRight = tilt[1].process(spillRight)
            }

            buffer[i] = (dryLeft + spillLeft).toFloat()
            buffer[i + 1] = (dryRight + spillRight).toFloat()

            writeIndex += 1
            if (writeIndex >= length) writeIndex = 0
            i += 2
        }
    }

    override fun reset() {
        lineLeft.fill(0f)
        lineRight.fill(0f)
        writeIndex = 0
        tilt.forEach { it.reset() }
    }
}

/**
 * A system driven past its headroom.
 *
 * Stated as how far into clipping it is being pushed rather than as a
 * percentage of total harmonic distortion. THD is only properly defined for a
 * sine wave; on music it depends on the programme as much as the processing,
 * so a "2% THD" label would be a number the listener could not verify and
 * could not act on. "3 dB into clipping" is what a meter shows and what the
 * engineer does something about.
 *
 * Two things here were wrong in an earlier version and are worth recording,
 * because both made the exercise measure the wrong thing:
 *
 * 1. The threshold was a fixed level below full scale. Programme quieter than
 *    that never reached it, so the gentler settings did nothing at all and the
 *    listener was asked to grade silence. The threshold now follows the
 *    material's own peaks, which is also what "headroom" means in practice.
 * 2. Level was restored by undoing the drive, which over-corrected: clipping
 *    has already removed the peaks, so the result came out several decibels
 *    quieter. Quieter is just as strong a cue as louder, and a listener would
 *    have learned to spot the level rather than the distortion. Output level is
 *    now matched to input by measurement.
 */
class ClippingEffect(
    /** How far the signal is driven above the clipping point, in dB. */
    val driveDb: Double,
    /**
     * Hard clipping, as a converter or a digital limiter does it, against the
     * soft knee of an overdriven analogue stage. Hard clipping produces higher
     * harmonics and sounds brittle; soft clipping sounds thick before it
     * sounds broken.
     */
    val hard: Boolean = true,
) : StereoEffect {

    override val name: String = "clip-${driveDb}dB-${if (hard) "hard" else "soft"}"

    private var sampleRate = 0
    private var headroom = 1.0

    /** Peak follower, fast up and slow down, so the threshold tracks material. */
    private var peak = 0.0
    private var peakRelease = 0.0

    /** Matched pair of level followers, used to hold the output where the input was. */
    private var inputPower = 0.0
    private var outputPower = 0.0
    private var powerCoefficient = 0.0
    private var makeUp = 1.0

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        headroom = decibelsToLinear(-driveDb)
        // Two seconds: long enough that the threshold does not breathe with the
        // music, short enough to settle within a listening segment.
        peakRelease = exp(-1.0 / (2.0 * sampleRate))
        // Half a second on the level match, which is far slower than any
        // programme detail, so it corrects the offset without acting as a
        // compressor.
        powerCoefficient = exp(-1.0 / (0.5 * sampleRate))
        reset()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (sampleRate == 0) return

        var i = 0
        while (i < frames * 2) {
            val inLeft = buffer[i].toDouble()
            val inRight = buffer[i + 1].toDouble()

            val loudest = maxOf(abs(inLeft), abs(inRight))
            peak = if (loudest > peak) loudest else peak * peakRelease

            // Clipping starts this far below the material's own peaks, so the
            // drive figure means the same thing whatever the programme level.
            val threshold = (peak * headroom).coerceAtLeast(1e-6)

            val clippedLeft = clip(inLeft, threshold)
            val clippedRight = clip(inRight, threshold)

            inputPower = inputPower * powerCoefficient +
                (1 - powerCoefficient) * (inLeft * inLeft + inRight * inRight)
            outputPower = outputPower * powerCoefficient +
                (1 - powerCoefficient) * (clippedLeft * clippedLeft + clippedRight * clippedRight)

            if (outputPower > 1e-12) {
                // Bounded, so a near-silent passage cannot produce a huge
                // correction on the first loud note after it.
                makeUp = sqrt(inputPower / outputPower).coerceIn(0.25, 4.0)
            }

            buffer[i] = (clippedLeft * makeUp).toFloat()
            buffer[i + 1] = (clippedRight * makeUp).toFloat()
            i += 2
        }
    }

    private fun clip(x: Double, threshold: Double): Double =
        if (hard) x.coerceIn(-threshold, threshold) else threshold * tanh(x / threshold)

    override fun reset() {
        peak = 0.0
        inputPower = 0.0
        outputPower = 0.0
        makeUp = 1.0
    }
}

