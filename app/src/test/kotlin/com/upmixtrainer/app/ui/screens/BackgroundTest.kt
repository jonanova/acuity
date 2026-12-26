package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.dsp.ComparisonPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Out of sight the app is silent; back on the screen the question goes on. */
class BackgroundTest {

    @Test
    fun `a question goes on where it stopped`() = TestSession.use {
        start(LEVEL_MATCH)
        model.switchTo(ComparisonPath.B)
        val before = heardDb()

        model.leaveScreen()
        assertFalse(isPlaying)
        model.returnToScreen()

        assertTrue(isPlaying)
        assertEquals(before, heardDb(), 0.1)
    }

    @Test
    fun `a question that loads out of sight waits for the listener`() = TestSession.use {
        start(LEVEL_MATCH)
        answer(0)
        model.nextQuestion()
        model.leaveScreen()
        settle()
        assertFalse(isPlaying)
        assertEquals(1, state.trial)

        model.returnToScreen()
        await { it.trial == 2 }
        assertTrue(isPlaying)
    }

    @Test
    fun `so does the first one`() = TestSession.use {
        begin(LEVEL_MATCH)
        model.leaveScreen()
        settle()
        assertFalse(isPlaying)

        model.returnToScreen()
        await { it.trial == 1 }
        assertTrue(isPlaying)
    }

    private companion object {
        const val LEVEL_MATCH = "dyn-level-match"
    }
}
