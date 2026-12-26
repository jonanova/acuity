package com.upmixtrainer.training

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.media.BuiltInSignalProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Every answer has to be there at one ordinary volume. Turning the speakers up
 * for a quiet step moves the listener's reference for all the others.
 *
 * The sounds are compared as an ear would get them: in the bands of hearing
 * (ERB, Glasberg and Moore 1990), over the threshold of hearing (ISO 226:2003)
 * and the noise of a quiet living room (NR 20, about 32 dBA), with the music at
 * 65 dB SPL. Once on full-range speakers and once on small ones, which play
 * little below 100 Hz. A model, not a listener: it finds what cannot be heard,
 * not what is easy.
 */
class OneVolumeTest {

    /** Exercises whose steps get quieter, or deeper than small speakers play. */
    private val ids = listOf(
        "attr-noisy", "attr-hum", "live-room-modes", "live-stage-wash", "cat02-highpass",
        "cat01-lowpass", "cat03-band-id", "dyn-distortion", "attr-reverberant",
    )

    private class Sound(val full: Array<DoubleArray>, val small: Array<DoubleArray>)

    @Test
    fun `every step can be heard without turning the volume up`() {
        val provider = BuiltInSignalProvider()
        val materials = BuiltInSignalProvider.SIGNALS.associate {
            it.externalId to runBlocking { provider.load(it, REFERENCE_SAMPLE_RATE) }
        }
        class Case(val exercise: Exercise, val track: String, val start: Int)
        // The app starts at any of the passages that suit the exercise: the outer two and the middle one stand for them.
        val work = ids.map { CategoryRegistry.exercise(it) }.flatMap { exercise ->
            MaterialChoice.builtInFor(exercise.id)!!.flatMap { track ->
                val starts = materials.getValue(track).analysis!!.bestStarts(exercise.materialPreference).sorted()
                listOf(starts.first(), starts[starts.size / 2], starts.last()).distinct().map { Case(exercise, track, it) }
            }
        }
        val found = work.parallelStream().map { case ->
            val material = materials.getValue(case.track)
            val dry = FloatArray(FRAMES * 2)
            synchronized(material) {
                material.loop.seek(case.start)
                material.loop.read(dry, FRAMES)
            }
            inaudibleSteps(case.exercise, case.track, dry)
        }.collect(Collectors.toList()).flatten()

        assertTrue("Not audible at one volume:\n" + found.joinToString("\n"), found.isEmpty())
    }

    private fun inaudibleSteps(exercise: Exercise, track: String, dry: FloatArray): List<String> {
        val reference = analyse(dry)
        val rendered = HashMap<Pair<Double, Double?>, Sound>()
        fun sound(value: Double, level: LevelDefinition) = rendered.getOrPut(value to level.parameter) {
            val wet = dry.copyOf()
            val effect = exercise.createEffect(value, level, exercise.levelCompensationAvailable)
            effect.prepare(REFERENCE_SAMPLE_RATE)
            effect.process(wet, FRAMES)
            analyse(wet)
        }
        // Clipping touches only the peaks, so the few loudest moments count.
        val share = if (exercise is DistortionExercise) 0.98 else 0.9

        return exercise.levels.flatMap { level ->
            val steps = if (exercise.taskTypeFor(level) == TaskType.DISCRIMINATE) {
                listOf(null to exercise.intervalValue(level))
            } else {
                val options = level.optionValues.sortedWith(compareBy({ it < 0 }, { it }))
                options.map { null to it } + options.zipWithNext()
            }
            steps.mapNotNull { (from, to) ->
                val a = if (from == null) reference else sound(from, level)
                val b = sound(to, level)
                val full = changeDb(a.full, b.full, share)
                val small = changeDb(a.small, b.small, share)
                if (min(full, small) >= AUDIBLE_DB) null
                else "${exercise.id} level ${level.level} on $track, ${from ?: "untouched"} to $to: " +
                    "%.1f dB, small speakers %.1f dB".format(full, small)
            }
        }
    }

    /** The largest change in any band of hearing that lasts for at least the rest of the moments after [share]. */
    private fun changeDb(a: Array<DoubleArray>, b: Array<DoubleArray>, share: Double): Double =
        BANDS_HZ.indices.maxOf { band ->
            val changes = DoubleArray(a.size - 2) {
                val ratio = (b[it + 2][band] + BACKGROUND[band]) / (a[it + 2][band] + BACKGROUND[band])
                max(ratio, 1 / ratio)
            }
            changes.sort()
            10 * log10(changes[(changes.size * share).toInt()])
        }

    /** Power per moment and band of hearing, in multiples of the threshold of hearing. */
    private fun analyse(samples: FloatArray): Sound {
        val moments = (FRAMES - LONG) / HOP
        val full = Array(moments) { DoubleArray(BANDS_HZ.size) }
        val small = Array(moments) { DoubleArray(BANDS_HZ.size) }
        for (moment in 0 until moments) for (size in listOf(LONG, SHORT)) {
            // Long windows tell low bands apart, short ones follow the gaps higher up.
            val from = moment * HOP + (LONG - size) / 2
            val window = WINDOWS.getValue(size)
            val re = DoubleArray(size) { samples[(from + it) * 2] * window[it] }
            val im = DoubleArray(size) { samples[(from + it) * 2 + 1] * window[it] }
            transform(re, im)
            val scale = 1 / (size * window.sumOf { it * it }) / PROGRAMME_POWER * 10.0.pow(PLAYBACK_DB_SPL / 10)
            for ((band, centre) in BANDS_HZ.withIndex()) {
                if ((centre < 400) != (size == LONG)) continue
                val first = max(1, ((centre - erb(centre) / 2) * size / REFERENCE_SAMPLE_RATE).roundToInt())
                val last = max(first + 1, ((centre + erb(centre) / 2) * size / REFERENCE_SAMPLE_RATE).roundToInt())
                for (k in first until last) {
                    // Both ears together: the two channels sit in one transform.
                    val m = size - k
                    val hz = k * REFERENCE_SAMPLE_RATE.toDouble() / size
                    val power = (re[k] * re[k] + im[k] * im[k] + re[m] * re[m] + im[m] * im[m]) *
                        scale / 10.0.pow(thresholdDb(hz) / 10)
                    full[moment][band] += power
                    small[moment][band] += power / (1 + (SMALL_SPEAKER_HZ / hz).pow(8))
                }
            }
        }
        return Sound(full, small)
    }

    private companion object {
        const val PLAYBACK_DB_SPL = 65.0
        const val SMALL_SPEAKER_HZ = 100.0

        /** About the smallest change of level in one band that people notice. */
        const val AUDIBLE_DB = 1.0

        const val FRAMES = 8 * REFERENCE_SAMPLE_RATE
        const val LONG = 8192
        const val SHORT = 2048
        const val HOP = 4096
        val WINDOWS = listOf(LONG, SHORT).associateWith { n -> DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) } }

        /** Both channels at the level every track is normalised to. */
        val PROGRAMME_POWER = 2 * 10.0.pow(Loudness.DEFAULT_TARGET_DBFS_RMS / 10)

        val HZ = doubleArrayOf(
            20.0, 25.0, 31.5, 40.0, 50.0, 63.0, 80.0, 100.0, 125.0, 160.0, 200.0, 250.0, 315.0, 400.0, 500.0,
            630.0, 800.0, 1000.0, 1250.0, 1600.0, 2000.0, 2500.0, 3150.0, 4000.0, 5000.0, 6300.0, 8000.0, 10_000.0,
            12_500.0, 16_000.0,
        )

        /** Threshold of hearing at [HZ], ISO 226:2003; the last value extrapolated. */
        val THRESHOLD_DB = doubleArrayOf(
            78.5, 68.7, 59.5, 51.1, 44.0, 37.5, 31.5, 26.5, 22.1, 17.9, 14.4, 11.4, 8.6, 6.2, 4.4,
            3.0, 2.2, 2.4, 3.5, 1.7, -1.3, -4.2, -6.0, -5.4, -1.5, 6.0, 12.6, 13.9,
            12.3, 40.0,
        )

        /** Noise rating curve NR 20, per octave. */
        val OCTAVES_HZ = doubleArrayOf(31.5, 63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0)
        val NR_20_DB = doubleArrayOf(69.0, 51.0, 39.0, 31.0, 24.0, 20.0, 17.0, 14.0, 13.0)

        fun erb(hz: Double) = 24.7 * (4.37 * hz / 1000 + 1)

        val BANDS_HZ = DoubleArray(37) { (10.0.pow((it + 1) / 21.4) - 1) / 4.37 * 1000 }

        fun interpolate(hz: Double, xs: DoubleArray, ys: DoubleArray): Double {
            val x = hz.coerceIn(xs.first(), xs.last())
            val i = xs.indexOfLast { it <= x }.coerceAtMost(xs.size - 2)
            return ys[i] + (ys[i + 1] - ys[i]) * ln(x / xs[i]) / ln(xs[i + 1] / xs[i])
        }

        fun thresholdDb(hz: Double) = interpolate(hz, HZ, THRESHOLD_DB) + max(0.0, 40 * ln(HZ.first() / hz) / ln(2.0))

        /**
         * What a sound has to compete with in each band, in the same unit: the
         * room, and hearing itself. A sound at the threshold in a silent room
         * then counts as a change of exactly 1 dB.
         */
        val BACKGROUND = DoubleArray(BANDS_HZ.size) { band ->
            val centre = BANDS_HZ[band]
            var power = 1 / (10.0.pow(0.1) - 1)
            var hz = max(5.0, centre - erb(centre) / 2)
            while (hz < centre + erb(centre) / 2) {
                // An octave is 0.707 of its centre wide.
                val perHz = interpolate(hz, OCTAVES_HZ, NR_20_DB) - 10 * log10(0.707 * hz)
                power += 10.0.pow((perHz - thresholdDb(hz)) / 10)
                hz += 1
            }
            power
        }
    }
}
