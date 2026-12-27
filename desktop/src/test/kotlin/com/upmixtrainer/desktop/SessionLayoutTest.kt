package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.CategoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Where the parts of the session screen are while a question is answered, in both languages. */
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
        for (language in Language.values()) for (letters in setOf(null, TALL_LETTERS)) for (level in levels) {
            start(MIX_BALANCE, level.level, letters = letters, language = language)
            // The second wrong answer lowers the level, which adds a line to the verdict.
            repeat(2) {
                val where = "$language, level ${level.level}, trial ${state.trial}, ${letters ?: "own letters"}"
                val before = faders().map { it.fullBounds }
                val step = before[1].top - before[0].top
                if (before.size <= 6) assertEquals(where, 40f, step, 5f)
                for (fader in faders()) assertWhole(where, fader)

                screen.press(Key.Enter)
                assertEquals(where, before, faders().map { it.fullBounds })
                assertWhole(where, checkNotNull(find(tr("LEVEL", "STUFE"))))
                assertWhole(where, verdict())
                for (line in listOfNotNull(state.feedback, state.levelChangeMessage)) {
                    assertWhole(where, checkNotNull(find(line.text)))
                }
                screen.press(Key.Enter)
            }
        }
    }

    private fun verdict(): SemanticsNode = checkNotNull(find(tr("Not quite", "Nicht ganz")) ?: find(tr("Correct", "Richtig")))

    /** Beside a plot the answers scroll in a place of their own, and the explanation of a wrong one has to fit below. */
    @Test
    fun `the explanation is seen without scrolling, however many answers there are`() {
        for (language in Language.values()) for (letters in setOf(null, TALL_LETTERS)) for (id in WITH_MANY_ANSWERS) {
            start(id, level = 8, letters = letters, language = language)
            repeat(6) {
                click(answers().first())
                screen.press(Key.Enter)
                val where = "$language, $id, trial ${state.trial}, ${letters ?: "own letters"}: ${state.feedback?.text} ${state.hint?.why?.text}"
                val column = screen.nodes().first { SemanticsProperties.VerticalScrollAxisRange in it.config && SemanticsActions.ScrollToIndex !in it.config }
                assertEquals(where, 0f, column.config[SemanticsProperties.VerticalScrollAxisRange].maxValue(), 0f)
                screen.press(Key.Enter)
            }
        }
    }

    @Test
    fun `the action bar says what is playing`() {
        val short = writeSteadyTone(File(folder.root, "tone.wav"))
        val long = writeSteadyTone(File(folder.root, "a very long name ".repeat(12).trim() + ".wav"))
        for (language in Language.values()) for ((width, height) in SIZES) {
            start(DYNAMICS, width = width, height = height, tracks = listOf(short), language = language)
            assertFalse(width.toString(), isShortened(nowPlaying()))
            val end = tr("End session", "Training beenden")
            val endSession = button(end).fullBounds

            start(DYNAMICS, width = width, height = height, tracks = listOf(long), language = language)
            assertTrue(width.toString(), isShortened(nowPlaying()))
            assertEquals(endSession, button(end).fullBounds)
            for (name in listOf(tr("Different track", "Anderes Lied"), end)) assertWhole("$width", button(name))
        }
    }

    /** The line, once it is certain that all of its height can be seen. */
    private fun nowPlaying(): SemanticsNode {
        val line = screen.nodes().first { node -> node.texts.any { it.startsWith(tr("Now playing", "Es läuft")) } }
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

    private companion object {
        val WITH_MANY_ANSWERS = listOf("cat01-lowpass", "cat02-highpass", "cat03-band-id")
    }
}
