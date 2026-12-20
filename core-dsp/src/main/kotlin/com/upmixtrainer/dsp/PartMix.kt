package com.upmixtrainer.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The four things a mix-check question can get wrong. */
enum class MixPart(val label: String) {
    VOCALS("Vocals"),
    INSTRUMENTS("Instruments"),
    DRUMS("Drums"),
    REVERB("Reverb"),
}

/**
 * A ten-second song section built as three dry buses and one reverb return.
 *
 * Each part is set to its researched level relative to the whole mix, and
 * every rendered version is matched to [TARGET_LKFS]. The matching matters:
 * if a faulty version were louder or quieter than the balanced one, the
 * listener could answer from level alone instead of from the balance.
 *
 * The reverb is fed from the same buses as the faders, so moving a part also
 * moves the reverb it sends, as on a console. Only the return level is its own.
 */
class PartMix private constructor(
    val channelNames: List<String>,
    private val dry: Map<MixPart, FloatArray>,
    private val wet: Map<MixPart, FloatArray>,
    private val busGain: Map<MixPart, Double>,
    private val returnGain: Double,
) {
    private val dryParts = listOf(MixPart.VOCALS, MixPart.INSTRUMENTS, MixPart.DRUMS)

    /** The mix with parts moved by these offsets, matched to TARGET_LKFS. Interleaved stereo, 10 s. */
    fun render(offsetsDb: Map<MixPart, Double> = emptyMap()): FloatArray {
        val mix = assemble(offsetsDb, includeDry = dryParts.toSet(), includeReturn = true)
        val gain = decibelsToLinear(TARGET_LKFS - ProgrammeLoudness.lkfs(mix)).toFloat()
        for (i in mix.indices) mix[i] *= gain
        return mix
    }

    /** One part's loudness minus the whole mix's: dry signal for the first three, the return for REVERB. */
    fun relativeLu(part: MixPart, offsetsDb: Map<MixPart, Double> = emptyMap()): Double {
        val whole = ProgrammeLoudness.lkfs(assemble(offsetsDb, dryParts.toSet(), true))
        val alone = if (part == MixPart.REVERB) {
            assemble(offsetsDb, emptySet(), true)
        } else {
            assemble(offsetsDb, setOf(part), false)
        }
        return ProgrammeLoudness.lkfs(alone) - whole
    }

    /**
     * Sums the chosen dry buses and, optionally, the reverb return, before the final gain.
     *
     * Each part's fader scales its dry bus and its send to the reverb alike;
     * the return's own offset scales the sum of those sends.
     */
    private fun assemble(offsetsDb: Map<MixPart, Double>, includeDry: Set<MixPart>, includeReturn: Boolean): FloatArray {
        val out = FloatArray(dry.getValue(MixPart.VOCALS).size)
        val returnScale = decibelsToLinear(offsetsDb[MixPart.REVERB] ?: 0.0) * returnGain
        for (part in dryParts) {
            val fader = decibelsToLinear(offsetsDb[part] ?: 0.0) * busGain.getValue(part)
            val dryScale = if (part in includeDry) fader else 0.0
            val wetScale = if (includeReturn) fader * returnScale else 0.0
            val dryBus = dry.getValue(part)
            val wetBus = wet.getValue(part)
            val dryF = dryScale.toFloat()
            val wetF = wetScale.toFloat()
            for (i in out.indices) out[i] += dryBus[i] * dryF + wetBus[i] * wetF
        }
        return out
    }

    companion object {
        const val TARGET_LKFS = -20.0
        const val SECONDS = 10

        /** Levels relative to the whole mix, in LU. */
        val TARGET_LU: Map<MixPart, Double> = mapOf(
            MixPart.VOCALS to -3.0,
            MixPart.INSTRUMENTS to -5.5,
            MixPart.DRUMS to -7.5,
            MixPart.REVERB to -14.0,
        )

        private val DRUM_NAMES = setOf("Kick", "Snare", "Hi-hat", "Tom")
        private val VOCAL_NAMES = setOf("Lead vocal", "Harmony vocal")
        private const val HIGHPASS_HZ = 200.0
        private const val DECAY_SECONDS = 1.2

        fun create(random: Random, sampleRate: Int = 48_000): PartMix {
            val elements = arrangement(random)
            val frames = SECONDS * sampleRate
            val stems = MixBuilder.renderStems(elements, sampleRate, SECONDS, random)

            // Same equal-power pan law as MixBuilder.build.
            val dry = MixPart.values().filter { it != MixPart.REVERB }.associateWith { FloatArray(frames * 2) }
            for ((element, stem) in elements.zip(stems)) {
                val part = partOf(element.name)
                val bus = dry.getValue(part)
                val gain = decibelsToLinear(stem.balancedLevelDb)
                val angle = (stem.pan.coerceIn(-1.0, 1.0) + 1.0) * PI / 4.0
                val left = cos(angle) * gain
                val right = sin(angle) * gain
                for (frame in 0 until frames) {
                    bus[frame * 2] += (stem.samples[frame] * left).toFloat()
                    bus[frame * 2 + 1] += (stem.samples[frame] * right).toFloat()
                }
            }

            val busGain = dry.mapValues { (part, bus) ->
                decibelsToLinear(TARGET_LU.getValue(part) - ProgrammeLoudness.lkfs(bus, sampleRate))
            }
            val wet = dry.mapValues { (_, bus) -> reverbBus(bus, frames, sampleRate) }

            val sends = FloatArray(frames * 2)
            for ((part, bus) in wet) {
                val gain = busGain.getValue(part).toFloat()
                for (i in sends.indices) sends[i] += bus[i] * gain
            }
            val returnGain = decibelsToLinear(TARGET_LU.getValue(MixPart.REVERB) - ProgrammeLoudness.lkfs(sends, sampleRate))

            return PartMix(elements.map { it.name }, dry, wet, busGain, returnGain)
        }

        /** Kick, snare, hi-hat, bass and lead always; guitar and/or keys; tom and harmony by chance. */
        private fun arrangement(random: Random): List<MixElement> {
            val byName = MixElement.DEFAULT.associateBy { it.name }
            val names = mutableListOf("Kick", "Snare", "Bass", "Hi-hat")
            if (random.nextBoolean()) names += "Tom"
            when (random.nextInt(3)) {
                0 -> names += "Guitar"
                1 -> names += "Keys"
                else -> names += listOf("Guitar", "Keys")
            }
            names += "Lead vocal"
            if (random.nextBoolean()) names += "Harmony vocal"
            return names.map { byName.getValue(it) }
        }

        private fun partOf(name: String) = when (name) {
            in DRUM_NAMES -> MixPart.DRUMS
            in VOCAL_NAMES -> MixPart.VOCALS
            else -> MixPart.INSTRUMENTS
        }

        /**
         * Reverb of one bus, as it sounds once the loop has been running.
         *
         * The loop plays over and over, so the tail of its last hit rings into
         * its first. Running the filter and reverb through twice with their
         * state kept, and keeping only the second pass, builds that in.
         * The high-pass keeps low end out of the reverb, as an engineer would.
         */
        private fun reverbBus(bus: FloatArray, frames: Int, sampleRate: Int): FloatArray {
            val coefficients = BiquadDesign.highpass(HIGHPASS_HZ, sampleRate)
            val left = Biquad(coefficients)
            val right = Biquad(coefficients)
            val reverb = ReverbEffect(100.0, DECAY_SECONDS)
            reverb.prepare(sampleRate)
            val out = bus.copyOf()
            repeat(2) {
                for (frame in 0 until frames) {
                    out[frame * 2] = left.process(bus[frame * 2].toDouble()).toFloat()
                    out[frame * 2 + 1] = right.process(bus[frame * 2 + 1].toDouble()).toFloat()
                }
                reverb.process(out, frames)
            }
            return out
        }
    }
}
