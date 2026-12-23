package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Additive synthesis for the generated mix.
 *
 * An earlier version made every part from band-limited noise bursts. That is
 * cheap to write and sounds it: noise through a band-pass has no harmonic
 * structure, so everything came out as a filtered click and the result was
 * closer to an early games console than to a band.
 *
 * These voices are built the way the instruments actually behave: a harmonic
 * series with a plausible rolloff, per-harmonic decay so the top dies before
 * the fundamental, pitch envelopes where the physics has one, and noise only
 * where there really is noise. It is still synthesis and will not be mistaken
 * for a recording, but it has the harmonic and temporal structure the exercises
 * depend on.
 */
object Instruments {

    /**
     * Kick drum: a pitch-swept sine with a click.
     *
     * The sweep from about 90 Hz to 45 Hz is what gives a kick its punch; a
     * static low sine sounds like a test tone.
     */
    fun kick(frames: Int, sampleRate: Int, random: Random): DoubleArray {
        val out = DoubleArray(frames)
        var phase = 0.0
        for (frame in 0 until frames) {
            val t = frame.toDouble() / sampleRate
            val pitch = 45.0 + 45.0 * exp(-t / 0.035)
            val body = sin(phase) * exp(-t / 0.16)
            // Beater click: short, bright, and gone in 8 ms.
            val click = (random.nextDouble() * 2 - 1) * exp(-t / 0.008) * 0.35
            out[frame] = body * 0.9 + click
            phase += 2.0 * PI * pitch / sampleRate
        }
        return out
    }

    /**
     * Snare: a tuned shell plus a burst of wire noise.
     *
     * The two parts decay at different rates, which is what makes a snare
     * sound like a snare rather than a filtered noise gate.
     */
    fun snare(frames: Int, sampleRate: Int, random: Random): DoubleArray {
        val out = DoubleArray(frames)
        var lowPhase = 0.0
        var highPhase = 0.0
        for (frame in 0 until frames) {
            val t = frame.toDouble() / sampleRate
            val shell = (sin(lowPhase) * 0.6 + sin(highPhase) * 0.4) * exp(-t / 0.09)
            val wires = (random.nextDouble() * 2 - 1) * exp(-t / 0.13)
            out[frame] = shell * 0.5 + wires * 0.5
            lowPhase += 2.0 * PI * 185.0 / sampleRate
            highPhase += 2.0 * PI * 330.0 / sampleRate
        }
        return out
    }

    /** Tom: a tuned membrane with a gentle pitch drop. */
    fun tom(frames: Int, sampleRate: Int, fundamentalHz: Double): DoubleArray {
        val out = DoubleArray(frames)
        var phase = 0.0
        var overtonePhase = 0.0
        for (frame in 0 until frames) {
            val t = frame.toDouble() / sampleRate
            val pitch = fundamentalHz * (1.0 + 0.18 * exp(-t / 0.05))
            out[frame] = (sin(phase) + 0.3 * sin(overtonePhase)) * exp(-t / 0.35) * 0.7
            phase += 2.0 * PI * pitch / sampleRate
            overtonePhase += 2.0 * PI * pitch * 1.6 / sampleRate
        }
        return out
    }

    /** Hi-hat: dense inharmonic partials, not white noise. */
    fun hiHat(frames: Int, sampleRate: Int, open: Boolean): DoubleArray {
        val out = DoubleArray(frames)
        // Ratios chosen to be mutually inharmonic, which is what gives metal
        // its clangorous character.
        val ratios = listOf(1.0, 1.34, 1.79, 2.41, 3.17, 4.09)
        val base = 3200.0
        val decay = if (open) 0.32 else 0.045
        val phases = DoubleArray(ratios.size)

        for (frame in 0 until frames) {
            val t = frame.toDouble() / sampleRate
            var value = 0.0
            for (i in ratios.indices) {
                value += sin(phases[i])
                phases[i] += 2.0 * PI * base * ratios[i] / sampleRate
            }
            out[frame] = value / ratios.size * exp(-t / decay)
        }
        return out
    }

    /**
     * A plucked or struck string: harmonic series with per-harmonic decay.
     *
     * Higher harmonics decaying faster than lower ones is the single most
     * important detail. Without it the tone stays bright all the way through
     * and sounds synthetic no matter what else is done.
     */
    fun pluck(
        frames: Int,
        sampleRate: Int,
        fundamentalHz: Double,
        harmonics: Int = 12,
        brightness: Double = 1.3,
    ): DoubleArray {
        val out = DoubleArray(frames)
        val phases = DoubleArray(harmonics)
        for (frame in 0 until frames) {
            val t = frame.toDouble() / sampleRate
            var value = 0.0
            for (h in 1..harmonics) {
                val amplitude = 1.0 / h.toDouble().pow(brightness)
                // The nth harmonic decays about n times faster.
                val decay = exp(-t * (1.0 + h * 0.55) / 0.9)
                value += sin(phases[h - 1]) * amplitude * decay
                phases[h - 1] += 2.0 * PI * fundamentalHz * h / sampleRate
            }
            out[frame] = value * 0.5
        }
        return out
    }

    /** Bowed or blown: sustained, with vibrato and a soft attack. */
    fun sustained(
        frames: Int,
        sampleRate: Int,
        fundamentalHz: Double,
        harmonics: Int = 10,
        vibratoHz: Double = 5.2,
    ): DoubleArray {
        val out = DoubleArray(frames)
        val phases = DoubleArray(harmonics)
        for (frame in 0 until frames) {
            val t = frame.toDouble() / sampleRate
            val vibrato = 1.0 + 0.004 * sin(2.0 * PI * vibratoHz * t)
            val attack = 1.0 - exp(-t / 0.08)
            var value = 0.0
            for (h in 1..harmonics) {
                value += sin(phases[h - 1]) / h.toDouble().pow(1.5)
                phases[h - 1] += 2.0 * PI * fundamentalHz * vibrato * h / sampleRate
            }
            out[frame] = value * attack * 0.6
        }
        return out
    }

    /**
     * A voice: glottal pulses shaped by formants.
     *
     * Formants are what make a voice sound like a voice, and they are fixed
     * while the pitch moves, which is why filtering the pulse train works and
     * simply adding harmonics does not.
     */
    fun voice(
        frames: Int,
        sampleRate: Int,
        pitchHz: Double,
        formants: List<Double>,
        random: Random,
    ): DoubleArray {
        val source = FloatArray(frames * 2)
        var phase = 0.0

        for (frame in 0 until frames) {
            val t = frame.toDouble() / sampleRate
            // Syllables, with a little pitch movement so it is not a drone.
            val syllable = 0.55 + 0.45 * sin(2.0 * PI * 3.4 * t)
            val inflection = 1.0 + 0.03 * sin(2.0 * PI * 0.4 * t)
            val glottal = sin(phase) + 0.45 * sin(2 * phase) + 0.22 * sin(3 * phase) +
                0.11 * sin(4 * phase)
            val breath = (random.nextDouble() * 2 - 1) * 0.06
            val value = ((glottal + breath) * syllable * 0.3).toFloat()
            source[frame * 2] = value
            source[frame * 2 + 1] = value
            phase += 2.0 * PI * pitchHz * inflection / sampleRate
            if (phase > 2 * PI) phase -= 2 * PI
        }

        val chain = EffectChain(
            formants.mapIndexed { index, hz ->
                PeakingEqEffect(hz, 4.0 + index, 11.0 - index * 2.0)
            } + listOf(
                CascadedFilterEffect(FilterKind.HIGHPASS, 95.0, FilterSlope.SLOPE_24),
                CascadedFilterEffect(FilterKind.LOWPASS, 7500.0, FilterSlope.SLOPE_24),
            ),
        )
        chain.prepare(sampleRate)
        chain.process(source, frames)

        return DoubleArray(frames) { source[it * 2].toDouble() }
    }
}
