package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import com.upmixtrainer.training.CategoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Where the parts of the session screen are while a question is answered. */
class SessionLayoutTest : ScreenTest() {

    @Test
    fun `the verdict and the next question are seen although one had scrolled up`() {
        start(MIX_BALANCE, level = 7, width = 1100, height = 700)
        scrollUp()
        screen.press(Key.Enter)
        assertWhole("answered", verdict())

        scrollUp()
        screen.press(Key.Enter)
        assertEquals(2, state.trial)
        for (fader in faders()) assertWhole("next question", fader)
    }

    private fun scrollUp() {
        screen.scroll(Offset(screen.width / 2f, 200f), steps = -100f)
        assertWhole("scrolled up", checkNotNull(find("LEVEL")))
        assertFalse("nothing had to scroll", faders().all { it.boundsInRoot == it.fullBounds })
    }

    @Test
    fun `the faders use the room there is and stay where they are`() {
        val levels = CategoryRegistry.availableExercises.first { it.id == MIX_BALANCE }.levels
        for (letters in setOf(null, TALL_LETTERS)) for (level in levels) {
            start(MIX_BALANCE, level.level, letters = letters)
            // The second wrong answer lowers the level, which adds a line to the verdict.
            repeat(2) {
                val where = "level ${level.level}, trial ${state.trial}, ${letters ?: "own letters"}"
                val before = faders().map { it.fullBounds }
                val step = before[1].top - before[0].top
                if (before.size <= 6) assertEquals(where, 40f, step, 5f)
                for (fader in faders()) assertWhole(where, fader)

                screen.press(Key.Enter)
                assertEquals(where, before, faders().map { it.fullBounds })
                assertWhole(where, checkNotNull(find("LEVEL")))
                assertWhole(where, verdict())
                for (line in listOfNotNull(state.feedback, state.levelChangeMessage)) {
                    assertWhole(where, checkNotNull(find(line)))
                }
                screen.press(Key.Enter)
            }
        }
    }

    private fun verdict(): SemanticsNode = checkNotNull(find("Not quite") ?: find("Correct"))

    @Test
    fun `the action bar says what is playing`() {
        val short = writeSteadyTone(File(folder.root, "tone.wav"))
        val long = writeSteadyTone(File(folder.root, "a very long name ".repeat(12).trim() + ".wav"))
        for ((width, height) in SIZES) {
            start(DYNAMICS, width = width, height = height, tracks = listOf(short))
            assertFalse(width.toString(), isShortened(nowPlaying()))
            val endSession = button("End session").fullBounds

            start(DYNAMICS, width = width, height = height, tracks = listOf(long))
            assertTrue(width.toString(), isShortened(nowPlaying()))
            assertEquals(endSession, button("End session").fullBounds)
            for (name in listOf("Different track", "End session")) assertWhole("$width", button(name))
        }
    }

    /** The line, once it is certain that all of its height can be seen. */
    private fun nowPlaying(): SemanticsNode {
        val line = screen.nodes().first { node -> node.texts.any { it.startsWith("Now playing") } }
        assertWhole("${screen.width}", line)
        val layout = layoutOf(line)
        assertTrue("${screen.width}: cut off below", layout.size.height >= layout.multiParagraph.height)
        return line
    }

    // The desktop does not tell an ellipsis in isLineEllipsized, only by where the visible text ends.
    private fun isShortened(line: SemanticsNode): Boolean =
        layoutOf(line).getLineEnd(0, visibleEnd = true) < line.texts.single().length

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        checkNotNull(node.config[SemanticsActions.GetTextLayoutResult].action)(results)
        return results.single()
    }
}
