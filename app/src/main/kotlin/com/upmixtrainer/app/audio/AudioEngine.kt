package com.upmixtrainer.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.upmixtrainer.dsp.AudioSource
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.RenderCore
import com.upmixtrainer.dsp.StereoEffect
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Owns the [AudioTrack] and the render thread.
 *
 * Design notes:
 * - The render thread runs at [Process.THREAD_PRIORITY_URGENT_AUDIO] and does no
 *   allocation, no locking and no I/O once started. All state changes reach it
 *   through volatile fields on [RenderCore].
 * - The track's sample rate follows the programme material rather than the
 *   device, so imported files are never resampled by us. The platform may still
 *   resample downstream, which is what the audio-path screen reports (FR-25).
 */
open class AudioEngine(
    private val blockFrames: Int = DEFAULT_BLOCK_FRAMES,
) {

    val renderCore = RenderCore(blockFrames)

    private var track: AudioTrack? = null
    private var renderThread: Thread? = null
    private val running = AtomicBoolean(false)

    var sampleRate: Int = 0
        protected set

    /** Buffer size actually granted by the platform, in frames. */
    var trackBufferFrames: Int = 0
        private set

    open val isRunning: Boolean get() = running.get()

    /**
     * Round-trip output latency cannot be queried portably, so this is the
     * buffer-derived lower bound the audio-path screen shows alongside a
     * caveat (FR-25).
     */
    val estimatedOutputLatencyMs: Double
        get() = if (sampleRate == 0) 0.0 else (trackBufferFrames + blockFrames) * 1000.0 / sampleRate

    @Synchronized
    open fun start(sampleRate: Int) {
        if (running.get() && this.sampleRate == sampleRate) return
        stop()

        this.sampleRate = sampleRate
        renderCore.prepare(sampleRate)

        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_FLOAT,
        )
        // Two render blocks of headroom over the platform minimum: enough to
        // survive scheduler jitter, small enough to keep A/B latency under the
        // 50 ms target of NFR-3.
        val bufferBytes = maxOf(minBytes, blockFrames * BYTES_PER_FRAME * 2)
        trackBufferFrames = bufferBytes / BYTES_PER_FRAME

        val newTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        track = newTrack
        newTrack.play()
        running.set(true)

        renderThread = thread(name = "UpmixTrainer-Render", isDaemon = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val buffer = FloatArray(blockFrames * 2)
            while (running.get()) {
                renderCore.render(buffer, blockFrames)
                val written = newTrack.write(buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
            }
        }
    }

    @Synchronized
    open fun stop() {
        running.set(false)
        renderThread?.join(500)
        renderThread = null
        track?.runCatching {
            pause()
            flush()
            release()
        }
        track = null
    }

    fun setSource(loop: LoopBuffer) {
        renderCore.setSource(loop)
    }

    /** Plays two finished versions instead of deriving B from A with an effect. */
    fun setSourcePair(reference: AudioSource, processed: AudioSource) {
        renderCore.setSourcePair(reference, processed)
    }

    /** Fades to another B version of the pair set with [setSourcePair]. */
    fun setProcessedSource(next: AudioSource) {
        renderCore.setProcessedSource(next)
    }

    fun setEffect(effect: StereoEffect) {
        renderCore.setEffect(effect)
    }

    var selectedPath: ComparisonPath
        get() = renderCore.selectedPath
        set(value) {
            renderCore.selectedPath = value
        }

    var outputTrimDb: Double
        get() = renderCore.outputTrimDb
        set(value) {
            renderCore.outputTrimDb = value
        }

    /** Pauses playback while holding position, e.g. on loss of audio focus. */
    var isPaused: Boolean
        get() = renderCore.isPaused
        set(value) {
            renderCore.isPaused = value
        }

    companion object {
        /** About 10.7 ms at 48 kHz. */
        const val DEFAULT_BLOCK_FRAMES = 512
        private const val BYTES_PER_FRAME = 2 * 4 // stereo, float
    }
}

