package com.upmixtrainer.dsp

import com.upmixtrainer.language.Words

/** The four things a mix-check question can get wrong. */
enum class MixPart(val label: Words) {
    VOCALS(Words("Vocals", "Gesang")),
    INSTRUMENTS(Words("Instruments", "Instrumente")),
    DRUMS(Words("Drums", "Schlagzeug")),
    REVERB(Words("Reverb", "Hall")),
}

/**
 * A passage of a song built as three dry buses and one reverb return.
 *
 * Each part is set to its researched level relative to the whole mix, and
 * every rendered version is matched to [TARGET_LKFS]. The matching matters:
 * if a faulty version were louder or quieter than the balanced one, the
 * listener could answer from level alone instead of from the balance.
 *
 * The reverb is fed from the same buses as the faders, so moving a part also
 * moves the reverb it sends, as on a console. The return is then set so that the
 * reverb keeps its share of the mix: otherwise a quiet singer would also mean
 * too little reverb, and two answers would be right.
 */
class PartMix private constructor(
    val channelNames: List<String>,
    private val dry: Map<MixPart, FloatArray>,
    private val wet: Map<MixPart, FloatArray>,
    private val busGain: Map<MixPart, Double>,
    /** The reverb's loudness minus that of the dry parts together, in the balanced mix. */
    private val reverbToDryLu: Double,
) {

    /** The mix with parts moved by these offsets, matched to TARGET_LKFS. Interleaved stereo, as long as the channels. */
    fun render(offsetsDb: Map<MixPart, Double> = emptyMap()): FloatArray {
        val mix = assemble(offsetsDb, includeDry = DRY_PARTS.toSet(), includeReturn = true)
        val gain = decibelsToLinear(TARGET_LKFS - ProgrammeLoudness.lkfs(mix)).toFloat()
        for (i in mix.indices) mix[i] *= gain
        return mix
    }

    /** One part's loudness minus the whole mix's: dry signal for the first three, the return for REVERB. */
    fun relativeLu(part: MixPart, offsetsDb: Map<MixPart, Double> = emptyMap()): Double {
        val whole = ProgrammeLoudness.lkfs(assemble(offsetsDb, DRY_PARTS.toSet(), true))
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
     * the return brings the sum of those sends to its share of the dry mix, and
     * its own offset comes on top.
     */
    private fun assemble(offsetsDb: Map<MixPart, Double>, includeDry: Set<MixPart>, includeReturn: Boolean): FloatArray {
        val faders = DRY_PARTS.associateWith { decibelsToLinear(offsetsDb[it] ?: 0.0) * busGain.getValue(it) }
        val out = sum(dry, faders.filterKeys { it in includeDry })
        if (!includeReturn) return out
        val sends = sum(wet, faders)
        val dryLkfs = ProgrammeLoudness.lkfs(if (includeDry.containsAll(DRY_PARTS)) out else sum(dry, faders))
        val returnDb = dryLkfs + reverbToDryLu - ProgrammeLoudness.lkfs(sends) + (offsetsDb[MixPart.REVERB] ?: 0.0)
        val returnGain = decibelsToLinear(returnDb).toFloat()
        for (i in out.indices) out[i] += sends[i] * returnGain
        return out
    }

    companion object {
        const val TARGET_LKFS = -20.0

        /** Levels relative to the whole mix, in LU. */
        val TARGET_LU: Map<MixPart, Double> = mapOf(
            MixPart.VOCALS to -3.0,
            MixPart.INSTRUMENTS to -5.5,
            MixPart.DRUMS to -7.5,
            MixPart.REVERB to -14.0,
        )

        private val DRY_PARTS = listOf(MixPart.VOCALS, MixPart.INSTRUMENTS, MixPart.DRUMS)
        private val DRUM_NAMES = setOf("Kick", "Snare", "Cymbals", "Percussion")
        private val VOCAL_NAMES = setOf("Lead vocal", "Backing vocals")
        private const val HIGHPASS_HZ = 200.0
        private const val DECAY_SECONDS = 1.2

        /** [stems] are the channels of a band, among them a singer, an instrument and a drum. */
        fun create(stems: List<StemMixSource.Stem>, sampleRate: Int = 48_000): PartMix {
            val frames = stems.minOf { it.samples.size }
            val dry = MixPart.values().filter { it != MixPart.REVERB }.associateWith { FloatArray(frames * 2) }
            for (stem in stems) {
                val bus = dry.getValue(partOf(stem.name))
                val gain = decibelsToLinear(stem.balancedLevelDb)
                val left = stem.leftWeight * gain
                val right = stem.rightWeight * gain
                for (frame in 0 until frames) {
                    bus[frame * 2] += (stem.samples[frame] * left).toFloat()
                    bus[frame * 2 + 1] += (stem.right[frame] * right).toFloat()
                }
            }

            val busGain = dry.mapValues { (part, bus) ->
                decibelsToLinear(TARGET_LU.getValue(part) - ProgrammeLoudness.lkfs(bus, sampleRate))
            }
            val wet = dry.mapValues { (_, bus) -> reverbBus(bus, frames, sampleRate) }

            val reverbToDryLu = TARGET_LU.getValue(MixPart.REVERB) - ProgrammeLoudness.lkfs(sum(dry, busGain), sampleRate)
            return PartMix(stems.map { it.name }, dry, wet, busGain, reverbToDryLu)
        }

        private fun sum(buses: Map<MixPart, FloatArray>, gains: Map<MixPart, Double>): FloatArray {
            val out = FloatArray(buses.values.first().size)
            for ((part, linear) in gains) {
                val bus = buses.getValue(part)
                val gain = linear.toFloat()
                for (i in out.indices) out[i] += bus[i] * gain
            }
            return out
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
