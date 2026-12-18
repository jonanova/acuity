package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Simulates acoustic feedback as the loop it actually is.
 *
 * Three earlier attempts got this wrong in instructive ways. A static
 * high-gain peaking filter could only boost energy the programme already had,
 * so the "feedback" died whenever the band stopped. Replacing it with a real
 * loop fixed that, but holding the ring at a constant level with an automatic
 * gain control flattened it into a steady sine. Removing the gain control
 * helped, but a single resonator in a fixed loop is still, mathematically, a
 * sine oscillator, and it sounded like one.
 *
 * What was missing is the room. A real feedback path is a loudspeaker firing
 * into a room and back into a microphone, and that path has dozens of modes.
 * One of them has the most gain and is the one that goes, but its neighbours
 * are within a decibel or two and ring along with it. That is why real
 * feedback has a body and a slight roughness rather than being a pure tone,
 * and why it wanders: nothing in a room holds still, and a few centimetres of
 * movement swings the loop phase enough to make the howl swell and dip.
 *
 * So this models three things together:
 *
 * 1. **Several modes in the loop.** The target frequency dominates; a handful
 *    of others at non-harmonic spacings ring underneath it. Non-harmonic
 *    matters: harmonics would fuse into one bright tone, whereas real room
 *    modes beat against each other.
 * 2. **A path that moves.** The delay drifts slowly by a fraction of a
 *    percent, which is a performer swaying, and that continuously retunes the
 *    loop phase. This is what makes feedback breathe.
 * 3. **Loop gain, not level control.** How far past unity the loop sits is the
 *    only thing setting the character:
 *
 * - **Just below unity** the system does not howl, it *rings*. Programme
 *   energy at the resonance excites it, it decays over a few hundred
 *   milliseconds, and the next syllable excites it again. It rides on the
 *   voice rather than replacing it. This is the everyday case, the one that
 *   makes a vocal sound harsh and boxy long before anyone shouts "feedback".
 * - **Above unity** it builds fast and takes over until something clips or
 *   somebody pulls a fader.
 */
class FeedbackResonanceEffect(
    val frequencyHz: Double,
    /**
     * Loop gain in dB relative to the point of instability.
     *
     * Below 0 the system rings and decays; above 0 it howls and builds. The
     * value is small either way: real systems live within a decibel of the
     * edge, which is why feedback seems to appear out of nowhere.
     */
    var loopGainDb: Double = -0.4,
    /** Narrowness of the dominant resonance. Rooms are sharp; this is high. */
    var q: Double = 60.0,
    /** How loud the ring sits in the output, relative to the programme. */
    var ringMixDb: Double = 0.0,
    /** Microphone-to-loudspeaker-to-microphone path, in milliseconds. */
    var acousticDelayMs: Double = 11.0,
) : StereoEffect, MagnitudeResponse {

    override val name: String = "feedback-${frequencyHz.toInt()}Hz"

    /**
     * One resonance in the acoustic path.
     *
     * @param ratio centre frequency as a multiple of the dominant one
     * @param relativeGainDb how much less loop gain this mode has
     * @param qScale narrowness relative to the dominant mode
     */
    private class Mode(val ratio: Double, val relativeGainDb: Double, val qScale: Double)

    /**
     * The modes making up the path.
     *
     * The ratios are deliberately not small whole-number fractions. Anything
     * harmonically related fuses into a single timbre; these beat against each
     * other instead, which is what gives real feedback its rough, hollow
     * quality. They are also kept more than half an octave from the dominant:
     * closer neighbours sound more like a real room but blur which frequency
     * is actually ringing, and the exercise depends on that being
     * unambiguous. The dominant mode is 6 dB or more above the rest.
     */
    private val modes = listOf(
        Mode(1.0, 0.0, 1.0),
        Mode(0.4271, -9.0, 0.45),
        Mode(0.6389, -7.0, 0.5),
        Mode(1.5713, -6.5, 0.55),
        Mode(2.3417, -9.5, 0.45),
        Mode(3.1892, -13.0, 0.4),
    )

    private var sampleRate = 0
    private val filtersLeft = Array(modes.size) { Biquad() }
    private val filtersRight = Array(modes.size) { Biquad() }
    private val modeGain = DoubleArray(modes.size)
    private var lineLeft = FloatArray(0)
    private var lineRight = FloatArray(0)
    private var writeIndex = 0
    private var delaySamples = 0
    private var wobbleSamples = 0.0
    private var phase = 0.0

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate

        val nyquist = sampleRate / 2.0
        for ((index, mode) in modes.withIndex()) {
            val centre = frequencyHz * mode.ratio
            // A mode pushed past Nyquist is simply not in the room; muting it
            // is better than folding it back to some arbitrary frequency.
            val usable = centre in 20.0..(nyquist * 0.9)
            modeGain[index] = if (usable) decibelsToLinear(mode.relativeGainDb) else 0.0
            val coefficients = bandpassCoefficients(
                if (usable) centre else frequencyHz,
                sampleRate,
                (q * mode.qScale).coerceAtLeast(2.0),
            )
            filtersLeft[index].coefficients = coefficients
            filtersRight[index].coefficients = coefficients
        }

        delaySamples = alignedDelaySamples(sampleRate)
        wobbleSamples = delaySamples * WOBBLE_FRACTION
        // Headroom at both ends so the moving read point never runs past the
        // write point or off the end of the buffer.
        val length = delaySamples + Math.ceil(wobbleSamples).toInt() + 4
        lineLeft = FloatArray(length)
        lineRight = FloatArray(length)
        reset()
    }

    /**
     * Delay rounded to a whole number of periods of [frequencyHz].
     *
     * A loop only builds at frequencies whose round trip returns in phase, so
     * with an arbitrary delay the target frequency largely cancels itself and
     * the system rings at whatever nearby frequency happens to fit instead.
     * That is exactly what happens in a real room, and it is exactly why one
     * particular frequency is the one that goes.
     *
     * The exercise needs the ring to be at the frequency it is asking about,
     * so the delay is snapped to the nearest whole period. Physically this is
     * the same statement as "this room favours this frequency". The drift
     * applied on top then moves it continuously off and back on to that
     * alignment, which is what stops it sounding like a signal generator.
     */
    private fun alignedDelaySamples(sampleRate: Int): Int {
        val samplesPerPeriod = sampleRate / frequencyHz
        val target = acousticDelayMs / 1000.0 * sampleRate
        val periods = Math.round(target / samplesPerPeriod).toInt().coerceAtLeast(1)
        return Math.round(periods * samplesPerPeriod).toInt().coerceAtLeast(2)
    }

    /**
     * Constant-peak-gain band-pass.
     *
     * A band-pass with 0 dB peak gain means [loopGainDb] really is the margin
     * to instability: the threshold sits at 0 dB rather than at some value
     * that depends on Q.
     */
    private fun bandpassCoefficients(frequencyHz: Double, sampleRate: Int, q: Double): BiquadCoefficients {
        val w0 = 2.0 * PI * frequencyHz.coerceIn(20.0, sampleRate / 2.0 * 0.95) / sampleRate
        val cosW0 = kotlin.math.cos(w0)
        val alpha = kotlin.math.sin(w0) / (2.0 * q)

        val b0 = alpha
        val b1 = 0.0
        val b2 = -alpha
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha
        return BiquadCoefficients(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    /** How long the ring takes to fall 60 dB, in seconds. */
    val ringDecaySeconds: Double
        get() {
            val gain = decibelsToLinear(loopGainDb)
            if (gain >= 1.0) return Double.POSITIVE_INFINITY
            val roundTrip = acousticDelayMs / 1000.0
            return -3.0 * roundTrip / kotlin.math.log10(gain)
        }

    /** The resonance, for drawing and for matching a notch against it. */
    override fun magnitudeDbAt(frequencyHz: Double): Double {
        if (sampleRate <= 0) return 0.0
        val bandwidth = 1.0 / q
        val offset = kotlin.math.abs(kotlin.math.ln(frequencyHz / this.frequencyHz)) / bandwidth
        val height = (12.0 + ringMixDb).coerceIn(4.0, 24.0)
        return height * kotlin.math.exp(-offset * offset)
    }

    /**
     * Two slow oscillations at an irrational frequency ratio.
     *
     * Their sum never repeats, so the drift does not settle into an audible
     * pattern the way a single LFO would. Being generated rather than random
     * keeps the effect reproducible, which the tests rely on.
     */
    private fun drift(): Double =
        0.62 * sin(phase) + 0.38 * sin(phase * 2.7182818)

    /** Reads the delay line at a fractional position, wrapping as needed. */
    private fun readInterpolated(line: FloatArray, position: Double): Double {
        val length = line.size
        var wrapped = position
        while (wrapped < 0.0) wrapped += length
        while (wrapped >= length) wrapped -= length
        val base = wrapped.toInt()
        val fraction = wrapped - base
        val next = if (base + 1 >= length) 0 else base + 1
        return line[base] * (1.0 - fraction) + line[next] * fraction
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (lineLeft.isEmpty()) return

        val loopGain = decibelsToLinear(loopGainDb)
        val ringMix = decibelsToLinear(ringMixDb)
        // Amplifier headroom: what stops a runaway loop in a real system, and
        // the only thing bounding it here. No level is imposed below it, so the
        // ring is free to follow the programme.
        val ceiling = decibelsToLinear(Loudness.DEFAULT_TARGET_DBFS_RMS + HEADROOM_DB)
        val phaseStep = 2.0 * PI * WOBBLE_RATE_HZ / sampleRate

        var i = 0
        while (i < frames * 2) {
            val offset = drift()
            // The path length changes, which retunes the loop phase and makes
            // the howl swell and dip instead of sitting still.
            val readPosition = writeIndex - delaySamples + wobbleSamples * offset

            val delayedLeft = readInterpolated(lineLeft, readPosition)
            val delayedRight = readInterpolated(lineRight, readPosition)

            var ringLeft = 0.0
            var ringRight = 0.0
            for (m in modes.indices) {
                val gain = modeGain[m]
                if (gain == 0.0) continue
                ringLeft += filtersLeft[m].process(delayedLeft) * gain
                ringRight += filtersRight[m].process(delayedRight) * gain
            }

            ringLeft = saturate(ringLeft * loopGain, ceiling)
            ringRight = saturate(ringRight * loopGain, ceiling)

            val inputLeft = buffer[i].toDouble()
            val inputRight = buffer[i + 1].toDouble()

            // Programme plus what is already ringing goes back round the loop.
            // Below unity this decays between excitations, which is the ring;
            // above unity it compounds, which is the howl.
            lineLeft[writeIndex] = (inputLeft + ringLeft).toFloat()
            lineRight[writeIndex] = (inputRight + ringRight).toFloat()

            buffer[i] = (inputLeft + ringLeft * ringMix).toFloat()
            buffer[i + 1] = (inputRight + ringRight * ringMix).toFloat()

            writeIndex += 1
            if (writeIndex >= lineLeft.size) writeIndex = 0
            phase += phaseStep
            if (phase > 2.0 * PI * 1024) phase -= 2.0 * PI * 1024
            i += 2
        }
    }

    /**
     * Soft clip.
     *
     * A hard clip would add harsh harmonics and turn the howl into a buzz.
     * tanh rounds the peaks the way a driven amplifier does, which is audible
     * as the howl thickening once it gets loud rather than as distortion.
     */
    private fun saturate(value: Double, ceiling: Double): Double =
        ceiling * kotlin.math.tanh(value / ceiling)

    override fun reset() {
        for (filter in filtersLeft) filter.reset()
        for (filter in filtersRight) filter.reset()
        lineLeft.fill(0f)
        lineRight.fill(0f)
        writeIndex = 0
        phase = 0.0
    }

    private companion object {
        /** How far above programme level the loop is allowed to drive. */
        const val HEADROOM_DB = 6.0

        /**
         * How much the path length moves, as a fraction of its length.
         *
         * Half a percent of a ten-metre path is five centimetres, which is
         * less than a singer sways on a held note.
         */
        const val WOBBLE_FRACTION = 0.005

        /** How quickly it moves. Slow: this is bodies, not vibration. */
        const val WOBBLE_RATE_HZ = 0.41
    }
}
/**
 * The corrective notch an engineer would reach for.
 *
 * Deliberately the same shape as [FeedbackResonanceEffect] with the gain
 * inverted, so auditioning the correct answer demonstrates the cure exactly
 * cancelling the fault. Hearing that cancellation is the point of the exercise.
 */
class NotchFilterEffect(
    frequencyHz: Double,
    var depthDb: Double = 18.0,
    var q: Double = 30.0,
) : StereoEffect, MagnitudeResponse {

    override val name: String = "notch"

    /**
     * Centre frequency, retunable while running.
     *
     * A console EQ knob does not rebuild the filter when you turn it, and
     * neither does this. Recreating the effect on every slider movement
     * reset the filter state and made the render core duck the output, which
     * produced a burst of artefacts on every pixel of travel and made sweeping
     * for a ring impossible.
     */
    var frequencyHz: Double = frequencyHz
        set(value) {
            field = value
            design()
        }

    private var sampleRate = 0
    private val left = Biquad()
    private val right = Biquad()

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        left.reset()
        right.reset()
        design()
    }

    /**
     * Recomputes coefficients without touching the filter state.
     *
     * Keeping the state is what makes a sweep continuous: the filter carries
     * on from where it was rather than restarting, so there is no click.
     */
    private fun design() {
        if (sampleRate <= 0) return
        val coefficients = BiquadDesign.peaking(frequencyHz, sampleRate, q, -depthDb)
        left.coefficients = coefficients
        right.coefficients = coefficients
    }

    override fun magnitudeDbAt(frequencyHz: Double): Double =
        linearToDecibels(left.coefficients.magnitudeAt(frequencyHz, sampleRate))

    override fun process(buffer: FloatArray, frames: Int) {
        var i = 0
        while (i < frames * 2) {
            buffer[i] = left.process(buffer[i].toDouble()).toFloat()
            buffer[i + 1] = right.process(buffer[i + 1].toDouble()).toFloat()
            i += 2
        }
    }

    override fun reset() {
        left.reset()
        right.reset()
    }
}

/** What a channel plays. */
enum class Voice { KICK, SNARE, TOM, HI_HAT, BASS, GUITAR, KEYS, LEAD_VOCAL, HARMONY_VOCAL }

/**
 * One channel of a synthetic multichannel mix.
 *
 * The exercises need to move a single channel's fader and ask whether it is
 * still audible, which a finished stereo master cannot support: once the
 * channels are summed they cannot be separated again. So the mix is built here
 * from parts, and each part is a real voice rather than a band of noise.
 */
data class MixElement(
    val name: String,
    val voice: Voice,
    /** Hits per bar, or 0 for a sustained part. */
    val hitsPerBar: Int,
    /** Position in the stereo image, -1 left to +1 right. */
    val pan: Double,
    /** Fader position in a correctly balanced mix, in dB. */
    val levelDb: Double,
) {
    companion object {
        /**
         * A small but representative console.
         *
         * Ordered so that the first four make a rhythm section on their own,
         * which is what the early levels use. The two vocals sit close together
         * in range deliberately: telling one from the other is the harder task
         * and the one that matters when balancing singers.
         */
        val DEFAULT: List<MixElement> = listOf(
            MixElement("Kick", Voice.KICK, 4, 0.0, -4.0),
            MixElement("Snare", Voice.SNARE, 2, 0.0, -6.0),
            MixElement("Bass", Voice.BASS, 8, 0.0, -5.0),
            MixElement("Hi-hat", Voice.HI_HAT, 8, 0.3, -13.0),
            MixElement("Tom", Voice.TOM, 1, -0.4, -11.0),
            MixElement("Guitar", Voice.GUITAR, 4, -0.5, -10.0),
            MixElement("Keys", Voice.KEYS, 0, 0.5, -12.0),
            MixElement("Lead vocal", Voice.LEAD_VOCAL, 0, 0.0, -7.0),
            MixElement("Harmony vocal", Voice.HARMONY_VOCAL, 0, 0.35, -11.0),
        )
    }
}

/** Builds synthetic multichannel mixes from separate parts. */
object MixBuilder {

    private const val BPM = 96.0

    /**
     * Renders [elements] into one stereo mix.
     *
     * @param attenuation per-channel fader offsets in dB.
     */
    fun build(
        elements: List<MixElement>,
        sampleRate: Int,
        seconds: Int = 8,
        attenuation: Map<String, Double> = emptyMap(),
        random: Random = Random(7),
    ): FloatArray {
        val frames = seconds * sampleRate
        val mix = FloatArray(frames * 2)
        val framesPerBar = (60.0 / BPM * 4.0 * sampleRate).toInt()

        for (element in elements) {
            val part = renderChannel(element, frames, framesPerBar, sampleRate, Random(random.nextInt()))
            val gain = decibelsToLinear(element.levelDb + (attenuation[element.name] ?: 0.0))

            // Equal-power pan, so moving a fader cannot be spotted from a
            // change in the overall level of the mix.
            val angle = (element.pan.coerceIn(-1.0, 1.0) + 1.0) * PI / 4.0
            val leftGain = kotlin.math.cos(angle) * gain
            val rightGain = sin(angle) * gain

            for (frame in 0 until frames) {
                mix[frame * 2] += (part[frame] * leftGain).toFloat()
                mix[frame * 2 + 1] += (part[frame] * rightGain).toFloat()
            }
        }

        Loudness.normaliseInPlace(mix)
        return mix
    }

    /**
     * Renders each channel separately, for exercises that mix at playback.
     *
     * Same synthesis as [build]; only the summing is left to the caller.
     */
    fun renderStems(
        elements: List<MixElement>,
        sampleRate: Int,
        seconds: Int = 8,
        random: Random = Random(7),
    ): List<StemMixSource.Stem> {
        val frames = seconds * sampleRate
        val framesPerBar = (60.0 / BPM * 4.0 * sampleRate).toInt()
        return elements.map { element ->
            StemMixSource.Stem(
                name = element.name,
                samples = renderChannel(element, frames, framesPerBar, sampleRate, Random(random.nextInt())),
                pan = element.pan,
                balancedLevelDb = element.levelDb,
            )
        }
    }

    /** Lays one channel out over the bar. */
    private fun renderChannel(
        element: MixElement,
        frames: Int,
        framesPerBar: Int,
        sampleRate: Int,
        random: Random,
    ): DoubleArray {
        val out = DoubleArray(frames)

        if (element.hitsPerBar == 0) {
            sustainedPart(element, out, frames, sampleRate, random)
            return out
        }

        val framesPerHit = framesPerBar / element.hitsPerBar
        val hitFrames = framesPerHit.coerceAtMost(sampleRate)
        var start = 0
        var hitIndex = 0

        while (start < frames) {
            // A bass line rather than one repeated note.
            val note = BASS_NOTES[hitIndex % BASS_NOTES.size]
            val hit = when (element.voice) {
                Voice.KICK -> Instruments.kick(hitFrames, sampleRate, random)
                Voice.SNARE -> Instruments.snare(hitFrames, sampleRate, random)
                Voice.TOM -> Instruments.tom(hitFrames, sampleRate, 110.0)
                Voice.HI_HAT -> Instruments.hiHat(hitFrames, sampleRate, hitIndex % 4 == 2)
                Voice.BASS -> Instruments.pluck(hitFrames, sampleRate, note, harmonics = 10, brightness = 1.6)
                Voice.GUITAR -> Instruments.pluck(hitFrames, sampleRate, note * 4, harmonics = 14, brightness = 1.1)
                else -> Instruments.pluck(hitFrames, sampleRate, note * 2)
            }

            val length = kotlin.math.min(hit.size, frames - start)
            for (i in 0 until length) out[start + i] += hit[i]

            start += framesPerHit
            hitIndex += 1
        }
        return out
    }

    private fun sustainedPart(
        element: MixElement,
        out: DoubleArray,
        frames: Int,
        sampleRate: Int,
        random: Random,
    ) {
        val part = when (element.voice) {
            // Two singers with different pitch and different formants, so the
            // balance between them is a real judgement rather than a level
            // difference on identical material.
            Voice.LEAD_VOCAL -> Instruments.voice(
                frames, sampleRate, pitchHz = 196.0,
                formants = listOf(640.0, 1220.0, 2600.0), random = random,
            )

            Voice.HARMONY_VOCAL -> Instruments.voice(
                frames, sampleRate, pitchHz = 262.0,
                formants = listOf(480.0, 1720.0, 2900.0), random = random,
            )

            else -> Instruments.sustained(frames, sampleRate, fundamentalHz = 330.0)
        }
        for (i in 0 until frames) out[i] += part[i]
    }

    /** A simple walking figure, so the mix has movement. */
    private val BASS_NOTES = listOf(82.4, 82.4, 110.0, 98.0, 82.4, 73.4, 98.0, 110.0)
}


