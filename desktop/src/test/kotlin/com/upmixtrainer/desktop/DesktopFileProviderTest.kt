package com.upmixtrainer.desktop

import com.upmixtrainer.desktop.media.DesktopFileProvider
import com.upmixtrainer.desktop.media.readUpTo
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.media.MaterialCapability
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.UnsupportedMaterialException
import com.upmixtrainer.training.BandIdExercise
import com.upmixtrainer.training.SessionConfig
import com.upmixtrainer.training.TrainingSessionController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.PI
import kotlin.math.sin

class DesktopFileProviderTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val provider = DesktopFileProvider(maxSeconds = 5)

    /** Writes a real WAV file so the decoder is exercised end to end. */
    private fun writeWav(
        name: String,
        seconds: Double = 1.0,
        frequencyHz: Double = 440.0,
        sampleRate: Int = 48_000,
        channels: Int = 2,
        amplitude: Double = 0.5,
    ): File {
        val frames = (seconds * sampleRate).toInt()
        val bytes = ByteArray(frames * channels * 2)
        var index = 0
        for (frame in 0 until frames) {
            val value = (amplitude * sin(2.0 * PI * frequencyHz * frame / sampleRate))
            val sample = (value * 32_767).toInt().toShort()
            repeat(channels) {
                bytes[index++] = (sample.toInt() and 0xFF).toByte()
                bytes[index++] = ((sample.toInt() shr 8) and 0xFF).toByte()
            }
        }

        val format = AudioFormat(sampleRate.toFloat(), 16, channels, true, false)
        val file = folder.newFile(name)
        AudioInputStream(bytes.inputStream(), format, frames.toLong()).use { stream ->
            AudioSystem.write(stream, AudioFileFormat.Type.WAVE, file)
        }
        return file
    }

    @Test
    fun `decodes a stereo wav to normalised loopable material`() = runBlocking {
        val reference = provider.add(writeWav("tone.wav"))
        val material = provider.load(reference, 48_000)

        assertEquals(48_000, material.loop.sampleRate)
        assertEquals(2, material.metadata.channelCount)
        assertTrue("no audio decoded", material.loop.frames > 40_000)

        val block = FloatArray(8192 * 2)
        material.loop.read(block, 8192)
        assertEquals(
            "material should be normalised to the common target",
            Loudness.DEFAULT_TARGET_DBFS_RMS,
            Loudness.rmsDbfs(block, 8192),
            1.0,
        )
    }

    @Test
    fun `mono files are centred rather than hard left`() = runBlocking {
        val reference = provider.add(writeWav("mono.wav", channels = 1))
        val material = provider.load(reference, 48_000)

        val block = FloatArray(1024 * 2)
        material.loop.read(block, 1024)
        for (i in 0 until 1024) {
            assertEquals(block[i * 2], block[i * 2 + 1], 1e-6f)
        }
    }

    @Test
    fun `quiet and loud files end up at the same loudness`() = runBlocking {
        val quiet = provider.load(provider.add(writeWav("quiet.wav", amplitude = 0.02)), 48_000)
        val loud = provider.load(provider.add(writeWav("loud.wav", amplitude = 0.9)), 48_000)

        val a = FloatArray(8192 * 2)
        val b = FloatArray(8192 * 2)
        quiet.loop.read(a, 8192)
        loud.loop.read(b, 8192)

        assertEquals(
            "normalisation should remove the level difference between tracks",
            Loudness.rmsDbfs(a, 8192),
            Loudness.rmsDbfs(b, 8192),
            0.5,
        )
    }

    @Test
    fun `the file's own sample rate is preserved`() = runBlocking {
        val reference = provider.add(writeWav("rate.wav", sampleRate = 44_100))
        val material = provider.load(reference, 48_000)
        assertEquals(44_100, material.loop.sampleRate)
    }

    @Test
    fun `long files are truncated to the configured limit`() = runBlocking {
        val reference = provider.add(writeWav("long.wav", seconds = 12.0))
        val material = provider.load(reference, 48_000)
        // maxSeconds is 5 for this provider.
        assertTrue("decoded ${material.loop.frames} frames", material.loop.frames <= 5 * 48_000 + 1)
    }

    /** Hands out [reads] one by one, then ends. An empty one is a read that returned 0. */
    private fun decoder(vararg reads: ByteArray) = object : InputStream() {
        private val left = ArrayDeque(reads.toList())
        override fun read(): Int = error("only block reads are used")
        override fun read(target: ByteArray, offset: Int, length: Int): Int {
            val next = left.removeFirstOrNull() ?: return -1
            next.copyInto(target, offset)
            return next.size
        }
    }

    @Test
    fun `a decoder that sometimes has nothing ready is read to its end`() {
        // The Vorbis decoder does this at the start and between blocks.
        val nothing = ByteArray(0)
        val stream = decoder(nothing, nothing, byteArrayOf(1, 2), nothing, byteArrayOf(3, 4))
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), readUpTo(100, stream))
    }

    @Test(timeout = 10_000)
    fun `a decoder that never has anything ready does not hang the app`() {
        val stuck = object : InputStream() {
            override fun read(): Int = error("only block reads are used")
            override fun read(target: ByteArray, offset: Int, length: Int): Int = 0
        }
        assertEquals(0, readUpTo(100, stuck).size)
    }

    @Test
    fun `adding a folder picks up every supported file`() {
        writeWav("a.wav")
        writeWav("b.wav")
        folder.newFile("notes.txt").writeText("not audio")

        val added = provider.addFolder(folder.root)
        assertEquals(2, added.size)
    }

    @Test
    fun `a missing file reports a message the user can act on`() {
        val reference = MaterialReference(
            DesktopFileProvider.PROVIDER_ID,
            File(folder.root, "gone.wav").absolutePath,
            "Gone",
        )
        val result = runCatching { runBlocking { provider.load(reference, 48_000) } }
        val exception = result.exceptionOrNull()
        assertTrue(exception is UnsupportedMaterialException)
        val message = (exception as UnsupportedMaterialException).userFacingMessage
        assertTrue("$message", "Gone" in message.en && "Gone" in message.de)
    }

    @Test
    fun `local files are fully trainable`() {
        assertEquals(MaterialCapability.FULL_DSP, provider.capability)
    }

    @Test
    fun `a pool of files drives a whole session end to end`() = runBlocking {
        // The behaviour the brief asks for: several files, randomly chosen,
        // played and filtered, for a complete session.
        val references = (1..6).map { provider.add(writeWav("track$it.wav", frequencyHz = 220.0 * it)) }

        val controller = TrainingSessionController(
            exercise = BandIdExercise(),
            pool = MaterialPool(references),
            config = SessionConfig(questionCount = 20, compensateLevel = true),
        )

        val heard = mutableSetOf<String>()
        var answered = 0
        while (true) {
            val presentation = controller.nextQuestion { provider.load(it, 48_000) } ?: break
            heard += presentation.material.metadata.id

            // Render the processed path to prove the effect is real audio.
            val block = FloatArray(1024 * 2)
            presentation.material.loop.read(block, 1024)
            presentation.question.effect.prepare(presentation.material.loop.sampleRate)
            presentation.question.effect.process(block, 1024)
            assertTrue("processing produced non-finite audio", block.all { it.isFinite() })

            controller.answer(presentation.question.correctIndex, 400)
            answered += 1
        }

        assertEquals(20, answered)
        assertTrue("only ${heard.size} of 6 tracks were used", heard.size >= 5)
        assertEquals(1.0, controller.summary().accuracy, 1e-9)
    }
}
