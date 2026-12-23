package com.upmixtrainer.training

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.RECORDINGS
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Holds [MaterialChoice] to a measurement: how much each exercise really
 * changes each built-in track, in decibels the listener can hear.
 */
class MaterialUsefulnessTest {

    /** The start of one built-in track, level-matched. */
    private class Excerpt(val id: String, val samples: FloatArray) {
        val ears = spectra(samples, midSide = false)
        val midSide by lazy { spectra(samples, midSide = true) }

        /** Threshold of hearing in quiet per band, with the programme at 75 dB SPL. */
        val threshold: DoubleArray = run {
            val power = ears.sumOf { frame -> frame.sum() } / (2 * ears.size)
            DoubleArray(BANDS_HZ.size) { band ->
                val kHz = BANDS_HZ[band] / 1000
                val quiet = 3.64 * kHz.pow(-0.8) - 6.5 * exp(-0.6 * (kHz - 3.3).pow(2)) + 1e-3 * kHz.pow(4)
                power * 10.0.pow((quiet - 75.0) / 10)
            }
        }
    }

    /** Mean and smallest change over the options of one level, in dB. */
    private class Change(val mean: Double, val smallest: Double)

    private fun change(exercise: Exercise, level: LevelDefinition, excerpt: Excerpt): Change {
        val options = level.optionValues
        // Every second one where there are many: they are neighbouring frequencies.
        val tried = options.filterIndexed { i, _ -> options.size <= 10 || i % 2 == 0 || i == options.lastIndex }
        val changes = tried.map { value ->
            val processed = excerpt.samples.copyOf()
            val effect = exercise.createEffect(value, level, exercise.levelCompensationAvailable)
            effect.prepare(REFERENCE_SAMPLE_RATE)
            effect.process(processed, FRAMES)
            audibleChangeDb(exercise, excerpt, processed)
        }
        return Change(changes.average(), changes.min())
    }

    /**
     * Mean absolute change over all bands and moments, those below the
     * threshold of hearing counting as unchanged. The app matches levels, so a
     * change common to all of them is taken out, unless level is the question.
     */
    private fun audibleChangeDb(exercise: Exercise, excerpt: Excerpt, processed: FloatArray): Double {
        val isWidth = exercise is StereoWidthExercise
        val before = if (isWidth) excerpt.midSide else excerpt.ears
        val after = spectra(processed, midSide = isWidth)
        val changes = mutableListOf<Double>()
        var cells = 0
        // The first frames hold the effects' own start-up.
        for (frame in 4 until before.size) {
            for (cell in before[frame].indices) {
                val threshold = excerpt.threshold[cell % BANDS_HZ.size]
                val x = max(before[frame][cell], threshold)
                val y = max(after[frame][cell], threshold)
                cells += 1
                if (x > threshold || y > threshold) changes += 10 * log10(y / x)
            }
        }
        val common = if (exercise is LevelMatchExercise || changes.isEmpty()) 0.0 else changes.average()
        return changes.sumOf { abs(it - common) } / cells
    }

    /**
     * Share of each track: 1.0 is changed as much as the recording that shows
     * [exercise] best, over an easy and a hard level.
     */
    private fun shares(exercise: Exercise): Map<String, Double> {
        val recordings = RECORDINGS.map { it.externalId }
        val perLevel = listOf(1, 5).map { number ->
            val level = exercise.levels.first { it.level == number }
            val changes = excerpts.parallelStream()
                .map { excerpt -> excerpt.id to change(exercise, level, excerpt) }
                .collect(Collectors.toList()).toMap()
            val bestMean = recordings.maxOf { changes.getValue(it).mean }
            val bestSmallest = recordings.maxOf { changes.getValue(it).smallest }
            changes.mapValues { (_, change) -> (change.mean / bestMean + change.smallest / bestSmallest) / 2 }
        }
        return excerpts.associate { excerpt -> excerpt.id to perLevel.map { it.getValue(excerpt.id) }.average() }
    }

    @Test
    fun `each exercise plays only tracks on which its effect can be heard`() {
        val offenders = mutableListOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            val accepted = MaterialChoice.builtInFor(exercise.id) ?: continue
            val shares = shares(exercise)
            val ranked = accepted.sortedByDescending { shares.getValue(it) }
            for ((rank, id) in ranked.withIndex()) {
                val share = shares.getValue(id)
                val useful = share >= 0.5 || (rank < 3 && share >= 0.2)
                if (!useful) offenders += "${exercise.id} on $id: ${"%.2f".format(share * 100)} %"
            }
        }
        assertTrue("These tracks hardly show the effect:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }

    @Test
    fun `width changes nothing on a mono track`() {
        val exercise = StereoWidthExercise()
        val changes = excerpts.associate { it.id to change(exercise, exercise.levels.first(), it) }
        for (id in listOf(BuiltInSignalProvider.SPEECH, BuiltInSignalProvider.PINK_NOISE_MONO)) {
            assertTrue("$id: ${changes.getValue(id).mean} dB", changes.getValue(id).mean < 0.2)
        }
        for (id in MaterialChoice.builtInFor(exercise.id)!!) {
            assertTrue("$id: ${changes.getValue(id).mean} dB", changes.getValue(id).mean > 2.0)
        }
    }

    private companion object {
        /** Ten seconds from the start of each track. */
        const val FRAMES = 10 * REFERENCE_SAMPLE_RATE
        const val WINDOW = 4096
        const val HOP = WINDOW / 2

        /** Third octaves from 40 Hz to 16 kHz. */
        val BANDS_HZ = DoubleArray(27) { 40 * 2.0.pow(it / 3.0) }

        val HANN = DoubleArray(WINDOW) { 0.5 - 0.5 * cos(2 * PI * it / WINDOW) }

        /** Loaded once for the whole class. */
        val excerpts: List<Excerpt> by lazy {
            val provider = BuiltInSignalProvider()
            BuiltInSignalProvider.SIGNALS.map { reference ->
                val samples = FloatArray(FRAMES * 2)
                runBlocking { provider.load(reference, REFERENCE_SAMPLE_RATE) }.loop.read(samples, FRAMES)
                Loudness.normaliseInPlace(samples)
                Excerpt(reference.externalId, samples)
            }
        }

        /** Power per moment: the bands of the first signal, then those of the second. */
        fun spectra(samples: FloatArray, midSide: Boolean): List<DoubleArray> =
            (0 until (samples.size / 2 - WINDOW) / HOP).map { frame ->
                // Two real signals in one transform, told apart by symmetry.
                val re = DoubleArray(WINDOW)
                val im = DoubleArray(WINDOW)
                for (i in 0 until WINDOW) {
                    val left = samples[(frame * HOP + i) * 2] * HANN[i]
                    val right = samples[(frame * HOP + i) * 2 + 1] * HANN[i]
                    re[i] = if (midSide) (left + right) / 2 else left
                    im[i] = if (midSide) (left - right) / 2 else right
                }
                transform(re, im)

                val powers = DoubleArray(BANDS_HZ.size * 2)
                for ((band, centre) in BANDS_HZ.withIndex()) {
                    val from = (centre * 0.891 * WINDOW / REFERENCE_SAMPLE_RATE).roundToInt()
                    val to = max(from + 1, (centre * 1.122 * WINDOW / REFERENCE_SAMPLE_RATE).roundToInt())
                    for (k in from until to) {
                        val m = WINDOW - k
                        powers[band] += ((re[k] + re[m]).pow(2) + (im[k] - im[m]).pow(2)) / 4
                        powers[BANDS_HZ.size + band] += ((im[k] + im[m]).pow(2) + (re[m] - re[k]).pow(2)) / 4
                    }
                }
                powers
            }

        /** Radix-2 Fourier transform in place. */
        fun transform(re: DoubleArray, im: DoubleArray) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
                j = j or bit
                if (i < j) {
                    re[i] = re[j].also { re[j] = re[i] }
                    im[i] = im[j].also { im[j] = im[i] }
                }
            }
            var size = 2
            while (size <= n) {
                val half = size / 2
                for (k in 0 until half) {
                    val wr = cos(-2 * PI * k / size)
                    val wi = sin(-2 * PI * k / size)
                    for (a in k until n step size) {
                        val b = a + half
                        val xr = re[b] * wr - im[b] * wi
                        val xi = re[b] * wi + im[b] * wr
                        re[b] = re[a] - xr
                        im[b] = im[a] - xi
                        re[a] += xr
                        im[a] += xi
                    }
                }
                size *= 2
            }
        }
    }
}
