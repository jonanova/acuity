package com.upmixtrainer.desktop.audio

import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.RenderCore
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.language.Words
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread

/**
 * Desktop playback through `javax.sound.sampled`.
 *
 * This is the Windows counterpart of the Android `AudioEngine`. Both are thin:
 * they own an output line and a render thread, and delegate every audio
 * decision to the shared [RenderCore]. That is the point of the harness. What
 * you hear on Windows is produced by the same DSP and the same A/B logic that
 * will run on the phone, so tuning done here carries over.
 *
 * What does *not* carry over is latency and the device audio path. Desktop Java
 * audio has its own buffering, and Windows may resample or apply enhancements.
 * Use this to validate the training design and the sound of the processing, not
 * to measure the latency targets.
 */
class DesktopAudioEngine(
    private val blockFrames: Int = DEFAULT_BLOCK_FRAMES,
) {

    val renderCore = RenderCore(blockFrames)

    private val testCore = RenderCore(blockFrames)

    /**
     * A signal for testing the output, heard instead of the programme.
     *
     * It has a render core of its own, so the programme in [renderCore] stands
     * still meanwhile, and goes on from there when this is null again.
     */
    @Volatile
    var testSignal: LoopBuffer? = null
        set(value) {
            if (value != null) {
                testCore.setSource(value)
                testCore.isPaused = false
            }
            field = value
        }

    private var line: SourceDataLine? = null
    private var renderThread: Thread? = null
    private val running = AtomicBoolean(false)

    var sampleRate: Int = 0
        private set

    /** Bit depth actually granted by the audio device. */
    var bitsPerSample: Int = 0
        private set

    val isRunning: Boolean get() = running.get()

    /** Human-readable description of the negotiated output format. */
    val outputDescription: Words
        get() = if (sampleRate == 0) Words("not started", "noch nicht gestartet")
        else Words("$sampleRate Hz, $bitsPerSample-bit, stereo", "$sampleRate Hz, $bitsPerSample Bit, Stereo")

    @Synchronized
    fun start(sampleRate: Int) {
        if (running.get() && this.sampleRate == sampleRate) return
        stop()

        val (openLine, format) = openBestLine(sampleRate)
        this.sampleRate = sampleRate
        this.bitsPerSample = format.sampleSizeInBits

        renderCore.prepare(sampleRate)
        testCore.prepare(sampleRate)
        line = openLine
        openLine.start()
        running.set(true)

        renderThread = thread(name = "UpmixTrainer-Render", isDaemon = true) {
            // Java gives no real-time priority guarantee; MAX_PRIORITY is the
            // best available and is enough for a 10 ms block on a desktop.
            Thread.currentThread().priority = Thread.MAX_PRIORITY

            val floats = FloatArray(blockFrames * 2)
            val bytes = ByteArray(PcmEncoder.byteCount(blockFrames, format.sampleSizeInBits))

            while (running.get()) {
                (if (testSignal == null) renderCore else testCore).render(floats, blockFrames)
                PcmEncoder.encode(floats, bytes, format.sampleSizeInBits)
                openLine.write(bytes, 0, bytes.size)
            }
        }
    }

    /**
     * Opens the best format the device will give us.
     *
     * 24-bit is tried first because the exercises deliberately work near the
     * threshold of audibility and 16-bit quantisation noise is a needless floor.
     * Most Windows devices grant 16-bit, so that is the fallback rather than an
     * error.
     */
    private fun openBestLine(sampleRate: Int): Pair<SourceDataLine, AudioFormat> {
        val candidates = listOf(24, 16).map { bits ->
            AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                sampleRate.toFloat(),
                bits,
                2,
                2 * bits / 8,
                sampleRate.toFloat(),
                false, // little endian, which is what Windows devices expect
            )
        }

        val errors = mutableListOf<String>()
        for (format in candidates) {
            val info = DataLine.Info(SourceDataLine::class.java, format)
            if (!AudioSystem.isLineSupported(info)) {
                errors += "${format.sampleSizeInBits}-bit not supported"
                continue
            }
            try {
                val line = AudioSystem.getLine(info) as SourceDataLine
                // Three blocks of buffer: enough to absorb desktop scheduler
                // jitter without adding latency that makes A/B feel sluggish.
                line.open(format, blockFrames * format.frameSize * 3)
                return line to format
            } catch (e: LineUnavailableException) {
                errors += "${format.sampleSizeInBits}-bit unavailable: ${e.message}"
            }
        }

        throw AudioOutputUnavailableException(
            Words(
                "There is no sound output in stereo. Is a headphone or speaker connected?",
                "Es gibt keine Tonausgabe in Stereo. Ist ein Kopfhörer oder Lautsprecher angeschlossen?",
            ),
            "at $sampleRate Hz: ${errors.joinToString("; ")}",
        )
    }

    @Synchronized
    fun stop() {
        running.set(false)
        renderThread?.join(500)
        renderThread = null
        line?.runCatching {
            stop()
            flush()
            close()
        }
        line = null
        testSignal = null
    }

    fun setSource(loop: LoopBuffer) = renderCore.setSource(loop)

    fun setEffect(effect: StereoEffect) = renderCore.setEffect(effect)

    var selectedPath: ComparisonPath
        get() = renderCore.selectedPath
        set(value) {
            renderCore.selectedPath = value
        }

    var outputTrimDb: Double
        get() = renderCore.outputTrimDb
        set(value) {
            renderCore.outputTrimDb = value
            testCore.outputTrimDb = value
        }

    /**
     * Pauses playback while keeping the line open and the position held.
     *
     * The line is deliberately not stopped: reopening it would cost tens of
     * milliseconds and could renegotiate the format mid-session.
     */
    var isPaused: Boolean
        get() = renderCore.isPaused
        set(value) {
            renderCore.isPaused = value
            testCore.isPaused = value
        }

    companion object {
        const val DEFAULT_BLOCK_FRAMES = 512
    }
}

class AudioOutputUnavailableException(
    val userFacingMessage: Words,
    details: String,
) : Exception("${userFacingMessage.en} ($details)")


