package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Ring-out is a match task: the listener sweeps a notch until the ringing
 * stops, as they would at a console, rather than picking a number off a list.
 */
class NotchMatchTest {

    private val exercise = FeedbackNotchExercise()
    private val tracks = listOf(MaterialReference("p", "t", "Track"))

    private fun material(reference: MaterialReference) = ProgramMaterial(
        metadata = MaterialMetadata(
            id = reference.externalId,
            title = Words.same(reference.title),
            source = "test",
            licence = "test",
            kind = MaterialKind.FULL_BAND,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 4000,
            sampleRate = 48_000,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(48_000 * 2), 48_000),
    )

    private fun controller() = TrainingSessionController(
        exercise = exercise,
        pool = MaterialPool(tracks, Random(4)),
        config = SessionConfig(questionCount = 10),
    )

    @Test
    fun `ring-out is a match task at every level`() {
        for (level in exercise.levels) {
            assertEquals(TaskType.MATCH, exercise.taskTypeFor(level))
        }
    }

    @Test
    fun `a match question carries a target and a sweep range`() {
        for (level in exercise.levels) {
            val question = exercise.nextQuestion(
                index = 0,
                level = level,
                taskType = TaskType.MATCH,
                compensateLevel = false,
                random = Random(level.level),
            )
            assertTrue("level ${level.level} is not a match", question.isMatch)
            assertNotNull("no target", question.matchTarget)
            assertNotNull("no range", question.matchRange)
            assertTrue("no options should be offered", question.options.isEmpty())
            assertTrue(
                "the target must lie inside the sweep range",
                question.matchTarget!! in question.matchRange!!,
            )
            assertTrue("tolerance must be usable", question.matchTolerance > 0.0)
        }
    }

    @Test
    fun `landing on the ring counts as correct`() = runBlocking {
        val controller = controller()
        val presentation = controller.nextQuestion { material(it) }!!
        val target = presentation.question.matchTarget!!

        val result = controller.answerMatch(target, 4000)
        assertTrue("an exact notch should be correct", result.answered.isCorrect)
        assertEquals(0.0, result.errorInUnit, 1e-9)
    }

    @Test
    fun `landing within tolerance counts as correct`() = runBlocking {
        // A notch a third of an octave out still kills the feedback on a real
        // console, so the exercise should not demand more precision than the
        // task does.
        val controller = controller()
        val presentation = controller.nextQuestion { material(it) }!!
        val target = presentation.question.matchTarget!!
        val tolerance = presentation.question.matchTolerance

        // One third-octave step away.
        val nearby = target * Math.pow(2.0, 1.0 / 3.0)
        val result = controller.answerMatch(nearby, 4000)

        assertTrue(
            "error ${result.errorInUnit} should be within tolerance $tolerance",
            result.errorInUnit <= tolerance + 1e-9,
        )
        assertTrue(result.answered.isCorrect)
    }

    @Test
    fun `a notch in the wrong place is wrong`() = runBlocking {
        val controller = controller()
        val presentation = controller.nextQuestion { material(it) }!!
        val question = presentation.question
        val target = question.matchTarget!!
        val range = question.matchRange!!

        // Pick the furthest point in the sweep from the target, so the test
        // cannot accidentally choose a frequency next door to it.
        val wrong = if (
            abs(ThirdOctave.stepsBetween(target, range.start)) >
            abs(ThirdOctave.stepsBetween(target, range.endInclusive))
        ) {
            range.start
        } else {
            range.endInclusive
        }

        val result = controller.answerMatch(wrong, 4000)
        assertTrue(
            "notching ${exercise.formatValue(wrong)} against a ring at " +
                "${exercise.formatValue(target)} should fail",
            !result.answered.isCorrect,
        )
        assertTrue(result.errorInUnit > question.matchTolerance)
    }

    @Test
    fun `match answers still move the ladder`() = runBlocking {
        val controller = controller()
        var promoted = false
        repeat(6) {
            val presentation = controller.nextQuestion { material(it) } ?: return@repeat
            val result = controller.answerMatch(presentation.question.matchTarget!!, 3000)
            if (result.levelChange?.isPromotion == true) promoted = true
        }
        assertTrue("three correct in a row should promote", promoted)
    }

    @Test
    fun `match answers are recorded in the statistics`() = runBlocking {
        val controller = controller()
        repeat(10) {
            val presentation = controller.nextQuestion { material(it) } ?: return@repeat
            controller.answerMatch(presentation.question.matchTarget!!, 2500)
        }
        val statistics = TrainingStatistics().recordAll(controller.summaries())
        val category = statistics.forCategory(exercise.id)
        assertNotNull(category)
        assertEquals(10, category!!.questions)
        assertEquals(10, category.correct)
    }

    @Test
    fun `the live effect keeps the fault and applies the listener's notch`() {
        // Sweeping has to change what you hear, or the exercise is just a
        // multiple choice with extra steps.
        val level = exercise.levels.first()
        val question = exercise.nextQuestion(0, level, TaskType.MATCH, false, Random(1))

        val onTarget = exercise.createMatchEffect(
            question.matchTarget!!, level, question, compensateLevel = false,
        )
        val elsewhere = exercise.createMatchEffect(
            question.matchTarget!! * 4, level, question, compensateLevel = false,
        )

        for (effect in listOf(onTarget, elsewhere)) {
            effect.prepare(REFERENCE_SAMPLE_RATE)
            val block = FloatArray(1024 * 2) { 0.05f }
            effect.process(block, 1024)
            assertTrue(block.all { it.isFinite() })
        }
        assertTrue("the two settings should differ", onTarget.name != elsewhere.name)
    }

    @Test
    fun `early levels howl and later levels only ring`() {
        // Both cases happen in real rooms. The obvious one comes first.
        val first = exercise.levels.first().parameter!!
        val last = exercise.levels.last().parameter!!
        assertTrue("level 1 should be past unity gain, was $first", first > 0.0)
        assertTrue("the hardest level should only ring, was $last", last < 0.0)
    }

    @Test
    fun `ring-out stays timed`() {
        for (level in exercise.levels) {
            val limit = exercise.timeLimitSecondsFor(level)
            assertNotNull(limit)
            assertTrue("a sweep needs more than a moment", limit!! >= 20)
        }
    }

    @Test
    fun `only the categories that need a control are match tasks`() {
        // Match is the right shape where the answer is an adjustment rather
        // than a choice: sweeping a notch, or setting a fader.
        val expected = setOf("live-feedback-notch", "live-mix-balance")
        for (other in CategoryRegistry.availableExercises) {
            val usesMatch = other.levels.any { other.taskTypeFor(it) == TaskType.MATCH }
            if (other.id in expected) continue
            assertTrue("${other.id} became a match task", !usesMatch)
        }
    }
}


