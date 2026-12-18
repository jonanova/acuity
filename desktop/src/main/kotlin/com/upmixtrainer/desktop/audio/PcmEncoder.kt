package com.upmixtrainer.desktop.audio

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Converts the float render buffer to interleaved little-endian PCM.
 *
 * Extracted from the engine so the channel mapping and bit packing can be
 * tested directly. A swapped or summed channel here would be invisible in the
 * DSP tests, which all work on float buffers, yet would break every spatial
 * exercise on the way out to the sound card.
 */
internal object PcmEncoder {

    const val MAX_16_BIT = 32_767f
    const val MAX_24_BIT = 8_388_607f

    /** Bytes needed for [frames] stereo frames at [bits]. */
    fun byteCount(frames: Int, bits: Int): Int = frames * 2 * (bits / 8)

    /**
     * Encodes [source] (interleaved stereo float) into [destination].
     *
     * Values are clamped rather than wrapped: a wrap turns a moment of
     * overshoot into full-scale noise, which is exactly what the safety limiter
     * exists to prevent.
     */
    fun encode(source: FloatArray, destination: ByteArray, bits: Int, samples: Int = source.size) {
        var byteIndex = 0
        when (bits) {
            24 -> {
                for (i in 0 until samples) {
                    val value = (source[i].coerceIn(-1f, 1f) * MAX_24_BIT).roundToLong().toInt()
                    destination[byteIndex++] = (value and 0xFF).toByte()
                    destination[byteIndex++] = ((value shr 8) and 0xFF).toByte()
                    destination[byteIndex++] = ((value shr 16) and 0xFF).toByte()
                }
            }

            else -> {
                for (i in 0 until samples) {
                    val value = (source[i].coerceIn(-1f, 1f) * MAX_16_BIT).roundToInt()
                    destination[byteIndex++] = (value and 0xFF).toByte()
                    destination[byteIndex++] = ((value shr 8) and 0xFF).toByte()
                }
            }
        }
    }

    /** Reads sample [index] back out of an encoded buffer, for verification. */
    fun decodeSample(encoded: ByteArray, index: Int, bits: Int): Double = when (bits) {
        24 -> {
            val base = index * 3
            val raw = (encoded[base].toInt() and 0xFF) or
                ((encoded[base + 1].toInt() and 0xFF) shl 8) or
                (encoded[base + 2].toInt() shl 16)
            raw / MAX_24_BIT.toDouble()
        }

        else -> {
            val base = index * 2
            val raw = ((encoded[base].toInt() and 0xFF) or (encoded[base + 1].toInt() shl 8)).toShort()
            raw / MAX_16_BIT.toDouble()
        }
    }
}
