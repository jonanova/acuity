package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs a mix balance trial the way the app does.
 *
 * Written after committing a mix threw "Not a match question" and ended the
 * session. The unit tests all passed at the time, because none of them put the
 * pieces together in the order the app does: ask for a question, then answer
 * it with a value rather than a choice.
 */
class MixBalanceSessionTest {

    private val sampleRate = 48_000
    private val tracks = (1..8).map { MaterialReference("p", "track-$it", "Track $it") }

    private fun material(reference: MaterialReference) = ProgramMaterial(
        metadata = MaterialMetadata(
            id = reference.externalId,
            title = Words.same(reference.title),
            source = "test",
            licence = "test",
            kind = MaterialKind.USER_IMPORT,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 2000,
            sampleRate = sampleRate,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(sampleRate * 2), sampleRate),
    )

    private suspend fun load(reference: MaterialReference): ProgramMaterial = material(reference)

    @Test
    fun `a mix trial can be asked and answered`() = runBlocking {
        val controller = TrainingSessionController(
            exercise = MixBalanceExercise(),
            pool = MaterialPool(tracks, kotlin.random.Random(5)),
            config = SessionConfig(questionCount = 10),
        )

        var answered = 0
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            assertEquals(TaskType.MATCH, presentation.question.taskType)

            // A perfectly balanced mix: every fader where it belongs.
            val result = controller.answerMatch(value = 0.0, responseTimeMs = 4000)
            assertTrue("a balanced mix should be marked correct", result.answered.isCorrect)
            answered += 1
        }

        assertEquals(10, answered)
    }

    @Test
    fun `leaving a channel badly out is marked wrong`() = runBlocking {
        val controller = TrainingSessionController(
            exercise = MixBalanceExercise(),
            pool = MaterialPool(tracks, kotlin.random.Random(9)),
            config = SessionConfig(questionCount = 10),
        )

        controller.nextQuestion(::load)
        val result = controller.answerMatch(value = 9.0, responseTimeMs = 4000)

        assertFalse("a mix 9 dB out should not pass", result.answered.isCorrect)
    }

    @Test
    fun `a mix that is right but louder everywhere scores as right`() {
        // The property that makes this exercise about mixing rather than about
        // matching a number. A mix moved bodily up or down is the same mix;
        // only the relationships between channels are the engineer's work, and
        // the master fader takes care of the rest.
        val exercise = MixBalanceExercise()
        val setup = exercise.buildSetup(exercise.levels.first(), kotlin.random.Random(3), sampleRate)
        val channels = setup.channelNames.size

        val balanced = List(channels) { 0.0 }
        assertEquals(0.0, setup.worstErrorDb(balanced), 1e-9)

        for (shift in listOf(-8.0, -3.0, 4.5, 11.0)) {
            val shifted = List(channels) { shift }
            assertEquals(
                "a mix offset by $shift dB is still balanced",
                0.0,
                setup.worstErrorDb(shifted),
                1e-9,
            )
        }
    }

    @Test
    fun `error is measured against the anchor channel`() {
        val exercise = MixBalanceExercise()
        val setup = exercise.buildSetup(exercise.levels.first(), kotlin.random.Random(3), sampleRate)
        val channels = setup.channelNames.size

        assertTrue("nothing was knocked out of balance", setup.misplacedChannels.isNotEmpty())
        assertTrue("the anchor is not a real channel", setup.anchorChannel in 0 until channels)

        // One non-anchor channel 6 dB out of place.
        val victim = (0 until channels).first { it != setup.anchorChannel }
        val oneWrong = MutableList(channels) { 0.0 }.also { it[victim] = -6.0 }

        // Averaged over the channels that are not the anchor, since the anchor
        // is zero by definition.
        assertEquals(6.0, setup.worstErrorDb(oneWrong), 1e-9)
        assertEquals(victim, setup.worstChannel(oneWrong))

        val deviations = setup.relativeToAnchor(oneWrong)
        assertEquals(-6.0, deviations[victim], 1e-9)
        assertEquals(0.0, deviations[setup.anchorChannel], 1e-9)
    }

    @Test
    fun `moving the anchor moves everything else relative to it`() {
        // Pushing the anchor up is the same fault as pulling everything else
        // down, and the scoring has to say so.
        val exercise = MixBalanceExercise()
        val setup = exercise.buildSetup(exercise.levels.first(), kotlin.random.Random(8), sampleRate)
        val channels = setup.channelNames.size

        val anchorHot = MutableList(channels) { 0.0 }.also { it[setup.anchorChannel] = 6.0 }
        val deviations = setup.relativeToAnchor(anchorHot)

        for (i in 0 until channels) {
            val expected = if (i == setup.anchorChannel) 0.0 else -6.0
            assertEquals("channel $i", expected, deviations[i], 1e-9)
        }
    }

    @Test
    fun `an anchor that is out alone is named, and nothing else is blamed`() {
        for (level in listOf(balance.levels.first(), balance.levels.last())) {
            val setup = balance.buildSetup(level, kotlin.random.Random(3), sampleRate)
            for (error in listOf(-setup.toleranceDb - 1, setup.toleranceDb + 1)) {
                val offsets = onTheirMarks(setup)
                offsets[setup.anchorChannel] += error

                assertEquals(setup.anchorChannel, setup.worstChannel(offsets))
                val shown = setup.deviationsDb(offsets)
                for (i in shown.indices) {
                    val expected = if (i == setup.anchorChannel) error else 0.0
                    assertEquals("level ${level.level}, ${setup.channelNames[i]}", expected, shown[i], 1e-9)
                }
                // What counts as right is another matter, and stays as it was.
                assertEquals(setup.toleranceDb + 1, setup.worstErrorDb(offsets), 1e-9)
            }
        }
    }

    @Test
    fun `with the anchor and others out, each shows its own error`() {
        val setup = balance.buildSetup(balance.levels[1], kotlin.random.Random(3), sampleRate)
        val other = setup.channelNames.indices.first { it != setup.anchorChannel }
        val offsets = onTheirMarks(setup)
        offsets[setup.anchorChannel] -= 8.0
        offsets[other] -= 10.0

        assertEquals(other, setup.worstChannel(offsets))
        val shown = setup.deviationsDb(offsets)
        for (i in shown.indices) assertEquals(offsets[i] - setup.globalTrimDb, shown[i], 1e-9)
    }

    @Test
    fun `an anchor on its mark is not blamed for the others`() {
        // The listener has pushed up all the others by the same amount.
        val setup = balance.buildSetup(balance.levels.first(), kotlin.random.Random(3), sampleRate)
        val offsets = onTheirMarks(setup)
        for (i in offsets.indices) if (i != setup.anchorChannel) offsets[i] += 6.0

        assertEquals(setup.relativeToAnchor(offsets), setup.deviationsDb(offsets))
        assertTrue(setup.worstChannel(offsets) != setup.anchorChannel)
    }

    @Test
    fun `the figures never disagree with the verdict`() {
        val random = kotlin.random.Random(7)
        for (level in listOf(balance.levels.first(), balance.levels.last())) {
            val setup = balance.buildSetup(level, random, sampleRate)
            repeat(20_000) {
                val spread = random.nextDouble() * 4 * setup.toleranceDb
                val offsets = setup.channelNames.map { setup.globalTrimDb + (random.nextDouble() - 0.5) * spread }
                val shown = setup.deviationsDb(offsets)
                val right = setup.worstErrorDb(offsets) <= setup.toleranceDb
                assertEquals("$offsets", right, shown.all { kotlin.math.abs(it) <= setup.toleranceDb })
                assertEquals("$offsets", shown.maxOf { kotlin.math.abs(it) },
                    kotlin.math.abs(shown[setup.worstChannel(offsets)]), 0.0)
            }
        }
    }

    private val balance = MixBalanceExercise()

    private fun onTheirMarks(setup: MixSetup) = MutableList(setup.channelNames.size) { setup.globalTrimDb }

    @Test
    fun `the reference puts every fader back`() {
        val exercise = MixBalanceExercise()
        val setup = exercise.buildSetup(
            exercise.levels.last(),
            kotlin.random.Random(11),
            sampleRate,
        )

        setup.applyReference()
        // The reference is the balanced mix at this question's overall level,
        // so every offset lands on the global trim rather than on zero.
        for (index in setup.channelNames.indices) {
            assertEquals(
                "${setup.channelNames[index]} is not at the reference position",
                setup.globalTrimDb,
                setup.source.offsetDb(index),
                1e-9,
            )
        }
        assertEquals(
            "the reference should score as perfectly balanced",
            0.0,
            setup.worstErrorDb(setup.currentOffsetsDb()),
            1e-9,
        )

        // And switching back restores exactly what the listener had.
        val listener = List(setup.channelNames.size) { it * -1.5 }
        setup.applyListenerMix(listener)
        for (index in setup.channelNames.indices) {
            assertEquals(listener[index], setup.source.offsetDb(index), 1e-9)
        }
    }
}


