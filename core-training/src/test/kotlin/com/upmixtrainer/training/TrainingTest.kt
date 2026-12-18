package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LevelLadderTest {

    private val levels = (1..8).map { LevelDefinition(it, listOf(1.0, 2.0, 3.0)) }

    @Test
    fun `three consecutive correct answers promote once`() {
        val ladder = LevelLadder(levels)
        assertNull(ladder.record(true))
        assertNull(ladder.record(true))
        val change = ladder.record(true)
        assertNotNull(change)
        assertEquals(1, change!!.from)
        assertEquals(2, change.to)
        assertTrue(change.isPromotion)
    }

    @Test
    fun `two consecutive wrong answers demote once`() {
        val ladder = LevelLadder(levels, startLevel = 4)
        assertNull(ladder.record(false))
        val change = ladder.record(false)
        assertNotNull(change)
        assertEquals(4, change!!.from)
        assertEquals(3, change.to)
        assertFalse(change.isPromotion)
    }

    @Test
    fun `a wrong answer resets the correct streak`() {
        val ladder = LevelLadder(levels)
        ladder.record(true)
        ladder.record(true)
        ladder.record(false)
        ladder.record(true)
        ladder.record(true)
        assertEquals("should not have promoted yet", 1, ladder.currentLevel)
        assertNotNull(ladder.record(true))
        assertEquals(2, ladder.currentLevel)
    }

    @Test
    fun `ladder is clamped to the available levels`() {
        val ladder = LevelLadder(levels, startLevel = 8)
        repeat(30) { ladder.record(true) }
        assertEquals(8, ladder.currentLevel)

        val low = LevelLadder(levels, startLevel = 1)
        repeat(30) { low.record(false) }
        assertEquals(1, low.currentLevel)
    }

    @Test
    fun `highest level reached is remembered after a demotion`() {
        val ladder = LevelLadder(levels)
        repeat(6) { ladder.record(true) }
        assertEquals(3, ladder.currentLevel)
        repeat(2) { ladder.record(false) }
        assertEquals(2, ladder.currentLevel)
        assertEquals(3, ladder.highestLevelReached)
    }

    @Test
    fun `custom rules are honoured`() {
        val ladder = LevelLadder(levels, AdaptiveRule(correctToAdvance = 1, wrongToRegress = 1), startLevel = 4)
        assertEquals(5, ladder.record(true)?.to)
        assertEquals(4, ladder.record(false)?.to)
    }
}

class SessionEngineTest {

    private val exercise = LowpassIdExercise()

    @Test
    fun `a test session runs for exactly the configured number of questions`() {
        val engine = SessionEngine(exercise, SessionConfig(questionCount = 10), Random(42))
        var asked = 0
        while (true) {
            val question = engine.nextQuestion() ?: break
            engine.answer(question.correctIndex, responseTimeMs = 1000)
            asked += 1
        }
        assertEquals(10, asked)
        assertTrue(engine.isComplete)
        assertEquals(10, engine.summary().questionCount)
    }

    @Test
    fun `answering everything correctly climbs the ladder`() {
        val engine = SessionEngine(exercise, SessionConfig(questionCount = 20), Random(7))
        while (true) {
            val question = engine.nextQuestion() ?: break
            engine.answer(question.correctIndex, 500)
        }
        val summary = engine.summary()
        assertEquals(1.0, summary.accuracy, 1e-9)
        // 20 correct answers at 3-up is 6 promotions from level 1.
        assertEquals(7, summary.endLevel)
    }

    @Test
    fun `answering everything wrongly falls back to the first level`() {
        val engine = SessionEngine(exercise, SessionConfig(questionCount = 20, startLevel = 5), Random(7))
        while (true) {
            val question = engine.nextQuestion() ?: break
            val wrong = (question.correctIndex + 1) % question.options.size
            engine.answer(wrong, 500)
        }
        val summary = engine.summary()
        assertEquals(0.0, summary.accuracy, 1e-9)
        assertEquals(1, summary.endLevel)
    }

    @Test
    fun `explore mode never moves the ladder and never ends`() {
        val engine = SessionEngine(
            exercise,
            SessionConfig(questionCount = 10, mode = TrainingMode.EXPLORE),
            Random(1),
        )
        repeat(25) {
            val question = engine.nextQuestion()
            assertNotNull("explore mode should keep producing questions", question)
            val result = engine.answer(question!!.correctIndex, 100)
            assertNull(result.levelChange)
        }
        assertFalse(engine.isComplete)
        assertEquals(1, engine.progress().currentLevel)
    }

    @Test
    fun `summary reports error in the category unit`() {
        val engine = SessionEngine(exercise, SessionConfig(questionCount = 10), Random(3))
        val question = engine.nextQuestion()!!
        val wrong = (question.correctIndex + 1) % question.options.size
        val result = engine.answer(wrong, 800)
        assertEquals("1/3 oct", result.errorUnit)
        assertTrue("error should be non-zero for a wrong answer", result.errorInUnit > 0.0)
    }

    @Test
    fun `confusion matrix counts chosen versus correct pairs`() {
        val engine = SessionEngine(exercise, SessionConfig(questionCount = 10), Random(11))
        while (true) {
            val question = engine.nextQuestion() ?: break
            engine.answer(question.correctIndex, 400)
        }
        val matrix = engine.summary().confusionMatrix()
        assertEquals(10, matrix.values.sum())
        assertTrue("all entries should be on the diagonal", matrix.keys.all { it.first == it.second })
    }

    @Test
    fun `near miss scoring awards partial credit when enabled`() {
        val rule = ScoringRule(nearMissCredit = 0.5, nearMissSteps = 1)
        assertEquals(1.0, rule.score(3, 3), 1e-9)
        assertEquals(0.5, rule.score(4, 3), 1e-9)
        assertEquals(0.0, rule.score(6, 3), 1e-9)
        // Partial credit must not count as correct, or the ladder would drift up.
        assertFalse(rule.countsAsCorrect(4, 3))
    }

    @Test
    fun `session config rejects out of range question counts`() {
        val tooFew = runCatching { SessionConfig(questionCount = 5) }
        val tooMany = runCatching { SessionConfig(questionCount = 100) }
        assertTrue(tooFew.isFailure)
        assertTrue(tooMany.isFailure)
    }
}
