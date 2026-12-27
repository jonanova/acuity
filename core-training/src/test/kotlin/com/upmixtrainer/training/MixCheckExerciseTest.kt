package com.upmixtrainer.training

import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.dsp.PartMix
import com.upmixtrainer.dsp.ProgrammeLoudness
import com.upmixtrainer.media.BandPassage
import com.upmixtrainer.media.BandRecording
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MixCheckExerciseTest {
    private val exercise = MixCheckExercise()
    private fun question(level: LevelDefinition, random: Random = Random(3)) =
        exercise.nextQuestion(0, level, TaskType.IDENTIFY, true, random)
    private fun comparison(level: LevelDefinition) =
        exercise.renderComparison(question(level), level, 48_000, Random(4))!!
    private fun samples(loop: LoopBuffer) = FloatArray(loop.loopFrames * 2).also { loop.seek(0); loop.read(it, loop.loopFrames) }

    @Test fun `the ladder matches the design`() {
        val levels = exercise.levels
        assertEquals(listOf("One part too loud", "Too loud or too quiet", "Moderate faults", "Small faults",
            "Fine faults", "No reference", "No reference, small faults"), levels.map { it.name.en })
        assertEquals(listOf(4, 8, 8, 8, 8, 8, 8), levels.map { it.optionValues.size })
        assertEquals(listOf(9.0, 9.0, 7.0, 5.0, 3.5, 7.0, 5.0), levels.map { exercise.faultDb(MixPart.DRUMS, it) })
        assertEquals(listOf(12.0, 12.0, 10.0, 9.0, 7.0, 10.0, 9.0), levels.map { exercise.faultDb(MixPart.REVERB, it) })
        assertEquals(listOf(false, false, false, false, false, true, true), levels.map { exercise.hidesReference(it) })
    }

    @Test fun `options read as plain words`() = assertEquals(
        listOf("Vocals too loud", "Vocals too quiet", "Instruments too loud", "Instruments too quiet",
            "Drums too loud", "Drums too quiet", "Too much reverb", "Too little reverb"),
        exercise.levels[1].optionValues.map { exercise.formatValue(it).en },
    )

    @Test fun `each option is a different mix at the same loudness`() {
        val level = exercise.levels[4]
        val comparison = comparison(level)
        val all = listOf(samples(comparison.reference.loop)) + level.optionValues.map { samples(comparison.version(it)) }
        for (audio in all) assertEquals(-20.0, ProgrammeLoudness.lkfs(audio), 0.2)
        for (a in all.indices) for (b in 0 until a) assertFalse("$a equals $b", all[a].contentEquals(all[b]))
    }

    /**
     * All mixes play equally loud, so raising one part lowers every other one:
     * with the vocals 9 dB up, "drums too quiet" is just as true.
     */
    @Test fun `only one of the answers offered is true of the mix`() {
        val wrong = mutableListOf<String>()
        for (passage in BandPassage.values()) {
            val mix = PartMix.create(BandRecording.load(passage))
            val balanced = MixPart.values().associateWith { mix.relativeLu(it) }
            for (level in listOf(exercise.levels[1], exercise.levels[4])) {
                val moved = level.optionValues.associateWith { code ->
                    val fault = MixFault.of(code)
                    val offsets = mapOf(fault.part to exercise.faultDb(fault.part, level) * if (fault.tooMuch) 1.0 else -1.0)
                    MixPart.values().associateWith { mix.relativeLu(it, offsets) - balanced.getValue(it) }
                }
                val asked = (0 until 60).map { question(level, Random(it)) }.distinctBy { it.correctValue }
                assertEquals(8, asked.size)
                for (question in asked) {
                    val changes = moved.getValue(question.correctValue!!)
                    val fitting = question.options.filter { option ->
                        val claim = MixFault.of(option.value)
                        changes.getValue(claim.part) * (if (claim.tooMuch) 1 else -1) >= Hearing.AUDIBLE_DB
                    }
                    if (fitting.map { it.value } != listOf(question.correctValue)) {
                        wrong += "$passage, level ${level.level}, ${question.correctOption.label}: all of ${fitting.map { it.label }} fit, " +
                            changes.entries.joinToString { (part, db) -> "${part.label} %+.1f dB".format(db) }
                    }
                }
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun `hearing an answer again plays the same audio`() {
        val comparison = comparison(exercise.levels[0])
        assertSame(comparison.version(1.0), comparison.version(1.0))
    }

    @Test fun `a hidden reference can only be heard after answering`() {
        val hidden = comparison(exercise.levels[5])
        assertFalse(hidden.canHear(ComparisonPath.A, answered = false))
        assertTrue(hidden.canHear(ComparisonPath.A, answered = true))
        assertTrue(hidden.canHear(ComparisonPath.B, answered = false))
        assertTrue(comparison(exercise.levels[0]).canHear(ComparisonPath.A, answered = false))
    }

    @Test fun `the target comes from the random source and reaches every option`() {
        val level = exercise.levels[1]
        val targets = (0 until 400).map { question(level, Random(it)).correctValue }
        assertEquals(targets, (0 until 400).map { question(level, Random(it)).correctValue })
        for (value in level.optionValues) assertTrue("$value never chosen", value in targets)
    }

    @Test fun `two threads asking for one option render it once`() {
        val renders = java.util.concurrent.atomic.AtomicInteger()
        val base = comparison(exercise.levels[0])
        val shared = RenderedComparison(base.reference, false) { renders.incrementAndGet(); Thread.sleep(50); base.version(1.0) }
        val pool = java.util.concurrent.Executors.newFixedThreadPool(8)
        val results = (1..8).map { pool.submit<LoopBuffer> { shared.version(1.0) } }.map { it.get() }
        pool.shutdown()
        assertEquals(1, renders.get())
        assertTrue(results.all { it === results[0] })
    }
}
