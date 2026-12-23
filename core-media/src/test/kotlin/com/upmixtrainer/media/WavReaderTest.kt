package com.upmixtrainer.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavReaderTest {

    private fun chunk(id: String, body: ByteArray): ByteArray {
        val padded = 8 + body.size + body.size % 2
        return ByteBuffer.allocate(padded).order(ByteOrder.LITTLE_ENDIAN)
            .put(id.toByteArray()).putInt(body.size).put(body).array()
    }

    private fun format(channels: Int, bits: Int = 16, code: Int = 1): ByteArray {
        val align = channels * bits / 8
        return chunk(
            "fmt ",
            ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
                .putShort(code.toShort()).putShort(channels.toShort())
                .putInt(48_000).putInt(48_000 * align)
                .putShort(align.toShort()).putShort(bits.toShort()).array(),
        )
    }

    private fun data(vararg values: Int): ByteArray {
        val body = ByteBuffer.allocate(values.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { body.putShort(it.toShort()) }
        return chunk("data", body.array())
    }

    private fun riff(vararg chunks: ByteArray): ByteArray {
        val body = chunks.fold("WAVE".toByteArray()) { all, next -> all + next }
        return chunk("RIFF", body)
    }

    private fun rejects(bytes: ByteArray, reason: String) {
        val message = runCatching { readWav(bytes) }.exceptionOrNull()
        assertTrue("$message", message is IllegalArgumentException)
        assertTrue("$message", message!!.message!!.contains(reason))
    }

    @Test
    fun `reads interleaved stereo`() {
        val wav = readWav(riff(format(2), data(16_384, -32_768, 0, 8_192)))
        assertEquals(48_000, wav.sampleRate)
        assertEquals(2, wav.channels)
        assertArrayEquals(floatArrayOf(0.5f, -1f, 0f, 0.25f), wav.samples, 0f)
    }

    @Test
    fun `puts mono on both channels`() {
        val wav = readWav(riff(format(1), data(16_384, -16_384)))
        assertEquals(1, wav.channels)
        assertArrayEquals(floatArrayOf(0.5f, 0.5f, -0.5f, -0.5f), wav.samples, 0f)
    }

    @Test
    fun `skips chunks it does not know, padding included`() {
        val wav = readWav(riff(format(1), chunk("LIST", ByteArray(3)), data(16_384)))
        assertArrayEquals(floatArrayOf(0.5f, 0.5f), wav.samples, 0f)
    }

    @Test
    fun `rejects anything that is not a RIFF WAVE file`() {
        rejects("ID3 this is not a wave file".toByteArray(), "not a WAV")
        rejects(ByteArray(3), "not a WAV")
    }

    @Test
    fun `rejects formats other than 16-bit PCM in one or two channels`() {
        rejects(riff(format(2, bits = 24), data(0, 0, 0)), "16-bit PCM")
        rejects(riff(format(2, code = 3), data(0, 0)), "16-bit PCM")
        rejects(riff(format(6), data(0, 0, 0, 0, 0, 0)), "channels")
    }

    @Test
    fun `rejects a file cut off in the middle of the data`() {
        val whole = riff(format(2), data(1, 2, 3, 4))
        rejects(whole.copyOf(whole.size - 3), "cut off")
    }

    @Test
    fun `rejects a file with no audio`() {
        rejects(riff(format(2)), "no audio")
        rejects(riff(format(2), data()), "no audio")
    }
}
