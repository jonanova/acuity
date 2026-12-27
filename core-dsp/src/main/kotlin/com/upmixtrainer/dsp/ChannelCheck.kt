package com.upmixtrainer.dsp

import com.upmixtrainer.language.Words
import kotlin.math.PI
import kotlin.math.sin

/**
 * Test signals for verifying that the listening chain is actually stereo.
 *
 * Critical listening depends on the signal path being what you think it is.
 * Windows enhancements, interface mixers, monitor controllers and Bluetooth
 * codecs can all sum, swap or fold channels without saying so, and every
 * spatial exercise becomes meaningless if they do.
 *
 * [OUT_OF_PHASE] is the decisive one. It is the same noise in both channels
 * with one inverted, so it has no mono component at all. On a correct stereo
 * path it sounds wide and diffuse; anywhere the two channels are summed it
 * cancels to near silence. No other test distinguishes a summed path so
 * unambiguously.
 */
enum class ChannelCheck(val label: Words, val expectation: Words) {
    LEFT_ONLY(
        Words("Left only", "Nur links"),
        Words(
            "You should hear this on the left only. If it plays on both sides, something mixes left and right together.",
            "Das solltest du nur links hören. Kommt es von beiden Seiten, mischt irgendetwas links und rechts zusammen.",
        ),
    ),
    RIGHT_ONLY(
        Words("Right only", "Nur rechts"),
        Words(
            "You should hear this on the right only. If it plays on both sides, something mixes left and right together.",
            "Das solltest du nur rechts hören. Kommt es von beiden Seiten, mischt irgendetwas links und rechts zusammen.",
        ),
    ),
    MONO(
        Words("Mono (centre)", "Mono (Mitte)"),
        Words(
            "Both sides play the same, so the sound should sit exactly in the middle.",
            "Beide Seiten spielen dasselbe. Der Klang sollte genau in der Mitte sitzen.",
        ),
    ),
    OUT_OF_PHASE(
        Words("Out of phase", "Gegenphasig"),
        Words(
            "It should sound wide and have no middle. If it gets very quiet or goes away, something mixes left and right together.",
            "Das sollte breit klingen und keine Mitte haben. Wird es sehr leise oder verschwindet, mischt irgendetwas links und rechts zusammen.",
        ),
    ),
    ;

    companion object {
        /** Above the checks. */
        val PURPOSE = Words(
            "Check first that left and right really come out left and right. Otherwise you cannot do the exercises about space.",
            "Prüf zuerst, ob links und rechts wirklich links und rechts ankommen. Sonst kannst du die Übungen zum Raum nicht lösen.",
        )

        /** What to expect of the one that plays. As long as none does, the most important one is introduced. */
        fun advice(playing: ChannelCheck?): Words = playing?.expectation
            ?: (Words("The most important one is \"${OUT_OF_PHASE.label.en}\". ", "Am wichtigsten ist „${OUT_OF_PHASE.label.de}“. ") + OUT_OF_PHASE.expectation)
    }
}

/** Generates the [ChannelCheck] signals. */
object ChannelCheckSignal {

    /**
     * Builds a loopable buffer for [check].
     *
     * Pink noise rather than a tone: a tone at a single frequency can be
     * cancelled or reinforced by room modes and by the headphone itself, which
     * would make the out-of-phase test unreliable. Broadband noise averages
     * that out.
     */
    fun build(
        check: ChannelCheck,
        sampleRate: Int,
        seconds: Int = 10,
        targetDbfsRms: Double = Loudness.DEFAULT_TARGET_DBFS_RMS,
    ): LoopBuffer {
        val frames = seconds * sampleRate
        val samples = FloatArray(frames * 2)
        val noise = PinkNoise(seed = 31)

        for (frame in 0 until frames) {
            val value = noise.next().toFloat()
            val index = frame * 2
            when (check) {
                ChannelCheck.LEFT_ONLY -> {
                    samples[index] = value
                    samples[index + 1] = 0f
                }

                ChannelCheck.RIGHT_ONLY -> {
                    samples[index] = 0f
                    samples[index + 1] = value
                }

                ChannelCheck.MONO -> {
                    samples[index] = value
                    samples[index + 1] = value
                }

                ChannelCheck.OUT_OF_PHASE -> {
                    samples[index] = value
                    samples[index + 1] = -value
                }
            }
        }

        Loudness.normaliseInPlace(samples, targetDbfsRms)
        return LoopBuffer(samples, sampleRate, crossfadeMs = 50.0)
    }

    /**
     * Level remaining after summing left and right to mono, in dB relative to
     * the original.
     *
     * A value near zero means the signal is mostly mono. A very large negative
     * value means it cancels, which is what [ChannelCheck.OUT_OF_PHASE] is for.
     */
    fun monoSumLevelDb(samples: FloatArray, frames: Int = samples.size / 2): Double {
        var originalSquares = 0.0
        var summedSquares = 0.0
        for (frame in 0 until frames) {
            val l = samples[frame * 2].toDouble()
            val r = samples[frame * 2 + 1].toDouble()
            originalSquares += (l * l + r * r) / 2.0
            val summed = (l + r) / 2.0
            summedSquares += summed * summed
        }
        if (originalSquares <= 0.0) return -200.0
        return linearToDecibels(kotlin.math.sqrt(summedSquares / originalSquares))
    }

    /**
     * A steady sine, optionally in one ear only.
     *
     * Per-ear tones are what make a headphone calibration worth doing:
     * asymmetric high-frequency loss is common, and a tone in both ears only
     * ever measures the better one.
     *
     * The tone is faded in and out at the loop seam so that switching
     * frequencies during calibration does not produce a click, which at
     * 16 kHz would be more audible than the tone itself and would corrupt the
     * answer.
     */
    fun tone(
        frequencyHz: Double,
        sampleRate: Int,
        seconds: Int = 5,
        amplitude: Double = 0.1,
        leftEnabled: Boolean = true,
        rightEnabled: Boolean = true,
    ): LoopBuffer {
        val frames = seconds * sampleRate
        val samples = FloatArray(frames * 2)
        // Whole cycles, so the loop point lands where the waveform does.
        val cycles = kotlin.math.round(frequencyHz * seconds).coerceAtLeast(1.0)
        val effectiveHz = cycles / seconds
        val fadeFrames = (0.02 * sampleRate).toInt().coerceAtMost(frames / 4)

        for (frame in 0 until frames) {
            val envelope = when {
                frame < fadeFrames -> frame.toDouble() / fadeFrames
                frame > frames - fadeFrames -> (frames - frame).toDouble() / fadeFrames
                else -> 1.0
            }
            val value = amplitude * envelope *
                sin(2.0 * PI * effectiveHz * frame / sampleRate)
            samples[frame * 2] = if (leftEnabled) value.toFloat() else 0f
            samples[frame * 2 + 1] = if (rightEnabled) value.toFloat() else 0f
        }
        return LoopBuffer(samples, sampleRate, crossfadeMs = 0.0)
    }

    /**
     * Reference signal for the level step.
     *
     * Pink noise rather than a tone: it is broadband, so the listener sets a
     * level that is sensible across the spectrum instead of one that happens
     * to suit a single frequency and a single room mode.
     */
    fun referenceNoise(sampleRate: Int, seconds: Int = 10, targetDbfsRms: Double): LoopBuffer {
        val frames = seconds * sampleRate
        val samples = PinkNoise.stereoBuffer(frames, leftSeed = 21, rightSeed = 22)
        Loudness.normaliseInPlace(samples, targetDbfsRms)
        return LoopBuffer(samples, sampleRate, crossfadeMs = 50.0)
    }
}

