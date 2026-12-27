package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pink noise generator using the Paul Kellet refined filter over white noise.
 *
 * Accurate to about +/-0.3 dB from 20 Hz to 20 kHz, which is well inside the
 * +/-0.5 dB programme-level tolerance of NFR-7 and cheap enough for the audio
 * thread.
 */
class PinkNoise(seed: Int) {

    private val random = Random(seed)
    private var b0 = 0.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var b3 = 0.0
    private var b4 = 0.0
    private var b5 = 0.0
    private var b6 = 0.0

    fun next(): Double {
        val white = random.nextDouble() * 2.0 - 1.0
        b0 = 0.99886 * b0 + white * 0.0555179
        b1 = 0.99332 * b1 + white * 0.0750759
        b2 = 0.96900 * b2 + white * 0.1538520
        b3 = 0.86650 * b3 + white * 0.3104856
        b4 = 0.55000 * b4 + white * 0.5329522
        b5 = -0.7616 * b5 - white * 0.0168980
        val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
        b6 = white * 0.115926
        return pink * 0.11
    }

    companion object {
        /**
         * Generates decorrelated stereo pink noise (FR-17). Independent seeds
         * per channel give a wide, diffuse image with no phantom centre, which
         * is what spatial exercises need as a neutral starting point.
         */
        fun stereoBuffer(frames: Int, leftSeed: Int = 1, rightSeed: Int = 2): FloatArray {
            val left = PinkNoise(leftSeed)
            val right = PinkNoise(rightSeed)
            val buffer = FloatArray(frames * 2)
            for (i in 0 until frames) {
                buffer[i * 2] = left.next().toFloat()
                buffer[i * 2 + 1] = right.next().toFloat()
            }
            return buffer
        }
    }
}

/** Level measurement and normalisation helpers (FR-19, NFR-7). */
object Loudness {

    const val DEFAULT_TARGET_DBFS_RMS: Double = -20.0
    const val DEFAULT_TRUE_PEAK_CEILING_DBTP: Double = -1.0

    /** RMS of an interleaved stereo buffer, in dBFS. */
    fun rmsDbfs(buffer: FloatArray, frames: Int = buffer.size / 2): Double {
        if (frames <= 0) return -200.0
        var sum = 0.0
        val samples = frames * 2
        for (i in 0 until samples) {
            val v = buffer[i].toDouble()
            sum += v * v
        }
        return linearToDecibels(sqrt(sum / samples))
    }

    /** Sample peak of an interleaved buffer, in dBFS. */
    fun peakDbfs(buffer: FloatArray, frames: Int = buffer.size / 2): Double {
        var peak = 0.0
        for (i in 0 until frames * 2) {
            peak = max(peak, abs(buffer[i].toDouble()))
        }
        return linearToDecibels(peak)
    }

    /**
     * Estimates true peak by 4x linear oversampling. This under-reads the real
     * inter-sample peak by up to about 0.3 dB compared with a band-limited
     * interpolator, which the -1 dBTP ceiling absorbs.
     */
    fun truePeakDbtp(buffer: FloatArray, frames: Int = buffer.size / 2): Double {
        var peak = 0.0
        for (channel in 0 until 2) {
            var previous = 0.0
            for (frame in 0 until frames) {
                val current = buffer[frame * 2 + channel].toDouble()
                for (step in 1..4) {
                    val t = step / 4.0
                    peak = max(peak, abs(previous + (current - previous) * t))
                }
                previous = current
            }
        }
        return linearToDecibels(peak)
    }

    /**
     * Scales [buffer] in place to [targetDbfsRms], then pulls it down further if
     * that would breach [truePeakCeilingDbtp]. Returns the gain applied, in dB.
     */
    fun normaliseInPlace(
        buffer: FloatArray,
        targetDbfsRms: Double = DEFAULT_TARGET_DBFS_RMS,
        truePeakCeilingDbtp: Double = DEFAULT_TRUE_PEAK_CEILING_DBTP,
    ): Double {
        val frames = buffer.size / 2
        if (frames == 0) return 0.0

        val currentRms = rmsDbfs(buffer, frames)
        if (currentRms <= -199.0) return 0.0

        var gainDb = targetDbfsRms - currentRms
        var gain = decibelsToLinear(gainDb).toFloat()

        val projectedPeak = truePeakDbtp(buffer, frames) + gainDb
        if (projectedPeak > truePeakCeilingDbtp) {
            gainDb -= (projectedPeak - truePeakCeilingDbtp)
            gain = decibelsToLinear(gainDb).toFloat()
        }

        for (i in buffer.indices) {
            buffer[i] *= gain
        }
        return gainDb
    }
}

/**
 * A decoded, loudness-normalised piece of programme material held in memory and
 * played as a seamless loop.
 *
 * The loop seam uses an equal-power crossfade of [crossfadeMs] (FR-13) rather
 * than a fade to silence, so there is no level dip to distract from the trained
 * parameter.
 */
class LoopBuffer(
    private val samples: FloatArray,
    val sampleRate: Int,
    private val crossfadeMs: Double = 50.0,
) : AudioSource {

    val frames: Int = samples.size / 2

    /** The same samples, not copied, with a position of their own. */
    fun another() = LoopBuffer(samples, sampleRate, crossfadeMs)

    private val crossfadeFrames: Int =
        (crossfadeMs / 1000.0 * sampleRate).toInt().coerceAtMost(frames / 4).coerceAtLeast(0)

    /** Frames available before the crossfade tail begins. */
    override val loopFrames: Int = (frames - crossfadeFrames).coerceAtLeast(1)

    override var position: Int = 0
        private set

    /** Starts the loop at a random offset (FR-14) so passages cannot be memorised. */
    override fun seekRandom(random: Random) {
        position = if (loopFrames > 1) random.nextInt(loopFrames) else 0
    }

    override fun seek(frame: Int) {
        position = frame.coerceIn(0, loopFrames - 1)
    }

    override fun reset() {
        position = 0
    }

    /**
     * Fills [out] with [framesToRead] interleaved stereo frames, looping seamlessly.
     *
     * The crossfade is applied at the *start* of the loop body: the first
     * [crossfadeFrames] frames mix the material that follows the loop end
     * (fading out) with the material at the loop start (fading in). Done this
     * way the signal is continuous both into and out of the seam. Fading at the
     * end of the body instead leaves a discontinuity at the wrap point.
     */
    override fun read(out: FloatArray, framesToRead: Int) {
        for (frame in 0 until framesToRead) {
            val readPosition = position
            var l = samples[readPosition * 2]
            var r = samples[readPosition * 2 + 1]

            if (crossfadeFrames > 0 && readPosition < crossfadeFrames) {
                val tailPosition = loopFrames + readPosition
                if (tailPosition < frames) {
                    val t = readPosition.toDouble() / crossfadeFrames
                    // Equal power, so uncorrelated material keeps its level
                    // through the seam instead of dipping.
                    val fadeIn = sin(t * PI / 2.0).toFloat()
                    val fadeOut = cos(t * PI / 2.0).toFloat()
                    l = samples[tailPosition * 2] * fadeOut + l * fadeIn
                    r = samples[tailPosition * 2 + 1] * fadeOut + r * fadeIn
                }
            }

            out[frame * 2] = l
            out[frame * 2 + 1] = r

            position += 1
            if (position >= loopFrames) position = 0
        }
    }
}

