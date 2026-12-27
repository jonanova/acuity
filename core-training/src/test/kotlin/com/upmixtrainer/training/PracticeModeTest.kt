package com.upmixtrainer.training

import com.upmixtrainer.dsp.BypassEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Practice must be a complete, adaptive, scored-on-screen session that leaves
 * no trace in the listener's history.
 */
class PracticeModeTest {

    private val exercise = BandIdExercise()

    private fun answer(correct: Boolean, level: Int = 1): AnsweredQuestion {
        val options = listOf(
            AnswerOption(1.0, Words.same("100 Hz boost"), "1"),
            AnswerOption(2.0, Words.same("3.15 kHz boost"), "2"),
        )
        val question = Question(
            index = 0,
            taskType = TaskType.IDENTIFY,
            options = options,
            correctIndex = 0,
            effect = BypassEffect,
            level = level,
            materialDifficulty = MaterialDifficulty.EASY,
        )
        val chosen = if (correct) 0 else 1
        return AnsweredQuestion(question, chosen, 500, if (correct) 1.0 else 0.0)
    }

    private fun summary(mode: TrainingMode, answers: List<AnsweredQuestion>) = SessionSummary(
        exerciseId = exercise.id,
        mode = mode,
        answers = answers,
        startLevel = 1,
        endLevel = 4,
        highestLevel = 4,
    )

    @Test
    fun `practice adapts difficulty just like an assessment`() {
        val practice = SessionEngine(
            exercise,
            SessionConfig(questionCount = 20, mode = TrainingMode.PRACTICE),
            Random(5),
        )
        while (true) {
            val question = practice.nextQuestion() ?: break
            practice.answer(question.correctIndex, 300)
        }
        assertTrue(
            "practice must still get harder as the listener improves",
            practice.summary().endLevel > 1,
        )
    }

    @Test
    fun `practice sessions end like any other`() {
        val practice = SessionEngine(
            exercise,
            SessionConfig(questionCount = 12, mode = TrainingMode.PRACTICE),
            Random(2),
        )
        var asked = 0
        while (true) {
            val question = practice.nextQuestion() ?: break
            practice.answer(question.correctIndex, 100)
            asked += 1
        }
        assertEquals(12, asked)
        assertTrue(practice.isComplete)
    }

    @Test
    fun `practice is scored on screen`() {
        val practice = SessionEngine(
            exercise,
            SessionConfig(questionCount = 10, mode = TrainingMode.PRACTICE),
            Random(3),
        )
        repeat(10) {
            val question = practice.nextQuestion()!!
            practice.answer(question.correctIndex, 100)
        }
        assertEquals(
            "the listener should still see how they did",
            1.0,
            practice.summary().accuracy,
            1e-9,
        )
    }

    @Test
    fun `practice never touches lifetime accuracy`() {
        val statistics = TrainingStatistics()
            .record(summary(TrainingMode.PRACTICE, List(20) { answer(correct = false) }))

        assertEquals(0, statistics.totalQuestions)
        assertEquals(0, statistics.totalCorrect)
        assertEquals(0, statistics.totalSessions)
        assertEquals(0.0, statistics.overallAccuracy, 1e-9)
    }

    @Test
    fun `practice never changes the saved level`() {
        // A bad practice run must not demote the listener's measured level.
        val assessed = TrainingStatistics()
            .record(summary(TrainingMode.TEST, List(20) { answer(correct = true) }))
        assertEquals(4, assessed.resumeLevel(exercise.id))

        val afterPractice = assessed
            .record(summary(TrainingMode.PRACTICE, List(20) { answer(correct = false) }))
        assertEquals(
            "practice should leave the saved level untouched",
            4,
            afterPractice.resumeLevel(exercise.id),
        )
    }

    @Test
    fun `practice effort is still visible`() {
        // Not counting practice against ability is not the same as pretending
        // it did not happen.
        val statistics = TrainingStatistics()
            .record(summary(TrainingMode.PRACTICE, List(15) { answer(correct = true) }))
        val category = statistics.forCategory(exercise.id)
        assertNotNull(category)
        assertEquals(15, category!!.practiceQuestions)
        assertEquals("but not as assessed trials", 0, category.questions)
    }

    @Test
    fun `an assessment is recorded in full`() {
        val statistics = TrainingStatistics()
            .record(summary(TrainingMode.TEST, List(10) { answer(correct = it % 2 == 0) }))
        val category = statistics.forCategory(exercise.id)!!
        assertEquals(10, category.questions)
        assertEquals(5, category.correct)
        assertEquals(1, category.sessions)
        assertEquals(0, category.practiceQuestions)
    }

    @Test
    fun `practice and assessment totals are kept apart in one category`() {
        val statistics = TrainingStatistics()
            .record(summary(TrainingMode.TEST, List(10) { answer(correct = true) }))
            .record(summary(TrainingMode.PRACTICE, List(30) { answer(correct = false) }))

        val category = statistics.forCategory(exercise.id)!!
        assertEquals("assessed trials", 10, category.questions)
        assertEquals("assessed accuracy is untouched by practice", 1.0, category.accuracy, 1e-9)
        assertEquals("practice effort", 30, category.practiceQuestions)
        assertEquals(1, category.sessions)
    }

    @Test
    fun `explore is still free listening with no ladder and no end`() {
        val explore = SessionEngine(
            exercise,
            SessionConfig(questionCount = 10, mode = TrainingMode.EXPLORE),
            Random(1),
        )
        repeat(25) {
            val question = explore.nextQuestion()
            assertNotNull(question)
            assertNull(explore.answer(question!!.correctIndex, 100).levelChange)
        }
        assertTrue(!explore.isComplete)
    }

    @Test
    fun `the mode flags say what each mode does`() {
        assertTrue(TrainingMode.TEST.isRecorded)
        assertTrue(TrainingMode.TEST.adaptsDifficulty)
        assertTrue(!TrainingMode.PRACTICE.isRecorded)
        assertTrue(TrainingMode.PRACTICE.adaptsDifficulty)
        assertTrue(!TrainingMode.EXPLORE.isRecorded)
        assertTrue(!TrainingMode.EXPLORE.adaptsDifficulty)
    }
}
