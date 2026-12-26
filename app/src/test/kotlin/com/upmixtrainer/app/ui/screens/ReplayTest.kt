package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.dsp.ComparisonPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * After the answer there are up to three versions to compare: the reference,
 * the correct answer and the listener's own. The button that is lit always
 * names the one that plays.
 *
 * "Level match" is used because there the version can be measured: on its first
 * level the answers are 6 dB down and 6 dB up.
 */
class ReplayTest {

    @Test
    fun `each button plays the version it names, in any order`() = TestSession.use {
        start(LEVEL_MATCH)
        answerWrong()
        val correct = LEVELS_DB[state.correctIndex!!]

        repeat(2) {
            model.auditionChosen()
            assertPlays(-correct, ComparisonPath.B, Audition.YOURS)
            model.switchTo(ComparisonPath.A)
            assertPlays(0.0, ComparisonPath.A, null)
            model.auditionCorrect()
            assertPlays(correct, ComparisonPath.B, Audition.CORRECT)
            model.switchTo(ComparisonPath.A)
            model.switchTo(ComparisonPath.B)
            assertPlays(correct, ComparisonPath.B, Audition.CORRECT)
        }
    }

    @Test
    fun `B is the correct answer from the moment it is given`() = TestSession.use {
        start(LEVEL_MATCH)
        model.switchTo(ComparisonPath.B)
        assertNull(state.audition)
        answerWrong()
        assertPlays(LEVELS_DB[state.correctIndex!!], ComparisonPath.B, Audition.CORRECT)
    }

    @Test
    fun `going back to B after hearing your own answer plays the question again`() = TestSession.use {
        start(LEVEL_MATCH)
        answerWrong()
        val correct = LEVELS_DB[state.correctIndex!!]
        model.auditionChosen()
        model.switchTo(ComparisonPath.A)
        model.switchTo(ComparisonPath.B)
        assertPlays(correct, ComparisonPath.B, Audition.CORRECT)
    }

    @Test
    fun `the next question starts with plain names again`() = TestSession.use {
        start(LEVEL_MATCH)
        answerWrong()
        model.auditionChosen()
        next()
        assertPlays(0.0, ComparisonPath.A, null)
    }

    private fun TestSession.assertPlays(db: Double, path: ComparisonPath, audition: Audition?) {
        assertEquals(db, heardDb(), 0.1)
        assertEquals(path, state.activePath)
        assertEquals(audition, state.audition)
    }

    /** Finds the wrong answer by ear. */
    private fun TestSession.answerWrong() {
        val before = state.activePath
        model.switchTo(ComparisonPath.B)
        val isUp = heardDb() > 0
        model.switchTo(before)
        answer(if (isUp) 0 else 1)
    }

    private companion object {
        const val LEVEL_MATCH = "dyn-level-match"
        val LEVELS_DB = listOf(-6.0, 6.0)
    }
}
