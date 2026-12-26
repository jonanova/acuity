package com.upmixtrainer.training

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.PinkNoise
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * The listener is told to sweep until the ringing stops, so it has to stop.
 *
 * The system is already ringing when the notch arrives, as it is on stage. A
 * notch that is in place from the start proves nothing about that.
 */
class NotchStopsTheRingingTest {

    private val sampleRate = 48_000
    private val exercise = FeedbackNotchExercise()
    private val seconds = 3

    /**
     * Level around [hz] over the last second of [buffer].
     *
     * The strip is one percent wide. A ring is that narrow, and on the upper
     * levels it is lost among the programme in anything wider.
     */
    private fun levelAt(hz: Double, buffer: FloatArray): Double {
        val start = buffer.size / 2 - sampleRate
        var power = 0.0
        // Over one second, whole hertz are independent of each other.
        for (bin in floor(hz * 0.995).toInt()..ceil(hz * 1.005).toInt()) {
            val step = 2.0 * PI * bin / sampleRate
            var real = 0.0
            var imaginary = 0.0
            for (frame in 0 until sampleRate) {
                real += buffer[(start + frame) * 2] * cos(step * frame)
                imaginary += buffer[(start + frame) * 2] * sin(step * frame)
            }
            power += (real * real + imaginary * imaginary) * 2.0 / sampleRate / sampleRate
        }
        return 10.0 * log10(power)
    }

    private fun questionAt(level: LevelDefinition, target: Double): Question =
        exercise.nextQuestion(0, level, TaskType.MATCH, true, Random(1)).copy(matchTarget = target)

    /** Lets the system ring at [target] and holds the notch at each of [stops] in turn. */
    private fun levelsWithNotchAt(level: LevelDefinition, target: Double, stops: List<Double>): List<Double> {
        val system = exercise.createSweepableSystem(level, questionAt(level, target))
        system.chain.prepare(sampleRate)
        return stops.map { hz ->
            system.notchFrequencyHz = hz
            val heard = programme()
            system.chain.process(heard, heard.size / 2)
            levelAt(target, heard)
        }
    }

    /** The same every time, so that only the notch makes a difference. */
    private fun programme(): FloatArray =
        PinkNoise.stereoBuffer(sampleRate * seconds)
            .also { Loudness.normaliseInPlace(it) }

    @Test
    fun `turning the notch onto the ringing stops it, and turning it away brings it back`() {
        val faults = mutableListOf<String>()
        for (level in exercise.levels) for (target in listOf(250.0, 1000.0, 4000.0)) {
            val away = if (target < 1000.0) 5000.0 else 200.0
            val (_, on, after) = levelsWithNotchAt(level, target, listOf(away, target, away))
            // A ring swells and dips by itself, so it is compared with the
            // same moment of a system whose notch nobody touched.
            val (_, during, later) = levelsWithNotchAt(level, target, listOf(away, away, away))
            val programme = levelAt(target, programme())

            val place = "level ${level.level} at $target Hz"
            if (on > during - 6.0) faults += "$place went from $during dB to $on dB"
            if (on > programme) faults += "$place still rings at $on dB, over a programme of $programme dB"
            if (after < later - 3.0) faults += "$place came back at $after dB instead of $later dB"
        }
        assertTrue(faults.joinToString("\n"), faults.isEmpty())
    }

    @Test
    fun `every question rings at first, also where the notch happens to stand`() {
        val faults = mutableListOf<String>()
        for (level in exercise.levels) {
            // The notch waits in the middle of the range, which can be the answer.
            val question = questionAt(level, target = 1000.0)
            val system = exercise.createSweepableSystem(level, question)
            check(abs(system.notchFrequencyHz - 1000.0) < 10.0)

            val (untouched, alone) = listOf(system.chain, exercise.createRingAt(1000.0, level)).map { effect ->
                effect.prepare(sampleRate)
                val heard = programme()
                effect.process(heard, heard.size / 2)
                levelAt(1000.0, heard)
            }
            if (abs(untouched - alone) > 0.1) faults += "level ${level.level}: $untouched dB instead of $alone dB"
        }
        assertTrue(faults.joinToString("\n"), faults.isEmpty())
    }

    @Test
    fun `a notch that would be marked wrong leaves it ringing`() {
        val faults = mutableListOf<String>()
        val target = 1000.0
        for (level in exercise.levels) {
            val tolerance = questionAt(level, target).matchTolerance
            val (_, untouched) = levelsWithNotchAt(level, target, listOf(200.0, 200.0))
            for (side in listOf(-1, 1)) {
                val wrong = target * 2.0.pow(side * (tolerance + 0.5) / 3.0)
                val (_, heard) = levelsWithNotchAt(level, target, listOf(200.0, wrong))
                if (heard < untouched - 3.0) {
                    faults += "level ${level.level}: a notch at $wrong Hz took it from $untouched dB to $heard dB"
                }
            }
        }
        assertTrue(faults.joinToString("\n"), faults.isEmpty())
    }
}
