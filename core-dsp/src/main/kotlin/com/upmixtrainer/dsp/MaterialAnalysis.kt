package com.upmixtrainer.dsp

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * What kind of passage an exercise needs in order to be answerable.
 *
 * Not every part of a track can demonstrate every effect. A compressor is
 * inaudible on a sustained pad no matter how hard it is working, and a 16 kHz
 * low-pass is inaudible on a bass solo. Starting at a random point is good for
 * preventing memorisation, but on its own it makes a fraction of questions
 * impossible rather than hard, which teaches nothing and reads as a broken app.
 */
enum class MaterialPreference {
    /** Any passage with signal in it. */
    ANY,

    /** Peaks, hits and decays: what a compressor needs to show itself. */
    TRANSIENT_RICH,

    /** Energy across the whole spectrum, so filters and EQ have something to act on. */
    BROADBAND,

    /** Real stereo content, so pan, width and delay changes are visible in the image. */
    STEREO_RICH,

    /** Audible programme with pauses or quiet moments, where noise is not masked. */
    QUIET_MOMENTS,
}

/**
 * Measurements for one candidate starting point in a piece of material.
 *
 * All values are cheap time-domain or filtered-band measurements. A full
 * spectral analysis would be more precise but this runs on every imported file
 * and the ranking only has to be good enough to prefer a usable passage over an
 * unusable one.
 */
data class SegmentAnalysis(
    val startFrame: Int,
    val rmsDbfs: Double,
    /** Peak above RMS. High means percussive, low means sustained or squashed. */
    val crestFactorDb: Double,
    /** Fraction of short windows that jump sharply in level. */
    val transientDensity: Double,
    /** Spread of energy across low, mid and high bands; 1.0 is perfectly even. */
    val spectralSpread: Double,
    /** Side energy relative to mid. 0.0 is mono. */
    val stereoRatio: Double,
    /**
     * How far the short windows lie below the common programme level, on
     * average. 0.0 is never below it, 1.0 is silence throughout.
     */
    val quietness: Double,
    /**
     * Fraction of short windows with programme in them, in whichever half of
     * the segment has less. 0.0 when a whole half is silent.
     */
    val audibleShare: Double,
) {
    /** True when the segment is too quiet to judge anything in. */
    val isSilent: Boolean get() = rmsDbfs < SILENCE_THRESHOLD_DBFS

    /**
     * How well this passage suits [preference], from 0.0 to roughly 1.0.
     *
     * Silence always scores zero: no exercise works on a gap.
     */
    fun scoreFor(preference: MaterialPreference): Double {
        if (isSilent) return 0.0
        val loudnessTerm = ((rmsDbfs + 40.0) / 20.0).coerceIn(0.0, 1.0)

        return when (preference) {
            MaterialPreference.ANY -> loudnessTerm

            // A compressor shows itself through level movement, so prefer
            // passages that have peaks to pull down and decays to lift.
            MaterialPreference.TRANSIENT_RICH -> {
                val crestTerm = ((crestFactorDb - 6.0) / 12.0).coerceIn(0.0, 1.0)
                0.55 * crestTerm + 0.30 * transientDensity.coerceIn(0.0, 1.0) + 0.15 * loudnessTerm
            }

            MaterialPreference.BROADBAND -> 0.75 * spectralSpread.coerceIn(0.0, 1.0) + 0.25 * loudnessTerm

            MaterialPreference.STEREO_RICH -> {
                val stereoTerm = (stereoRatio / 0.5).coerceIn(0.0, 1.0)
                0.75 * stereoTerm + 0.25 * loudnessTerm
            }

            // Noise hides behind the programme, so louder is not better here.
            // It only has to be loud enough to follow, and there throughout:
            // slow speech fills a third of the time, a silent intro nothing.
            MaterialPreference.QUIET_MOMENTS -> {
                val loudEnough = ((rmsDbfs - SILENCE_THRESHOLD_DBFS) / 10.0).coerceIn(0.0, 1.0)
                val throughout = (audibleShare * 3.0).coerceIn(0.0, 1.0)
                loudEnough * throughout * (0.75 * quietness + 0.25)
            }
        }
    }

    internal companion object {
        const val SILENCE_THRESHOLD_DBFS = -45.0
    }
}

/**
 * Ranked starting points for a piece of programme material.
 *
 * Computed once when a file is decoded, then reused for every question.
 */
class MaterialAnalysis(
    val segments: List<SegmentAnalysis>,
    val segmentFrames: Int,
) {

    /**
     * Start frames worth using for [preference], best first.
     *
     * @param topFraction how much of the ranked list to treat as usable.
     */
    fun bestStarts(
        preference: MaterialPreference,
        topFraction: Double = if (preference == MaterialPreference.QUIET_MOMENTS) QUIET_TOP_FRACTION else DEFAULT_TOP_FRACTION,
    ): List<Int> {
        val scored = segments
            .map { it to it.scoreFor(preference) }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }

        if (scored.isEmpty()) return segments.map { it.startFrame }

        val keep = (scored.size * topFraction).toInt().coerceAtLeast(1)
        return scored.take(keep).map { it.first.startFrame }
    }

    companion object {
        /**
         * Keep the better half of segments rather than only the single best.
         *
         * Always starting at the most transient-rich moment would make every
         * question use the same passage, which is exactly the memorisation
         * problem the random offset exists to avoid. Choosing at random from a
         * usable shortlist keeps variety and audibility at the same time. A
         * quarter was two places in a recording of 20 seconds, so an exercise
         * with two recordings played four passages over and over.
         */
        const val DEFAULT_TOP_FRACTION = 0.5

        /** Real pauses are rarer: beyond the best quarter, the programme hides a quiet noise. */
        const val QUIET_TOP_FRACTION = 0.25

        private const val DEFAULT_SEGMENT_SECONDS = 4.0
        private const val LEVEL_WINDOW_MS = 20.0
        private const val TRANSIENT_JUMP_DB = 6.0
        private const val QUIET_RANGE_DB = 40.0

        /**
         * Analyses [samples] (interleaved stereo) in overlapping segments.
         *
         * Segments overlap by half so that a transient near a boundary is not
         * split between two otherwise unremarkable segments.
         */
        fun analyse(
            samples: FloatArray,
            sampleRate: Int,
            segmentSeconds: Double = DEFAULT_SEGMENT_SECONDS,
        ): MaterialAnalysis {
            val totalFrames = samples.size / 2
            val segmentFrames = (segmentSeconds * sampleRate).toInt().coerceAtLeast(1)
            if (totalFrames < segmentFrames) {
                return MaterialAnalysis(
                    listOf(analyseSegment(samples, sampleRate, 0, totalFrames)),
                    totalFrames,
                )
            }

            val hop = segmentFrames / 2
            val segments = mutableListOf<SegmentAnalysis>()
            var start = 0
            while (start + segmentFrames <= totalFrames) {
                segments += analyseSegment(samples, sampleRate, start, segmentFrames)
                start += hop
            }
            return MaterialAnalysis(segments, segmentFrames)
        }

        private fun analyseSegment(
            samples: FloatArray,
            sampleRate: Int,
            startFrame: Int,
            frames: Int,
        ): SegmentAnalysis {
            var sumSquares = 0.0
            var peak = 0.0
            var midSquares = 0.0
            var sideSquares = 0.0

            for (frame in 0 until frames) {
                val index = (startFrame + frame) * 2
                val l = samples[index].toDouble()
                val r = samples[index + 1].toDouble()
                sumSquares += l * l + r * r
                peak = max(peak, max(abs(l), abs(r)))

                val mid = (l + r) * 0.5
                val side = (l - r) * 0.5
                midSquares += mid * mid
                sideSquares += side * side
            }

            val rms = sqrt(sumSquares / (frames * 2))
            val rmsDb = linearToDecibels(rms)
            val crest = if (rms <= 0.0) 0.0 else linearToDecibels(peak) - rmsDb
            val midRms = sqrt(midSquares / frames)
            val sideRms = sqrt(sideSquares / frames)
            val stereoRatio = if (midRms <= 1e-9) 0.0 else sideRms / midRms
            val levels = windowLevels(samples, sampleRate, startFrame, frames)

            return SegmentAnalysis(
                startFrame = startFrame,
                rmsDbfs = rmsDb,
                crestFactorDb = crest,
                transientDensity = transientDensity(levels),
                spectralSpread = spectralSpread(samples, sampleRate, startFrame, frames),
                stereoRatio = stereoRatio,
                quietness = quietness(levels),
                audibleShare = audibleShare(levels),
            )
        }

        /** Level in dBFS of each short window. */
        private fun windowLevels(
            samples: FloatArray,
            sampleRate: Int,
            startFrame: Int,
            frames: Int,
        ): DoubleArray {
            val windowFrames = (LEVEL_WINDOW_MS / 1000.0 * sampleRate).toInt().coerceAtLeast(1)
            return DoubleArray(frames / windowFrames) { window ->
                var sum = 0.0
                val base = startFrame + window * windowFrames
                for (frame in 0 until windowFrames) {
                    val index = (base + frame) * 2
                    val l = samples[index].toDouble()
                    val r = samples[index + 1].toDouble()
                    sum += l * l + r * r
                }
                linearToDecibels(sqrt(sum / (windowFrames * 2)))
            }
        }

        /**
         * Fraction of short windows whose level jumps by more than
         * [TRANSIENT_JUMP_DB] over the previous one.
         */
        private fun transientDensity(levels: DoubleArray): Double {
            if (levels.size < 2) return 0.0
            val jumps = (1 until levels.size).count { levels[it] - levels[it - 1] > TRANSIENT_JUMP_DB }
            return jumps.toDouble() / (levels.size - 1)
        }

        /**
         * Files are normalised before they are analysed, most of them to the
         * common level; high peaks can keep one below it. The distance to that
         * level says how much room a moment leaves for noise.
         */
        private fun quietness(levels: DoubleArray): Double {
            if (levels.isEmpty()) return 0.0
            return levels.sumOf {
                ((Loudness.DEFAULT_TARGET_DBFS_RMS - it) / QUIET_RANGE_DB).coerceIn(0.0, 1.0)
            } / levels.size
        }

        private fun audibleShare(levels: DoubleArray): Double {
            val halves = levels.toList().chunked(max(1, (levels.size + 1) / 2))
            return halves.minOfOrNull { half ->
                half.count { it >= SegmentAnalysis.SILENCE_THRESHOLD_DBFS }.toDouble() / half.size
            } ?: 0.0
        }

        /**
         * How evenly energy is spread across low, mid and high bands.
         *
         * Measured with the project's own filters rather than an FFT: three
         * band-limited RMS readings are enough to tell a full-range passage
         * from a bass-only or cymbals-only one, and reuse code that is already
         * tested.
         */
        private fun spectralSpread(
            samples: FloatArray,
            sampleRate: Int,
            startFrame: Int,
            frames: Int,
        ): Double {
            val slice = FloatArray(frames * 2)
            System.arraycopy(samples, startFrame * 2, slice, 0, frames * 2)

            fun bandRms(effect: StereoEffect): Double {
                val buffer = slice.copyOf()
                effect.prepare(sampleRate)
                effect.process(buffer, frames)
                var sum = 0.0
                for (v in buffer) sum += v.toDouble() * v.toDouble()
                return sqrt(sum / buffer.size)
            }

            val low = bandRms(CascadedFilterEffect(FilterKind.LOWPASS, 300.0, FilterSlope.SLOPE_24))
            val mid = bandRms(
                EffectChain(
                    listOf(
                        CascadedFilterEffect(FilterKind.HIGHPASS, 300.0, FilterSlope.SLOPE_24),
                        CascadedFilterEffect(FilterKind.LOWPASS, 4000.0, FilterSlope.SLOPE_24),
                    ),
                ),
            )
            val high = bandRms(CascadedFilterEffect(FilterKind.HIGHPASS, 4000.0, FilterSlope.SLOPE_24))

            val total = low + mid + high
            if (total <= 1e-9) return 0.0

            // Normalised entropy over the three bands: 1.0 when energy is even,
            // 0.0 when it is all in one band.
            val proportions = listOf(low / total, mid / total, high / total)
            var entropy = 0.0
            for (p in proportions) {
                if (p > 1e-9) entropy -= p * kotlin.math.ln(p)
            }
            return entropy / kotlin.math.ln(3.0)
        }
    }
}
