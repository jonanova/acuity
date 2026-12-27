package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.training.Instructions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The screen says what to do, and when there is nothing to do but wait. */
class WaitingTest {

    @Test
    fun `it says so while a question is loading`() = TestSession.use {
        begin(LEVEL_MATCH)
        assertTrue(state.loading)
        await { it.trial == 1 }
        assertFalse(state.loading)

        answer(0)
        model.nextQuestion()
        assertTrue(state.loading)
        await { it.trial == 2 }
        assertFalse(state.loading)
    }

    @Test
    fun `a track that cannot be read ends the waiting`() = TestSession.use {
        breakTrack()
        begin(LEVEL_MATCH)
        await { it.loadFailed }
        assertFalse(state.loading)
    }

    @Test
    fun `so does leaving, and the end of the session`() = TestSession.use {
        begin(LEVEL_MATCH)
        model.stop()
        assertFalse(state.loading)

        start(LEVEL_MATCH)
        repeat(9) { answer(0); next() }
        answer(0)
        model.nextQuestion()
        await { it.summary != null }
        assertFalse(state.loading)
    }

    @Test
    fun `each question comes with its instruction`() {
        TestSession.use {
            start(LEVEL_MATCH)
            assertNotEquals("", state.instruction.en)
            assertNotEquals(Instructions.TWO_INTERVALS, state.instruction)
        }
        TestSession.use {
            start(LEVEL_MATCH, level = 8)
            assertEquals(Instructions.TWO_INTERVALS, state.instruction)
        }
    }

    private companion object {
        const val LEVEL_MATCH = "dyn-level-match"
    }
}
