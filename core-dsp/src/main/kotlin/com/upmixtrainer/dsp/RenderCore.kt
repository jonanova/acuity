package com.upmixtrainer.dsp

import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Which of the two comparison paths the listener is hearing. */
enum class ComparisonPath { A, B }

/**
 * Audio-thread logic shared by every training category.
 *
 * Responsibilities:
 * - Read programme material once per block and feed both the A (reference) and
 *   B (processed) paths from the *same* position, so switching never moves the
 *   playback point (FR-12).
 * - Crossfade between A and B in [crossfadeMs] with an equal-power law, so the
 *   switch is click-free but still feels instantaneous (NFR-2, NFR-3).
 * - Duck the processed path around an effect change between questions, because
 *   a new filter starts with zeroed state and would otherwise click.
 * - Apply the output trim and a safety limiter (FR-15, NFR-8).
 *
 * Everything after construction is allocation free.
 */
class RenderCore(
    private val blockFrames: Int,
    private val crossfadeMs: Double = 10.0,
    private val effectSwapDuckMs: Double = 6.0,
) {

    /**
     * An effect change needs the processed path to be silent at the instant of
     * the swap. That takes three phases spanning two render blocks: fade the
     * old effect out, swap at the block boundary, fade the new effect in.
     */
    private enum class SwapPhase { IDLE, FADING_OUT, FADING_IN }

    private var sampleRate: Int = 0
    private var crossfadeFrames: Int = 1
    private var duckFrames: Int = 1

    private val pathA = FloatArray(blockFrames * 2)
    private val pathB = FloatArray(blockFrames * 2)

    private var source: AudioSource? = null

    /**
     * Optional independently-rendered B path.
     *
     * Normally B is A with an effect applied, which is right for anything that
     * processes a finished signal. It is wrong for exercises about a *mix*: you
     * cannot move one channel''s fader by filtering the stereo master, because
     * the channels are already summed. Those exercises render both versions
     * themselves and hand over two loops, which are read from the same position
     * so the comparison stays sample-locked.
     */
    private val processed = AtomicReference<AudioSource?>(null)
    private var effect: StereoEffect = BypassEffect

    /**
     * Effect queued by the UI thread, picked up at the next block boundary.
     * Taken and cleared in one step, so one queued meanwhile is not lost.
     */
    private val pendingEffect = AtomicReference<StereoEffect?>(null)

    /** B version queued by the UI thread, applied by the same fade as [pendingEffect]. */
    private val pendingProcessed = AtomicReference<AudioSource?>(null)

    @Volatile
    var selectedPath: ComparisonPath = ComparisonPath.A

    /** 0.0 = fully A, 1.0 = fully B. */
    private var mix: Double = 0.0

    private var swapPhase: SwapPhase = SwapPhase.IDLE
    private var duckCounter: Int = 0

    /** Output trim in dB; defaults conservative for hearing safety (NFR-8). */
    var outputTrimDb: Double = 0.0
        set(value) {
            field = value.coerceIn(-60.0, 12.0)
            targetTrim = decibelsToLinear(field)
        }

    private var targetTrim: Double = 1.0
    private var currentTrim: Double = 1.0

    /** Set when the limiter has engaged since the last [clearClipIndicator]. */
    @Volatile
    var clipped: Boolean = false
        private set

    /**
     * Pauses output without losing position.
     *
     * The source is held still rather than stopped, so resuming continues from
     * the same point in the same passage. Without that, an interruption would
     * effectively become a new question.
     */
    @Volatile
    var isPaused: Boolean = false

    /** Smoothed pause gain, so pausing and resuming do not click. */
    private var pauseGain: Double = 1.0

    fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        crossfadeFrames = (crossfadeMs / 1000.0 * sampleRate).toInt().coerceAtLeast(1)
        // The fade-out has to fit inside a single block, or the swap would be
        // deferred indefinitely on small buffers.
        duckFrames = (effectSwapDuckMs / 1000.0 * sampleRate).toInt()
            .coerceIn(1, blockFrames)
        effect.prepare(sampleRate)
    }

    fun setSource(source: AudioSource) {
        // B goes first. A swap already past its own read of B still cannot
        // attach a stale version, because it replaces B only if B is unchanged.
        processed.set(null)
        // Before the last atomic write, which is what makes this plain field
        // visible to the audio thread.
        this.source = source
        pendingProcessed.set(null)
    }

    /**
     * Supplies the two versions directly, bypassing the effect path.
     *
     * Both loops must be the same length and rendered from the same material,
     * because they are read at the same position.
     */
    fun setSourcePair(reference: AudioSource, processed: AudioSource) {
        pendingProcessed.set(null)
        this.source = reference
        this.processed.set(processed)
        effect = BypassEffect
        pendingEffect.set(null)
    }

    /**
     * Queues a new B version for a pair set with [setSourcePair]; it is
     * meaningless otherwise and is dropped. It must have the same length and
     * material as the reference. The processed path fades out, the version is
     * swapped at a block boundary and it fades back in, so the change does not
     * click. A queued [setEffect] is applied by the same fade.
     */
    fun setProcessedSource(next: AudioSource) {
        pendingProcessed.set(next)
    }

    /**
     * Queues [next] as the B-path processing. The swap happens at a block
     * boundary once the processed path has been faded out, so it cannot tear a
     * block in half or click.
     */
    fun setEffect(next: StereoEffect) {
        if (sampleRate > 0) next.prepare(sampleRate)
        pendingEffect.set(next)
    }

    fun clearClipIndicator() {
        clipped = false
    }

    /** Current A/B mix, exposed for tests and for the UI switch animation. */
    val currentMix: Double get() = mix

    /** True while an effect change is in progress. */
    val isSwapping: Boolean get() = swapPhase != SwapPhase.IDLE

    /**
     * Renders [frames] interleaved stereo frames into [out].
     * Must be called from the audio thread only.
     */
    fun render(out: FloatArray, frames: Int) {
        val activeSource = source
        if (activeSource == null) {
            java.util.Arrays.fill(out, 0, frames * 2, 0f)
            return
        }

        advanceSwapPhase()

        // Once fully faded out, hold the source still so the passage resumes
        // exactly where it was. The fade itself still has to be rendered, which
        // is why this is checked after the gain has reached zero rather than as
        // soon as the pause is requested.
        val pauseTarget = if (isPaused) 0.0 else 1.0
        if (isPaused && pauseGain <= 0.0) {
            java.util.Arrays.fill(out, 0, frames * 2, 0f)
            return
        }

        val independent = processed.get()
        val startPosition = activeSource.position
        activeSource.read(pathA, frames)

        if (independent != null) {
            // Keep the two loops in step. The position is captured before A is
            // read, because reading advances it: seeking B afterwards would put
            // it one block ahead and the comparison would no longer be of the
            // same moment of music.
            independent.seek(startPosition)
            independent.read(pathB, frames)
        } else {
            System.arraycopy(pathA, 0, pathB, 0, frames * 2)
            effect.process(pathB, frames)
        }

        val target = if (selectedPath == ComparisonPath.B) 1.0 else 0.0
        val mixStep = 1.0 / crossfadeFrames
        val trimStep = 1.0 / (sampleRate.coerceAtLeast(1) * TRIM_SMOOTHING_SECONDS)
        val pauseStep = 1.0 / (sampleRate.coerceAtLeast(1) * PAUSE_FADE_SECONDS)

        for (frame in 0 until frames) {
            mix = when {
                mix < target -> (mix + mixStep).coerceAtMost(target)
                mix > target -> (mix - mixStep).coerceAtLeast(target)
                else -> mix
            }

            // Equal power keeps perceived loudness constant through the switch.
            val gainA = cos(mix * PI / 2.0)
            val gainB = sin(mix * PI / 2.0) * nextDuckGain()

            currentTrim = when {
                currentTrim < targetTrim -> (currentTrim + trimStep).coerceAtMost(targetTrim)
                currentTrim > targetTrim -> (currentTrim - trimStep).coerceAtLeast(targetTrim)
                else -> currentTrim
            }

            pauseGain = when {
                pauseGain < pauseTarget -> (pauseGain + pauseStep).coerceAtMost(pauseTarget)
                pauseGain > pauseTarget -> (pauseGain - pauseStep).coerceAtLeast(pauseTarget)
                else -> pauseGain
            }

            val gain = currentTrim * pauseGain
            val index = frame * 2
            out[index] = limit((pathA[index] * gainA + pathB[index] * gainB) * gain)
            out[index + 1] = limit((pathA[index + 1] * gainA + pathB[index + 1] * gainB) * gain)
        }
    }

    private fun advanceSwapPhase() {
        when (swapPhase) {
            SwapPhase.IDLE ->
                if (pendingEffect.get() != null || pendingProcessed.get() != null) {
                    swapPhase = SwapPhase.FADING_OUT
                    duckCounter = duckFrames
                }

            SwapPhase.FADING_OUT ->
                if (duckCounter <= 0) {
                    pendingEffect.getAndSet(null)?.let { effect = it }
                    // Only while a pair is set: setSource drops B, and a version
                    // queued before that must not reappear.
                    // B is read before the queue is taken and replaced only if
                    // still unchanged, so a new question is never overwritten.
                    // A queued version can still be lost: if a new pair is set
                    // and a version queued for it between the two reads, the
                    // exchange fails and the pair keeps the B it came with.
                    val current = processed.get()
                    val queued = pendingProcessed.getAndSet(null)
                    if (queued != null && current != null) processed.compareAndSet(current, queued)
                    swapPhase = SwapPhase.FADING_IN
                    duckCounter = duckFrames
                }

            SwapPhase.FADING_IN ->
                if (duckCounter <= 0) {
                    swapPhase = SwapPhase.IDLE
                }
        }
    }

    /**
     * Duck gain for the processed path only. The reference path is not changing,
     * so ducking it would be an audible artefact with no purpose.
     */
    private fun nextDuckGain(): Double = when (swapPhase) {
        SwapPhase.IDLE -> 1.0

        SwapPhase.FADING_OUT -> {
            if (duckCounter > 0) duckCounter -= 1
            taper(duckCounter.toDouble() / duckFrames)
        }

        SwapPhase.FADING_IN -> {
            if (duckCounter > 0) duckCounter -= 1
            taper(1.0 - duckCounter.toDouble() / duckFrames)
        }
    }

    /** Equal-power taper; gentler at the ends than a linear ramp. */
    private fun taper(t: Double): Double = sin(t.coerceIn(0.0, 1.0) * PI / 2.0)

    /**
     * Hard safety limiter. It exists to protect the listener's hearing from a
     * runaway effect, not as a sound-design tool, so it is deliberately a brick
     * wall at [CEILING] rather than a look-ahead limiter.
     *
     * An effect that fails to produce a number is silent. Passed on, NaN stops
     * the thread that writes to the sound device, and with it the session.
     */
    private fun limit(value: Double): Float {
        if (value.isNaN()) return 0f
        if (abs(value) > CEILING) {
            clipped = true
            return (if (value > 0) CEILING else -CEILING).toFloat()
        }
        return value.toFloat()
    }

    companion object {
        /** Where the safety limiter cuts in: -1 dBFS. */
        const val CEILING = 0.891_25
        private const val TRIM_SMOOTHING_SECONDS = 0.02
        private const val PAUSE_FADE_SECONDS = 0.015
    }
}


