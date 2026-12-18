package com.upmixtrainer.desktop

import com.upmixtrainer.desktop.audio.PcmEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The float DSP is covered elsewhere; these tests cover the last step before
 * the sound card, where a swapped or summed channel would be invisible to
 * every other test yet would break every spatial exercise.
 */
class PcmEncoderTest {

    @Test
    fun `left and right stay in their own channels at 16 bit`() {
        // Left at full scale, right silent.
        val source = floatArrayOf(0.5f, 0f, 0.5f, 0f)
        val bytes = ByteArray(PcmEncoder.byteCount(2, 16))
        PcmEncoder.encode(source, bytes, 16)

        assertEquals(0.5, PcmEncoder.decodeSample(bytes, 0, 16), 1e-4)
        assertEquals(0.0, PcmEncoder.decodeSample(bytes, 1, 16), 1e-4)
        assertEquals(0.5, PcmEncoder.decodeSample(bytes, 2, 16), 1e-4)
        assertEquals(0.0, PcmEncoder.decodeSample(bytes, 3, 16), 1e-4)
    }

    @Test
    fun `left and right stay in their own channels at 24 bit`() {
        val source = floatArrayOf(0f, 0.25f, 0f, 0.25f)
        val bytes = ByteArray(PcmEncoder.byteCount(2, 24))
        PcmEncoder.encode(source, bytes, 24)

        assertEquals(0.0, PcmEncoder.decodeSample(bytes, 0, 24), 1e-6)
        assertEquals(0.25, PcmEncoder.decodeSample(bytes, 1, 24), 1e-6)
        assertEquals(0.0, PcmEncoder.decodeSample(bytes, 2, 24), 1e-6)
        assertEquals(0.25, PcmEncoder.decodeSample(bytes, 3, 24), 1e-6)
    }

    @Test
    fun `an interchannel level difference survives encoding`() {
        // A 12 dB difference must still be 12 dB in the bytes that reach the
        // driver, at both supported bit depths.
        val left = 0.1f
        val right = (0.1 * Math.pow(10.0, 12.0 / 20.0)).toFloat()
        val source = floatArrayOf(left, right)

        for (bits in listOf(16, 24)) {
            val bytes = ByteArray(PcmEncoder.byteCount(1, bits))
            PcmEncoder.encode(source, bytes, bits)
            val decodedLeft = PcmEncoder.decodeSample(bytes, 0, bits)
            val decodedRight = PcmEncoder.decodeSample(bytes, 1, bits)
            val differenceDb = 20 * kotlin.math.log10(decodedRight / decodedLeft)
            assertEquals("$bits-bit lost the channel balance", 12.0, differenceDb, 0.05)
        }
    }

    @Test
    fun `negative values round trip correctly`() {
        val source = floatArrayOf(-0.75f, 0.75f)
        for (bits in listOf(16, 24)) {
            val bytes = ByteArray(PcmEncoder.byteCount(1, bits))
            PcmEncoder.encode(source, bytes, bits)
            assertEquals(-0.75, PcmEncoder.decodeSample(bytes, 0, bits), 1e-4)
            assertEquals(0.75, PcmEncoder.decodeSample(bytes, 1, bits), 1e-4)
        }
    }

    @Test
    fun `values beyond full scale clamp rather than wrap`() {
        // Wrapping would turn a moment of overshoot into full-scale noise.
        val source = floatArrayOf(4f, -4f)
        for (bits in listOf(16, 24)) {
            val bytes = ByteArray(PcmEncoder.byteCount(1, bits))
            PcmEncoder.encode(source, bytes, bits)
            assertTrue(PcmEncoder.decodeSample(bytes, 0, bits) > 0.99)
            assertTrue(PcmEncoder.decodeSample(bytes, 1, bits) < -0.99)
        }
    }

    @Test
    fun `an out of phase pair stays out of phase through encoding`() {
        val source = floatArrayOf(0.4f, -0.4f)
        for (bits in listOf(16, 24)) {
            val bytes = ByteArray(PcmEncoder.byteCount(1, bits))
            PcmEncoder.encode(source, bytes, bits)
            val l = PcmEncoder.decodeSample(bytes, 0, bits)
            val r = PcmEncoder.decodeSample(bytes, 1, bits)
            assertEquals("the pair must still cancel when summed", 0.0, l + r, 1e-4)
        }
    }

    @Test
    fun `the encoded buffer is exactly the declared frame size`() {
        for (bits in listOf(16, 24)) {
            assertEquals(512 * 2 * (bits / 8), PcmEncoder.byteCount(512, bits))
        }
    }
}
