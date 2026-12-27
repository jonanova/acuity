package com.upmixtrainer.dsp

import com.upmixtrainer.language.Words
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Measures how much an effect changes broadband loudness, so the change can be
 * compensated (FR-9).
 *
 * Why measure rather than derive: a closed form exists for a Butterworth
 * low-pass on pink noise, but not for the width, ambience or compressor
 * categories. One measurement routine that works for every effect is worth more
 * than seven exact but category-specific formulas.
 */
object LevelCompensation {

    private const val MEASUREMENT_SECONDS = 2.0
    private const val BLOCK_FRAMES = 1024

    /**
     * Returns the gain in dB that restores the RMS of [effect]'s output to that
     * of its input, measured on decorrelated pink noise.
     *
     * The effect is consumed: pass a throw-away instance.
     */
    fun measureGainDb(effect: StereoEffect, sampleRate: Int): Double {
        val frames = (MEASUREMENT_SECONDS * sampleRate).toInt()
        val reference = PinkNoise.stereoBuffer(frames, leftSeed = 7, rightSeed = 11)
        val processed = reference.copyOf()

        effect.prepare(sampleRate)
        effect.reset()

        // Warm up so filter state settles before anything is measured; otherwise
        // the leading transient biases the RMS on steep filters.
        val warmup = FloatArray(BLOCK_FRAMES * 2)
        repeat(4) {
            System.arraycopy(reference, 0, warmup, 0, warmup.size)
            effect.process(warmup, BLOCK_FRAMES)
        }

        var offset = 0
        val block = FloatArray(BLOCK_FRAMES * 2)
        while (offset + BLOCK_FRAMES <= frames) {
            System.arraycopy(processed, offset * 2, block, 0, BLOCK_FRAMES * 2)
            effect.process(block, BLOCK_FRAMES)
            System.arraycopy(block, 0, processed, offset * 2, BLOCK_FRAMES * 2)
            offset += BLOCK_FRAMES
        }

        val referenceRms = Loudness.rmsDbfs(reference, offset)
        val processedRms = Loudness.rmsDbfs(processed, offset)
        return referenceRms - processedRms
    }

    /**
     * Returns the gain in dB that makes [excerpt] as loud through [effect] as
     * without it, to the ear (BS.1770) and on this very recording.
     *
     * Noise has as much treble and side signal as anything gets, so a gain
     * found on noise is off by up to 10 dB on music, and the listener could
     * answer by loudness.
     *
     * The effect is consumed: it has to be prepared again before it plays.
     */
    fun matchingGainDb(effect: StereoEffect, excerpt: FloatArray, sampleRate: Int): Double {
        val processed = excerpt.copyOf()
        effect.prepare(sampleRate)
        effect.reset()
        effect.process(processed, processed.size / 2)
        val gainDb = ProgrammeLoudness.lkfs(excerpt, sampleRate) - ProgrammeLoudness.lkfs(processed, sampleRate)
        return if (abs(gainDb) <= MAX_MATCHING_DB) gainDb else 0.0
    }

    /** More than any exercise needs: beyond it, one of the two is silent or broken. */
    private const val MAX_MATCHING_DB = 24.0
}

/** ISO 1/3-octave centre frequencies and conversions used across categories. */
object ThirdOctave {

    /** Nominal ISO 266 centre frequencies from 20 Hz to 20 kHz. */
    val CENTRES: List<Double> = listOf(
        20.0, 25.0, 31.5, 40.0, 50.0, 63.0, 80.0, 100.0, 125.0, 160.0,
        200.0, 250.0, 315.0, 400.0, 500.0, 630.0, 800.0, 1000.0, 1250.0, 1600.0,
        2000.0, 2500.0, 3150.0, 4000.0, 5000.0, 6300.0, 8000.0, 10000.0, 12500.0, 16000.0,
        20000.0,
    )

    /** Distance between two frequencies in 1/3-octave steps. */
    fun stepsBetween(a: Double, b: Double): Double {
        if (a <= 0.0 || b <= 0.0) return 0.0
        return 3.0 * ln(b / a) / ln(2.0)
    }

    /** Nearest nominal centre frequency to [frequencyHz]. */
    fun nearestCentre(frequencyHz: Double): Double =
        CENTRES.minByOrNull { kotlin.math.abs(stepsBetween(it, frequencyHz)) } ?: frequencyHz

    /** Centres within [range], inclusive. */
    fun centresIn(range: ClosedFloatingPointRange<Double>): List<Double> =
        CENTRES.filter { it in range }

    /** "1 kHz", "315 Hz", "12.5 kHz", in German "12,5 kHz". */
    fun format(frequencyHz: Double): Words = Words.figure(
        when {
            frequencyHz >= 999.5 -> "${((frequencyHz / 100).roundToInt() / 10.0).toString().removeSuffix(".0")} kHz"
            // The only standard band that is not a whole number.
            frequencyHz == 31.5 -> "31.5 Hz"
            else -> "${frequencyHz.roundToInt()} Hz"
        },
    )
}
