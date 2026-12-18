package com.upmixtrainer.dsp

/**
 * The single plug-in point for every training category.
 *
 * Implementations are used from the audio thread, so [process] must be
 * allocation free and lock free. [prepare] is the only place that may allocate.
 *
 * Buffers are interleaved stereo float: `[L0, R0, L1, R1, ...]`.
 */
interface StereoEffect {

    /** Short identifier used in logs and test reports. */
    val name: String

    /**
     * Group delay the effect introduces, in samples. The render core uses this
     * to keep the A and B paths time aligned so that switching does not reveal
     * the answer through a position jump.
     */
    val latencySamples: Int get() = 0

    /** Allocate and design coefficients for [sampleRate]. Not audio-thread safe. */
    fun prepare(sampleRate: Int)

    /** Process [frames] stereo frames in place. Audio-thread safe. */
    fun process(buffer: FloatArray, frames: Int)

    /** Clear internal state without reallocating. Audio-thread safe. */
    fun reset()
}

/** Pass-through effect used for the A (reference) path. */
object BypassEffect : StereoEffect {
    override val name: String = "bypass"
    override fun prepare(sampleRate: Int) = Unit
    override fun process(buffer: FloatArray, frames: Int) = Unit
    override fun reset() = Unit
}

/**
 * Runs several effects in series. Used to append a level-compensation gain to a
 * timbral effect (FR-9) without every category re-implementing it.
 */
class EffectChain(private val stages: List<StereoEffect>) : StereoEffect, MagnitudeResponse {

    override val name: String = stages.joinToString("+") { it.name }

    override val latencySamples: Int get() = stages.sumOf { it.latencySamples }

    /**
     * Series connection means magnitudes multiply, i.e. decibels add. Stages
     * without a frequency response (delays, compressors) contribute nothing,
     * which is the right answer for a plot of what the EQ is doing.
     */
    override fun magnitudeDbAt(frequencyHz: Double): Double =
        stages.filterIsInstance<MagnitudeResponse>().sumOf { it.magnitudeDbAt(frequencyHz) }

    override fun prepare(sampleRate: Int) {
        stages.forEach { it.prepare(sampleRate) }
    }

    override fun process(buffer: FloatArray, frames: Int) {
        for (i in stages.indices) {
            stages[i].process(buffer, frames)
        }
    }

    override fun reset() {
        stages.forEach { it.reset() }
    }
}
