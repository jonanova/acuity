package com.upmixtrainer.media

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Decoded audio: interleaved stereo [samples], and the file's own channel count. */
internal class Wav(val samples: FloatArray, val sampleRate: Int, val channels: Int)

/**
 * Reads the one format the bundled recordings use, 16-bit PCM in a RIFF file.
 *
 * Written here because this module is shared with Android, which has no
 * `javax.sound`.
 *
 * @throws IllegalArgumentException for anything else, or for a damaged file.
 */
internal fun readWav(bytes: ByteArray): Wav {
    val file = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    fun id() = String(ByteArray(4).also { file.get(it) }, Charsets.ISO_8859_1)

    require(bytes.size >= 12 && id() == "RIFF") { "not a WAV file" }
    file.getInt()
    require(id() == "WAVE") { "not a WAV file" }

    var channels = 0
    var sampleRate = 0
    while (file.remaining() >= 8) {
        val chunk = id()
        val size = file.getInt()
        require(size >= 0 && size <= file.remaining()) { "the file is cut off" }
        val start = file.position()

        when (chunk) {
            "fmt " -> {
                require(size >= 16) { "the format chunk is too short" }
                val code = file.getShort().toInt()
                channels = file.getShort().toInt()
                sampleRate = file.getInt()
                file.position(start + 14)
                val bits = file.getShort().toInt()
                require(code == 1 && bits == 16) { "only 16-bit PCM can be read" }
                require(channels == 1 || channels == 2) { "$channels channels, expected 1 or 2" }
                require(sampleRate > 0) { "no sample rate" }
            }

            "data" -> {
                require(channels > 0) { "the data comes before the format" }
                val frames = size / (2 * channels)
                require(frames > 0) { "the file holds no audio" }
                val samples = FloatArray(frames * 2)
                for (frame in 0 until frames) {
                    val left = file.getShort() / 32_768f
                    samples[frame * 2] = left
                    samples[frame * 2 + 1] = if (channels == 2) file.getShort() / 32_768f else left
                }
                return Wav(samples, sampleRate, channels)
            }
        }
        // Chunks are padded to an even length.
        file.position(minOf(start + size + size % 2, bytes.size))
    }
    throw IllegalArgumentException("the file holds no audio")
}
