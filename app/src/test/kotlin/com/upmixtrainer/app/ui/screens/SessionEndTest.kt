package com.upmixtrainer.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** However a session ends, what was answered in it is saved, and saved once. */
class SessionEndTest {

    @Test
    fun `ending a session early saves what was answered`() = TestSession.use {
        start(LEVEL_MATCH)
        answer(0)
        next()
        answer(0)
        next()

        model.stop()

        assertEquals(listOf(2), recorded.map { it.single().questionCount })
        assertFalse(isPlaying)
    }

    @Test
    fun `ending it right after the last answer saves all of them`() = TestSession.use {
        start(LEVEL_MATCH)
        answerAll()

        model.stop()

        assertEquals(listOf(QUESTIONS), recorded.map { it.single().questionCount })
    }

    @Test
    fun `going on after the last answer saves the session only once`() = TestSession.use {
        start(LEVEL_MATCH)
        answerAll()

        model.nextQuestion()
        await { it.summary != null }
        assertNotNull(state.summary)
        // The screen leaves a finished session the same way as an ended one.
        model.stop()

        assertEquals(listOf(QUESTIONS), recorded.map { it.single().questionCount })
    }

    @Test
    fun `a session without an answer leaves no trace`() = TestSession.use {
        start(LEVEL_MATCH)
        model.stop()
        assertTrue(recorded.flatten().isEmpty())
    }

    private suspend fun TestSession.answerAll() {
        answer(0)
        repeat(QUESTIONS - 1) {
            next()
            answer(0)
        }
    }

    private companion object {
        const val LEVEL_MATCH = "dyn-level-match"
        const val QUESTIONS = 10
    }
}
