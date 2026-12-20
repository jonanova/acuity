package com.upmixtrainer.dsp

import kotlin.math.log10

/** Programme loudness of a stereo buffer: BS.1770 K-weighting, ungated. */
object ProgrammeLoudness {

    // The standard's 48 kHz tables: high shelf, then the 38 Hz high-pass.
    private val SHELF = BiquadCoefficients(
        1.53512485958697, -2.69169618940638, 1.19839281085285, -1.69065929318241, 0.73248077421585,
    )
    private val HIGH_PASS = BiquadCoefficients(
        1.0, -2.0, 1.0, -1.99004745483398, 0.99007225036621,
    )

    private const val SILENCE_LKFS = -200.0

    /** [stereo] is interleaved left/right. Silence reads as -200 so callers never see -infinity. */
    fun lkfs(stereo: FloatArray, sampleRate: Int = 48_000): Double {
        require(sampleRate == 48_000) { "K-weighting coefficients are for 48 kHz, got $sampleRate" }
        val frames = stereo.size / 2
        if (frames == 0) return SILENCE_LKFS
        val sum = meanSquare(stereo, 0, frames) + meanSquare(stereo, 1, frames)
        if (sum <= 0.0) return SILENCE_LKFS
        return maxOf(SILENCE_LKFS, -0.691 + 10.0 * log10(sum))
    }

    private fun meanSquare(stereo: FloatArray, channel: Int, frames: Int): Double {
        val shelf = Biquad(SHELF)
        val highPass = Biquad(HIGH_PASS)
        var acc = 0.0
        for (i in 0 until frames) {
            val y = highPass.process(shelf.process(stereo[2 * i + channel].toDouble()))
            acc += y * y
        }
        return acc / frames
    }
}
