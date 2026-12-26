package com.upmixtrainer.training

import com.upmixtrainer.dsp.EffectChain
import com.upmixtrainer.dsp.GainEffect
import com.upmixtrainer.dsp.LevelCompensation
import com.upmixtrainer.media.BuiltInSignalProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import kotlin.math.min

/**
 * Every answer has to be there at one ordinary volume. Turning the speakers up
 * for a quiet step moves the listener's reference for all the others. Judged by
 * [Hearing].
 */
class OneVolumeTest {

    /** Exercises whose steps get quieter, or deeper than small speakers play. */
    private val ids = listOf(
        "attr-noisy", "attr-hum", "live-room-modes", "live-stage-wash", "cat02-highpass",
        "cat01-lowpass", "cat03-band-id", "dyn-distortion", "attr-reverberant",
    )

    @Test
    fun `every step can be heard without turning the volume up`() {
        val provider = BuiltInSignalProvider()
        val materials = BuiltInSignalProvider.SIGNALS.associate {
            it.externalId to runBlocking { provider.load(it, REFERENCE_SAMPLE_RATE) }
        }
        class Case(val exercise: Exercise, val track: String, val start: Int)
        // The app starts at any of the passages that suit the exercise: the outer two and the middle one stand for them.
        val work = ids.map { CategoryRegistry.exercise(it) }.flatMap { exercise ->
            MaterialChoice.builtInFor(exercise.id)!!.flatMap { track ->
                val starts = materials.getValue(track).analysis!!.bestStarts(exercise.materialPreference).sorted()
                listOf(starts.first(), starts[starts.size / 2], starts.last()).distinct().map { Case(exercise, track, it) }
            }
        }
        val found = work.parallelStream().map { case ->
            val material = materials.getValue(case.track)
            val dry = FloatArray(FRAMES * 2)
            val loop = synchronized(material) {
                val whole = FloatArray(material.loop.loopFrames * 2)
                material.loop.seek(0)
                material.loop.read(whole, whole.size / 2)
                material.loop.seek(case.start)
                material.loop.read(dry, FRAMES)
                whole
            }
            inaudibleSteps(case.exercise, case.track, dry, loop)
        }.collect(Collectors.toList()).flatten()

        assertTrue("Not audible at one volume:\n" + found.joinToString("\n"), found.isEmpty())
    }

    private fun inaudibleSteps(exercise: Exercise, track: String, dry: FloatArray, loop: FloatArray): List<String> {
        val reference = Hearing.analyse(dry)
        val rendered = HashMap<Pair<Double, Double?>, Hearing.Sound>()
        fun sound(value: Double, level: LevelDefinition) = rendered.getOrPut(value to level.parameter) {
            val wet = dry.copyOf()
            fun plain() = exercise.createEffect(value, level, exercise.levelCompensationAvailable)
            // As the session plays it: as loud as the untouched recording.
            val effect = EffectChain(listOf(plain(), GainEffect(LevelCompensation.matchingGainDb(plain(), loop, REFERENCE_SAMPLE_RATE))))
            effect.prepare(REFERENCE_SAMPLE_RATE)
            effect.process(wet, FRAMES)
            Hearing.analyse(wet)
        }
        // Clipping touches only the peaks, so the few loudest moments count.
        val share = if (exercise is DistortionExercise) 0.98 else 0.9

        return exercise.levels.flatMap { level ->
            val steps = if (exercise.taskTypeFor(level) == TaskType.DISCRIMINATE) {
                listOf(null to exercise.intervalValue(level))
            } else {
                val options = level.optionValues.sortedWith(compareBy({ it < 0 }, { it }))
                options.map { null to it } + options.zipWithNext()
            }
            steps.mapNotNull { (from, to) ->
                val a = if (from == null) reference else sound(from, level)
                val b = sound(to, level)
                val full = Hearing.changeDb(a.full, b.full, share)
                val small = Hearing.changeDb(a.small, b.small, share)
                if (min(full, small) >= Hearing.AUDIBLE_DB) null
                else "${exercise.id} level ${level.level} on $track, ${from ?: "untouched"} to $to: " +
                    "%.1f dB, small speakers %.1f dB".format(full, small)
            }
        }
    }

    private companion object {
        const val FRAMES = 8 * REFERENCE_SAMPLE_RATE
    }
}
