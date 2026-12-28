package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsNode
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.training.CategoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.log10

/** The buttons that switch between the versions: which are there, which one is lit, and what plays. */
class ComparisonButtonsTest : ScreenTest() {

    @Test
    fun `the lit button is the one that plays, in every exercise and at every step`() {
        for (exercise in CategoryRegistry.availableExercises) {
            // The last level often asks in another way, with two slots instead of A and B.
            for (level in listOf(exercise.levels.first(), exercise.levels.last()).distinctBy(exercise::taskTypeFor)) {
                start(exercise.id, level.level)
                // Answered once on each side.
                for (side in 0..1) {
                    val where = "${exercise.id} level ${level.level}, trial ${state.trial}"
                    assertLit("$where, start", sideName(ComparisonPath.A))
                    switchThroughAll(where)
                    spaceThroughAll(where)
                    enabled().getOrNull(side)?.let { click(inRow(it)) }
                    val before = lit().single()

                    screen.press(Key.One)
                    screen.press(Key.Enter)
                    assertTrue(where, state.revealAnswer)
                    val answered = "$where, answered while on $before"
                    when {
                        // The howl stops with the answer. What was on B is the system with
                        // the listener's own notch, which is neither of the two answers.
                        state.isMatch && state.faderNames.isEmpty() && before == "B" -> {
                            assertEquals(answered, emptyList<String>(), lit())
                            assertEquals(answered, 0.0, SilentDevice.level(), 0.0)
                        }

                        state.isMatch && state.faderNames.isEmpty() ->
                            assertEquals(answered, listOf("A"), lit())

                        before == "B" -> assertLit(answered, "Correct")
                        else -> assertLit(answered, before)
                    }
                    spaceThroughAll("$answered, then")
                    switchThroughAll("$answered, then")
                    screen.press(Key.Enter)
                }
                assertLit("${exercise.id} level ${level.level}, next question", sideName(ComparisonPath.A))
            }
        }
    }

    @Test
    fun `after a wrong answer Space goes to the reference, the right answer and the wrong one, in every exercise`() {
        val checked = mutableSetOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels) {
                // The other questions have two versions, before and after the answer.
                if (level.level > 1 && exercise.id in checked) break
                start(exercise.id, level.level)
                if (state.isDiscrimination || state.faderNames.isNotEmpty()) continue
                while (true) {
                    screen.press(Key.One)
                    screen.press(Key.Enter)
                    if (state.wrongCount > 0) break
                    assertTrue("${exercise.id}: no wrong answer in ${state.trial} trials", state.trial < 45)
                    screen.press(Key.Enter)
                }
                click(inRow("A"))
                for (expected in listOf("Correct", "Yours", "A", "Correct", "Yours", "A")) {
                    screen.press(Key.Spacebar)
                    assertLit("${exercise.id} level ${level.level}", expected)
                }
                checked += exercise.id
            }
        }
        val twoVersionsOnly = CategoryRegistry.availableExercises.map { it.id } - checked
        assertEquals(listOf("live-mix-balance"), twoVersionsOnly)
    }

    @Test
    fun `what is lit is what is heard`() {
        start("dyn-level-match", level = 3, tracks = listOf(writeSteadyTone(File(folder.root, "tone.wav"))))
        repeat(6) {
            click(inRow("A"))
            val reference = SilentDevice.level()
            click(inRow("B"))
            screen.press(Key.One)
            screen.press(Key.Enter)

            fun assertHeard(name: String) {
                assertEquals(listOf(name), lit())
                val heardDb = 20 * log10(SilentDevice.level() / reference)
                assertEquals(name, decibelsOn(inRow(name)), heardDb, 0.1)
            }
            // Confirmed on B, which is the version that was asked about.
            assertHeard("Correct")
            for (name in enabled()) {
                click(inRow(name))
                assertHeard(name)
            }
            // The same with the space bar: from the last one it goes on with the first.
            for (name in enabled()) {
                screen.press(Key.Spacebar)
                assertHeard(name)
            }
            screen.press(Key.Enter)
        }
    }

    @Test
    fun `a right answer is not offered twice`() {
        start(DYNAMICS)
        answerUntilRight(listOf("A", "Correct", "Yours"))
        assertEquals(listOf("A", "Correct"), comparisonButtons().map(::nameOf))
        for (expected in listOf("Correct", "A", "Correct").dropWhile { it == lit().single() }) {
            screen.press(Key.Spacebar)
            assertLit("Space", expected)
        }

        // Close enough counts as right here, and is still another setting.
        start(FEEDBACK_NOTCH)
        answerUntilRight(listOf("A", "Correct", "Yours"))
        assertEquals(listOf("A", "Correct", "Yours"), comparisonButtons().map(::nameOf))
    }

    @Test
    fun `a different track that arrives after the answer lights one button`() {
        start(DYNAMICS)
        click(inRow("B"))
        screen.press(Key.One)
        screen.act {
            screen.model.useDifferentTake()
            screen.model.submit()
        }
        assertTrue(state.revealAnswer)
        assertLit("Dynamics", "A")
    }

    /** Answers until one is right, and checks the buttons after each wrong one. */
    private fun answerUntilRight(afterWrong: List<String>) {
        while (true) {
            screen.press(Key.One)
            screen.press(Key.Enter)
            assertTrue("no right answer in ${state.trial} trials", state.trial < 45)
            if (state.correctCount > 0) return
            assertEquals(afterWrong, comparisonButtons().map(::nameOf))
            screen.press(Key.Enter)
        }
    }

    @Test
    fun `a click at the lower edge of the row counts`() {
        for ((exercise, level) in listOf(DYNAMICS to 1, DYNAMICS to 8, "cat03-band-id" to 1)) {
            start(exercise, level)
            repeat(2) {
                for (name in enabled().reversed()) {
                    screen.click(Offset(inRow(name).boundsInRoot.center.x, transport().boundsInRoot.bottom - 3f))
                    assertLit("$exercise level $level", name)
                }
                screen.press(Key.One)
                screen.press(Key.Enter)
            }
        }
    }

    /** Clicks every comparison button that can be used, and checks each. */
    private fun switchThroughAll(where: String) {
        for (name in enabled()) {
            click(inRow(name))
            assertLit("$where, $name", name)
        }
    }

    /** Presses Space until it has been everywhere, and checks that it goes from left to right and round again. */
    private fun spaceThroughAll(where: String) {
        val names = enabled()
        val start = names.indexOf(lit().singleOrNull())
        // A hidden reference leaves nothing to switch to.
        if (names.isEmpty()) {
            val before = lit()
            screen.press(Key.Spacebar)
            return assertEquals("$where, Space", before, lit())
        }
        for (step in 1..names.size) {
            screen.press(Key.Spacebar)
            assertLit("$where, Space $step times", names[(start + step) % names.size])
        }
    }

    /** [name] is lit, nothing else is, and it is what plays. */
    private fun assertLit(where: String, name: String) {
        assertEquals(where, listOf(name), lit())
        assertTrue("$where: silent", SilentDevice.level() > 0.0)
        val path = when {
            // Its two versions are two settings of the same faders.
            state.faderNames.isNotEmpty() -> ComparisonPath.A
            name == "A" -> ComparisonPath.A
            name == "1" || name == "2" -> {
                // Which of the two is the changed one is told by the answer.
                val correct = state.correctIndex ?: return assertEquals(where, state.activePath, screen.audiblePath)
                if (name.toInt() - 1 == correct) ComparisonPath.B else ComparisonPath.A
            }

            else -> ComparisonPath.B
        }
        // Mix check renders a version before it plays it.
        val deadline = System.nanoTime() + 5_000_000_000L
        while (screen.audiblePath != path && System.nanoTime() < deadline) screen.act {}
        assertEquals("$where: what plays", path, screen.audiblePath)
    }

    /** What the button for [path] is called before the answer. */
    private fun sideName(path: ComparisonPath): String = when {
        state.isDiscrimination -> (screen.model.activeSlot() + 1).toString()
        // The balanced mix is hidden until the answer.
        !state.comparisonAvailable && state.generatedMix -> "B"
        else -> path.name
    }

    private fun decibelsOn(button: SemanticsNode): Double {
        if (nameOf(button) == "A") return 0.0
        val label = button.texts.last()
        return label.removeSuffix(" dB").replace('\u2212', '-').replace(',', '.').toDouble()
    }

    private fun enabled(): List<String> = comparisonButtons().filter { it.isEnabled }.map(::nameOf)

    private fun nameOf(button: SemanticsNode): String = button.texts.first()

    /** The answers have a "1" and a "2" of their own. */
    private fun inRow(name: String): SemanticsNode = comparisonButtons().first { nameOf(it) == name }

    /** Everything in the row that begins with Pause, from left to right. */
    private fun comparisonButtons(): List<SemanticsNode> {
        val pause = transport().boundsInRoot
        return screen.nodes()
            .filter { it.isButton && it.boundsInRoot.left >= pause.right && it.boundsInRoot.top == pause.top }
            .sortedBy { it.boundsInRoot.left }
    }

    private fun transport(): SemanticsNode =
        screen.nodes().first { it.isButton && it.texts.firstOrNull() in listOf("Pause", "Play") }

    /** The buttons with a coloured outline: what a listener sees as the one that plays. */
    private fun lit(): List<String> = comparisonButtons().filter { button ->
        val bounds = button.boundsInRoot
        val argb = screen.colourAt(bounds.center.x.toInt(), bounds.top.toInt() + 1)
        val channels = listOf(argb shr 16 and 255, argb shr 8 and 255, argb and 255)
        channels.max() - channels.min() > 60
    }.map(::nameOf)
}
