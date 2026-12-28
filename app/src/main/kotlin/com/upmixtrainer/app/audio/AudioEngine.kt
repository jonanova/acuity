package com.upmixtrainer.app.audio

import com.upmixtrainer.dsp.AudioSource
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.RenderCore
import com.upmixtrainer.dsp.StereoEffect

/** What the app plays, whatever it comes out of: [DeviceAudioEngine] on a phone, nothing in a test. */
abstract class AudioEngine(protected val blockFrames: Int = DEFAULT_BLOCK_FRAMES) {

    val renderCore = RenderCore(blockFrames)

    private val testCore = RenderCore(blockFrames)

    /**
     * A signal to test the headphones with, heard instead of the question.
     *
     * It has a render core of its own, so the question in [renderCore] stands
     * still meanwhile, and goes on from there when this is null again.
     */
    @Volatile
    var testSignal: LoopBuffer? = null
        set(value) {
            if (value != null) {
                testCore.prepare(sampleRate)
                testCore.setSource(value)
            }
            field = value
        }

    var sampleRate: Int = 0
        protected set

    abstract val isRunning: Boolean

    abstract fun start(sampleRate: Int)

    abstract fun stop()

    /** Fills [out] with the next block of what is to be heard. For the audio thread only. */
    fun render(out: FloatArray) = (if (testSignal == null) renderCore else testCore).render(out, blockFrames)

    fun setSource(source: AudioSource) {
        renderCore.setSource(source)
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
    }
}

