package com.upmixtrainer.training

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.dsp.linearToDecibels
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Every option the listener can be asked to identify must actually change the
 * sound.
 *
 * An option that leaves the signal untouched makes the exercise unanswerable:
 * the listener switches between A and B, hears nothing, and cannot tell "no
 * processing was applied" from "I cannot hear it yet". It also reads as a bug
 * in the app rather than as a hard question.
 */
class AudibleDifferenceTest {

    private val sampleRate = REFERENCE_SAMPLE_RATE
    private val frames = 16_384

    /**
     * Level of the difference signal between processed and unprocessed audio,
     * relative to the programme level.
     *
     * Returns -200 dB for an effect that changes nothing at all.
     */
    private fun differenceLevelDb(exercise: Exercise, value: Double, level: LevelDefinition): Double {
        val reference = PinkNoise.stereoBuffer(frames, leftSeed = 12, rightSeed = 13)
        Loudness.normaliseInPlace(reference)

        val processed = reference.copyOf()
        val effect = exercise.createEffect(value, level, compensateLevel = false)
        effect.prepare(sampleRate)
        effect.process(processed, frames)

        var sum = 0.0
        for (i in reference.indices) {
            val d = (processed[i] - reference[i]).toDouble()
            sum += d * d
        }
        val differenceRms = sqrt(sum / reference.size)
        return linearToDecibels(differenceRms) - Loudness.rmsDbfs(reference, frames)
    }

    @Test
    fun `no option in any category leaves the signal unchanged`() {
        val offenders = mutableListOf<String>()

        for (exercise in CategoryRegistry.availableExercises) {
            // Exercises that render both versions themselves are checked
            // separately: there is no effect to measure.
            if (exercise.suppliesOwnComparison) continue
            for (level in exercise.levels) {
                for (value in level.optionValues) {
                    val difference = differenceLevelDb(exercise, value, level)
                    // -60 dB relative to programme is far below audibility, so
                    // anything at or under it is effectively a bypass.
                    if (difference < -60.0) {
                        offenders += "${exercise.id} level ${level.level} " +
                            "option ${exercise.formatValue(value)} " +
                            "(difference ${"%.1f".format(difference)} dB)"
                    }
                }
            }
        }

        if (offenders.isNotEmpty()) {
            throw AssertionError(
                "These answer options produce no audible change, so the listener " +
                    "has nothing to hear:\n" + offenders.joinToString("\n"),
            )
        }
    }

    @Test
    fun `exercises that render both versions produce a real difference`() {
        // Measured as the difference signal, not as a change in overall level.
        // Pulling the cymbals down 18 dB barely moves the mix RMS, which is
        // realistic and exactly why total level is the wrong yardstick: what
        // matters is whether that channel is audibly absent.
        val exercise = MixBalanceExercise()
        for (level in exercise.levels) {
            val setup = exercise.buildSetup(level, kotlin.random.Random(level.level), sampleRate)
            val window = 16_384

            fun render(): FloatArray {
                val out = FloatArray(window * 2)
                setup.source.seek(0)
                setup.source.read(out, window)
                return out
            }

            val asFound = render()
            setup.applyReference()
            val balanced = render()

            var sum = 0.0
            for (i in balanced.indices) {
                val d = (balanced[i] - asFound[i]).toDouble()
                sum += d * d
            }
            val differenceDb = linearToDecibels(sqrt(sum / balanced.size)) -
                Loudness.rmsDbfs(balanced, window)

            assertTrue(
                "level ${level.level}: balancing " +
                    setup.misplacedChannels.joinToString { setup.channelNames[it].en } +
                    " changed the mix by only ${"%.1f".format(differenceDb)} dB relative",
                differenceDb > -35.0,
            )
        }
    }
}


