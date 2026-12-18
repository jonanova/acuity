package com.upmixtrainer.app.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/** Decoded PCM plus the format it was decoded at. */
class DecodedAudio(
    val samples: FloatArray,
    val sampleRate: Int,
    val sourceChannelCount: Int,
)

/**
 * Decodes a local audio file to interleaved stereo float PCM (FR-18).
 *
 * Uses [MediaExtractor] and [MediaCodec] rather than a higher-level player
 * because the trainer needs the samples themselves, not playback: every
 * exercise compares processed against unprocessed audio, which is impossible
 * without PCM in hand.
 */
class AudioFileDecoder(private val context: Context) {

    /**
     * @param maxSeconds stop after this much audio. Sessions loop a short
     *   excerpt, and decoding a whole album into RAM would be wasteful.
     */
    fun decode(uri: Uri, maxSeconds: Int = DEFAULT_MAX_SECONDS): DecodedAudio {
        val extractor = MediaExtractor()
        try {
            context.contentResolver.openFileDescriptor(uri, "r").use { descriptor ->
                requireNotNull(descriptor) { "Cannot open $uri" }
                extractor.setDataSource(descriptor.fileDescriptor)
            }

            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index)
                    .getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            } ?: throw UnsupportedAudioFileException("The file contains no audio track.")

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: throw UnsupportedAudioFileException("The audio track has no media type.")
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                val samples = drain(codec, extractor, sampleRate, channelCount, maxSeconds)
                return DecodedAudio(samples, sampleRate, channelCount)
            } finally {
                runCatching { codec.stop() }
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }

    private fun drain(
        codec: MediaCodec,
        extractor: MediaExtractor,
        sampleRate: Int,
        channelCount: Int,
        maxSeconds: Int,
    ): FloatArray {
        val maxFrames = sampleRate * maxSeconds
        val output = FloatArray(maxFrames * 2)
        var framesWritten = 0

        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        while (!outputDone && framesWritten < maxFrames) {
            if (!inputDone) {
                val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inputIndex >= 0) {
                    val inputBuffer = codec.getInputBuffer(inputIndex)!!
                    val size = extractor.readSampleData(inputBuffer, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(
                            inputIndex, 0, 0, 0,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                        )
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            val outputIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            if (outputIndex >= 0) {
                val outputBuffer = codec.getOutputBuffer(outputIndex)
                if (outputBuffer != null && info.size > 0) {
                    outputBuffer.position(info.offset)
                    outputBuffer.limit(info.offset + info.size)
                    framesWritten += appendStereo(
                        outputBuffer,
                        codec.outputFormat,
                        channelCount,
                        output,
                        framesWritten,
                        maxFrames,
                    )
                }
                codec.releaseOutputBuffer(outputIndex, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    outputDone = true
                }
            }
        }

        if (framesWritten == 0) {
            throw UnsupportedAudioFileException("The file decoded to no audio.")
        }
        return output.copyOf(framesWritten * 2)
    }

    /**
     * Converts a codec output buffer to interleaved stereo float and appends it.
     *
     * Mono is duplicated to both channels; anything wider keeps the first two
     * channels (FR-18). Proper multichannel mapping is category 9 to 11 work
     * and is deliberately not guessed at here.
     */
    private fun appendStereo(
        buffer: ByteBuffer,
        outputFormat: MediaFormat,
        declaredChannels: Int,
        destination: FloatArray,
        framesWritten: Int,
        maxFrames: Int,
    ): Int {
        val channels = runCatching { outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }
            .getOrDefault(declaredChannels)
            .coerceAtLeast(1)

        val encoding = runCatching { outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) }
            .getOrDefault(ENCODING_PCM_16BIT)

        val source = buffer.order(ByteOrder.nativeOrder())
        val available = when (encoding) {
            ENCODING_PCM_FLOAT -> source.remaining() / 4 / channels
            ENCODING_PCM_32BIT -> source.remaining() / 4 / channels
            else -> source.remaining() / 2 / channels
        }
        val frames = min(available, maxFrames - framesWritten)

        for (frame in 0 until frames) {
            var left = 0f
            var right = 0f
            for (channel in 0 until channels) {
                val value = when (encoding) {
                    ENCODING_PCM_FLOAT -> source.float
                    ENCODING_PCM_32BIT -> source.int / INT32_SCALE
                    else -> source.short / INT16_SCALE
                }
                when {
                    channel == 0 -> {
                        left = value
                        // Mono sources feed both outputs so the image is centred
                        // rather than hard left.
                        if (channels == 1) right = value
                    }
                    channel == 1 -> right = value
                    else -> Unit // Extra channels are dropped.
                }
            }
            val index = (framesWritten + frame) * 2
            destination[index] = left
            destination[index + 1] = right
        }
        return frames
    }

    companion object {
        const val DEFAULT_MAX_SECONDS = 60
        private const val TIMEOUT_US = 10_000L
        private const val INT16_SCALE = 32_768f
        private const val INT32_SCALE = 2_147_483_648f
        private const val ENCODING_PCM_16BIT = 2
        private const val ENCODING_PCM_FLOAT = 4
        private const val ENCODING_PCM_32BIT = 22
    }
}

class UnsupportedAudioFileException(message: String) : Exception(message)
