package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Anything the render core can play. */
interface AudioSource {
    val loopFrames: Int
    val position: Int
    fun seek(frame: Int)
    fun seekRandom(random: Random = Random.Default)
    fun read(out: FloatArray, framesToRead: Int)
    fun reset()
}

/**
 * A mix assembled at playback time from separate channels.
 *
 * Needed for the balance exercises, where the listener moves faders and has to
 * hear the result at once. Re-rendering eight seconds of synthesis on every
 * slider movement would be far too slow, and applying processing to a finished
 * stereo mix cannot recover a channel that has already been summed away.
 *
 * So the channels are rendered once when the question is set, and mixed here
 * per sample with gains that can change at any time. Moving a fader costs a
 * multiply.
 */
class StemMixSource(
    private val stems: List<Stem>,
    val sampleRate: Int,
) : AudioSource {

    /** One rendered channel, with where it sits and how loud it should be. */
    class Stem(
        val name: String,
        val samples: DoubleArray,
        val pan: Double,
        /** Fader position in a correctly balanced mix, in dB. */
        val balancedLevelDb: Double,
    )

    /** Per-channel fader offset from the balanced position, in dB. */
    private val offsetsDb = DoubleArray(stems.size)

    /**
     * The gain actually being applied, which chases the fader rather than
     * jumping to it.
     *
     * Without this, dragging a fader zippers and switching to the reference
     * balance bangs, because a channel can move by 18 dB between one block and
     * the next. The ramp is per block, which at this block size is a few
     * milliseconds: fast enough to feel immediate, slow enough to be silent.
     */
    private val appliedGain = DoubleArray(stems.size) { Double.NaN }

    override val loopFrames: Int = stems.minOfOrNull { it.samples.size } ?: 0

    override var position: Int = 0
        private set

    /**
     * Scales the summed mix.
     *
     * Fixed rather than normalised per render, because a normalising step would
     * quietly undo the fader the listener just moved.
     */
    private val masterGain: Double = stems.size.let { if (it == 0) 1.0 else 0.8 / kotlin.math.sqrt(it.toDouble()) }

    fun channelNames(): List<String> = stems.map { it.name }

    fun offsetDb(index: Int): Double = offsetsDb.getOrElse(index) { 0.0 }

    /** Where this channel sits in a correctly balanced mix, in dB. */
    fun balancedLevelDb(index: Int): Double =
        stems.getOrNull(index)?.balancedLevelDb ?: 0.0

    /** The channel's actual level: its balanced position plus the fader offset. */
    fun absoluteLevelDb(index: Int): Double = balancedLevelDb(index) + offsetDb(index)

    /** Moves one channel's fader. Safe to call while playing. */
    fun setOffsetDb(index: Int, valueDb: Double) {
        if (index in offsetsDb.indices) offsetsDb[index] = valueDb
    }

    fun setAllOffsets(valuesDb: DoubleArray) {
        for (i in offsetsDb.indices) {
            offsetsDb[i] = valuesDb.getOrElse(i) { 0.0 }
        }
    }

    override fun seek(frame: Int) {
        position = if (loopFrames > 0) frame.coerceIn(0, loopFrames - 1) else 0
    }

    override fun seekRandom(random: Random) {
        position = if (loopFrames > 1) random.nextInt(loopFrames) else 0
    }

    override fun reset() {
        position = 0
    }

    override fun read(out: FloatArray, framesToRead: Int) {
        java.util.Arrays.fill(out, 0, framesToRead * 2, 0f)
        if (loopFrames == 0) return

        for ((index, stem) in stems.withIndex()) {
            val target = decibelsToLinear(stem.balancedLevelDb + offsetsDb[index]) * masterGain
            // The first block starts at its target, so playback does not fade
            // up from nothing every time a question is set.
            val start = if (appliedGain[index].isNaN()) target else appliedGain[index]
            appliedGain[index] = target
            val step = if (framesToRead > 0) (target - start) / framesToRead else 0.0

            // Equal power, so a fader move changes that channel's contribution
            // without moving the whole image.
            val angle = (stem.pan.coerceIn(-1.0, 1.0) + 1.0) * PI / 4.0
            val leftWeight = cos(angle)
            val rightWeight = sin(angle)

            var read = position
            var gain = start
            for (frame in 0 until framesToRead) {
                val value = stem.samples[read]
                out[frame * 2] += (value * gain * leftWeight).toFloat()
                out[frame * 2 + 1] += (value * gain * rightWeight).toFloat()
                gain += step
                read += 1
                if (read >= loopFrames) read = 0
            }
        }

        position += framesToRead
        if (loopFrames > 0) position %= loopFrames
    }
}
