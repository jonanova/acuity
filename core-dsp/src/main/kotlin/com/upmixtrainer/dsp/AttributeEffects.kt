package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Adds broadband noise at a defined level below the programme.
 *
 * Used for the noisy / noise-free attribute. The noise is pink rather than
 * white because analogue noise floors, tape hiss and converter noise are all
 * closer to pink, and white noise is far easier to spot than the fault this
 * exercise is meant to train.
 */
class NoiseInjectionEffect(
    /** Noise level relative to the programme, in dB. Negative values are quieter. */
    var noiseLevelDb: Double,
    private val seed: Int = 17,
) : StereoEffect {

    override val name: String = "noise-${noiseLevelDb}dB"

    private var left = PinkNoise(seed)
    private var right = PinkNoise(seed + 1)

    /**
     * Programme level the noise is referenced to. Material is normalised to a
     * common target (FR-19), so referencing that target rather than measuring
     * each block keeps the noise steady instead of pumping with the music.
     */
    private val programmeLevelDbfs = Loudness.DEFAULT_TARGET_DBFS_RMS

    /**
     * Scale that brings the generator's own output to 0 dBFS RMS.
     *
     * Measured rather than assumed: the pink filter's gain is a property of its
     * coefficients, and guessing it put the injected noise several decibels
     * away from the level the exercise claims to be training.
     */
    private var calibration = 1.0

    override fun prepare(sampleRate: Int) {
        calibration = 1.0 / measureGeneratorRms(seed)
        reset()
    }

    private fun measureGeneratorRms(seed: Int): Double {
        val generator = PinkNoise(seed)
        var sum = 0.0
        repeat(CALIBRATION_SAMPLES) {
            val v = generator.next()
            sum += v * v
        }
        return kotlin.math.sqrt(sum / CALIBRATION_SAMPLES).coerceAtLeast(1e-12)
    }

    override fun process(buffer: FloatArray, frames: Int) {
        val gain = (calibration * decibelsToLinear(programmeLevelDbfs + noiseLevelDb)).toFloat()
        var i = 0
        while (i < frames * 2) {
            buffer[i] += (left.next() * gain).toFloat()
            buffer[i + 1] += (right.next() * gain).toFloat()
            i += 2
        }
    }

    override fun reset() {
        left = PinkNoise(seed)
        right = PinkNoise(seed + 1)
    }

    private companion object {
        const val CALIBRATION_SAMPLES = 48_000
    }
}

/**
 * Adds mains hum: a fundamental plus its harmonics.
 *
 * Real hum is never a pure sine. Ground loops and poor power supplies produce a
 * buzz rich in harmonics, and the harmonics are usually what gives it away on a
 * small speaker, so training on a pure tone would not transfer.
 */
class HumEffect(
    /** Hum level relative to the programme, in dB. */
    var humLevelDb: Double,
    /** 50 Hz in Europe, 60 Hz in North America. */
    var fundamentalHz: Double = 50.0,
    /** Ten reach 500 Hz: small speakers play nothing of the lowest few. */
    private val harmonics: Int = 10,
) : StereoEffect {

    override val name: String = "hum-${fundamentalHz}Hz-${humLevelDb}dB"

    private var sampleRate = 48_000
    private var phase = 0.0

    /**
     * Scale that brings the harmonic stack to 0 dBFS RMS.
     *
     * Derived from the series rather than assumed, so changing [harmonics] does
     * not silently change how loud the hum is at a given setting.
     */
    private var calibration = 1.0

    private val programmeLevelDbfs = Loudness.DEFAULT_TARGET_DBFS_RMS

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        // Sines at distinct frequencies are uncorrelated, so their powers add:
        // RMS is sqrt(sum of (1/n)^2 / 2).
        var power = 0.0
        for (harmonic in 1..harmonics) {
            val amplitude = 1.0 / harmonic
            power += amplitude * amplitude / 2.0
        }
        calibration = 1.0 / kotlin.math.sqrt(power).coerceAtLeast(1e-12)
        phase = 0.0
    }

    override fun process(buffer: FloatArray, frames: Int) {
        val gain = calibration * decibelsToLinear(programmeLevelDbfs + humLevelDb)
        val increment = 2.0 * PI * fundamentalHz / sampleRate

        var i = 0
        while (i < frames * 2) {
            var value = 0.0
            for (harmonic in 1..harmonics) {
                // 1/n falloff: the classic buzz rather than a clean tone.
                value += sin(phase * harmonic) / harmonic
            }
            val sample = (value * gain).toFloat()
            // Hum appears equally in both channels, as it does in a real ground
            // loop, so it sits in the centre of the image.
            buffer[i] += sample
            buffer[i + 1] += sample

            phase += increment
            if (phase > 2.0 * PI) phase -= 2.0 * PI
            i += 2
        }
    }

    override fun reset() {
        phase = 0.0
    }
}

/**
 * Narrow resonant peaks, the audible signature of "coloured" reproduction.
 *
 * A single high-Q peak is what a cabinet resonance, a standing wave or a badly
 * damped driver sounds like. Several at unrelated frequencies is what makes a
 * system sound coloured rather than merely equalised, so the effect stacks a
 * few.
 */
class ColourationEffect(
    /** Peak height in dB. Higher is more obviously coloured. */
    var amountDb: Double,
    private val frequenciesHz: List<Double> = DEFAULT_FREQUENCIES,
    private val q: Double = 12.0,
) : StereoEffect, MagnitudeResponse {

    override val name: String = "colour-${amountDb}dB"

    private var sampleRate = 0
    private var left: Array<Biquad> = emptyArray()
    private var right: Array<Biquad> = emptyArray()

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        left = Array(frequenciesHz.size) { Biquad() }
        right = Array(frequenciesHz.size) { Biquad() }
        design()
    }

    private fun design() {
        if (sampleRate <= 0) return
        for (i in frequenciesHz.indices) {
            // Alternating sign gives peaks and dips, which is what an uneven
            // response actually looks like; all-positive would just sound like
            // a loudness boost.
            val gain = if (i % 2 == 0) amountDb else -amountDb
            val coefficients = BiquadDesign.peaking(frequenciesHz[i], sampleRate, q, gain)
            left[i].coefficients = coefficients
            right[i].coefficients = coefficients
        }
    }

    override fun magnitudeDbAt(frequencyHz: Double): Double {
        var total = 0.0
        for (section in left) {
            total += linearToDecibels(section.coefficients.magnitudeAt(frequencyHz, sampleRate))
        }
        return total
    }

    override fun process(buffer: FloatArray, frames: Int) {
        var i = 0
        while (i < frames * 2) {
            var l = buffer[i].toDouble()
            var r = buffer[i + 1].toDouble()
            for (s in left.indices) {
                l = left[s].process(l)
                r = right[s].process(r)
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

    private companion object {
        /** Deliberately not harmonically related, so this is not heard as pitch. */
        val DEFAULT_FREQUENCIES = listOf(430.0, 1270.0, 3100.0)
    }
}

/**
 * Compact stereo reverberation for the reverberant / dry attribute.
 *
 * A Schroeder design: parallel comb filters into series all-passes. It is not a
 * convincing room simulation and is not meant to be. What the exercise needs is
 * a controllable, uncoloured sense of decay that can be dialled down toward the
 * threshold of audibility, and this delivers that on an audio thread without
 * convolution.
 *
 * The amount is a **wet/dry mix percentage**, the control every reverb plugin
 * exposes, so a larger number means more reverberation. An earlier version used
 * wet level in dB, which meant "-6 dB" was wetter than "-18 dB" and read
 * backwards to anyone used to a mix knob.
 */
class ReverbEffect(
    /** Wet proportion, 0 to 100 per cent. Higher is more reverberant. */
    var mixPercent: Double,
    /** Approximate RT60 in seconds. */
    var decaySeconds: Double = 1.2,
) : StereoEffect {

    override val name: String = "reverb-${mixPercent}pc"

    private var combsLeft: Array<Comb> = emptyArray()
    private var combsRight: Array<Comb> = emptyArray()
    private var allPassLeft: Array<AllPass> = emptyArray()
    private var allPassRight: Array<AllPass> = emptyArray()

    override fun prepare(sampleRate: Int) {
        // Mutually prime-ish delays avoid the metallic ring that comes from
        // related comb lengths. The right channel is offset so the tail is
        // decorrelated and sounds like a space rather than a mono echo.
        val combDelaysMs = listOf(29.7, 37.1, 41.1, 43.7)
        val allPassDelaysMs = listOf(5.0, 1.7)

        combsLeft = combDelaysMs.map { Comb(it, sampleRate, decaySeconds) }.toTypedArray()
        combsRight = combDelaysMs.map { Comb(it * 1.08, sampleRate, decaySeconds) }.toTypedArray()
        allPassLeft = allPassDelaysMs.map { AllPass(it, sampleRate) }.toTypedArray()
        allPassRight = allPassDelaysMs.map { AllPass(it * 1.08, sampleRate) }.toTypedArray()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        val mix = (mixPercent / 100.0).coerceIn(0.0, 1.0)
        val dryGain = 1.0 - mix
        val wetGain = mix * WET_MAKEUP

        var i = 0
        while (i < frames * 2) {
            val dryL = buffer[i].toDouble()
            val dryR = buffer[i + 1].toDouble()

            var wetL = 0.0
            for (comb in combsLeft) wetL += comb.process(dryL)
            wetL /= combsLeft.size
            for (allPass in allPassLeft) wetL = allPass.process(wetL)

            var wetR = 0.0
            for (comb in combsRight) wetR += comb.process(dryR)
            wetR /= combsRight.size
            for (allPass in allPassRight) wetR = allPass.process(wetR)

            buffer[i] = (dryL * dryGain + wetL * wetGain).toFloat()
            buffer[i + 1] = (dryR * dryGain + wetR * wetGain).toFloat()
            i += 2
        }
    }

    override fun reset() {
        combsLeft.forEach { it.reset() }
        combsRight.forEach { it.reset() }
        allPassLeft.forEach { it.reset() }
        allPassRight.forEach { it.reset() }
    }

    private companion object {
        /**
         * Brings the comb network output up to roughly the level of its input,
         * so a mix percentage corresponds to what a plugin of the same setting
         * would do. Measured against the network rather than assumed.
         */
        const val WET_MAKEUP = 3.2
    }

    /** Feedback comb with a one-pole damping filter in the loop. */
    private class Comb(delayMs: Double, sampleRate: Int, decaySeconds: Double) {
        private val line = FloatArray((delayMs / 1000.0 * sampleRate).toInt().coerceAtLeast(1))
        private var index = 0
        private var damped = 0.0

        /** Feedback for the requested decay: g = 10^(-3 * delay / RT60). */
        private val feedback = 10.0.pow(-3.0 * (delayMs / 1000.0) / decaySeconds).coerceIn(0.0, 0.98)
        private val damping = 0.25

        fun process(input: Double): Double {
            val output = line[index].toDouble()
            damped = output * (1.0 - damping) + damped * damping
            line[index] = (input + damped * feedback).toFloat()
            index = (index + 1) % line.size
            return output
        }

        fun reset() {
            line.fill(0f)
            damped = 0.0
            index = 0
        }
    }

    /** Schroeder all-pass: diffuses the comb output without colouring it. */
    private class AllPass(delayMs: Double, sampleRate: Int) {
        private val line = FloatArray((delayMs / 1000.0 * sampleRate).toInt().coerceAtLeast(1))
        private var index = 0
        private val gain = 0.5

        fun process(input: Double): Double {
            val delayed = line[index].toDouble()
            val output = -input + delayed
            line[index] = (input + delayed * gain).toFloat()
            index = (index + 1) % line.size
            return output
        }

        fun reset() {
            line.fill(0f)
            index = 0
        }
    }
}

