package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingStatistics
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.math.pow

/** The session screen as a listener uses it: what is where, and what a click and the next key do. */
class SessionScreenTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var screen: TestScreen
    private val state get() = screen.state

    @Before
    fun useSilentDevice() = SilentDevice.use()

    @After
    fun closeScreen() {
        if (::screen.isInitialized) screen.close()
    }

    @Test
    fun `Enter confirms after the answer was clicked`() {
        start(DYNAMICS)
        click(answers()[1])
        assertEquals(1, state.selectedIndex)

        screen.press(Key.Enter)
        assertAnsweredOnce(trial = 1)
    }

    @Test
    fun `Enter confirms after A or B was clicked, and the path stays where it was`() {
        start(DYNAMICS)
        for ((trial, label) in listOf("A", "B", "A", "B").withIndex()) {
            screen.press(Key.One)
            click(button(label))
            if (trial >= 2) screen.press(Key.Spacebar)
            val path = state.activePath

            screen.press(Key.Enter)
            assertAnsweredOnce(trial + 1)
            assertEquals("after a click on $label", path, state.activePath)
            assertEquals("after a click on $label", path, screen.audiblePath)
            screen.press(Key.Enter)
        }
    }

    @Test
    fun `Enter goes to the next question after Correct or Yours was clicked`() {
        start(DYNAMICS)
        for ((round, label) in listOf("Correct", "Yours").withIndex()) {
            screen.press(Key.One)
            screen.press(Key.Enter)
            click(button(label))

            screen.press(Key.Enter)
            assertWaitingForAnswer(trial = round + 2)
        }
    }

    @Test
    fun `Enter confirms although the mouse was let go beside the button`() {
        start(DYNAMICS)
        screen.press(Key.One)
        screen.drag(button("A").boundsInRoot.center, Offset(5f, screen.height - 5f))

        screen.press(Key.Enter)
        assertAnsweredOnce(trial = 1)
    }

    @Test
    fun `Enter confirms after a visit to the manual`() {
        start(DYNAMICS)
        screen.press(Key.One)
        click(button("What should I listen for?"))
        assertEquals(Destination.MANUAL, state.destination)
        screen.press(Key.Enter)
        assertWaitingForAnswer(trial = 1)

        click(button("TRAIN"))
        screen.press(Key.Enter)
        assertAnsweredOnce(trial = 1)
    }

    @Test
    fun `Tab and Enter still press the focused button`() {
        start(DYNAMICS)
        // The keyboard has to find its way after a mouse click as well.
        click(button("B"))

        tabTo { it == answers()[1].texts }
        screen.press(Key.Enter)
        assertEquals(1, state.selectedIndex)
        assertWaitingForAnswer(trial = 1)

        tabTo { "A" in it }
        screen.press(Key.Enter)
        assertEquals(ComparisonPath.A, state.activePath)
        assertWaitingForAnswer(trial = 1)

        tabTo { "Confirm answer" in it }
        screen.press(Key.Enter)
        assertAnsweredOnce(trial = 1)

        tabTo { "End session" in it }
        screen.press(Key.Enter)
        assertFalse(state.inSession)
    }

    @Test
    fun `shortcuts do not answer a question behind Preferences`() {
        start(DYNAMICS)
        click(answers()[0])
        click(button("Preferences"))
        assertTrue(state.showPreferences)
        assertOnlyPauseWorks()

        click(button("\u2715"))
        assertFalse(state.showPreferences)
        screen.press(Key.Enter)
        assertAnsweredOnce(trial = 1)
    }

    @Test
    fun `shortcuts do not answer a question behind the statistics or a calibration`() {
        start(DYNAMICS)
        click(answers()[0])
        click(button("PROGRESS"))
        assertOnlyPauseWorks()
        click(button("TRAIN"))

        screen.act { screen.model.startCalibration() }
        assertOnlyPauseWorks()
        screen.act { screen.model.cancelCalibration() }

        screen.press(Key.Enter)
        assertAnsweredOnce(trial = 1)
    }

    @Test
    fun `the first question that fails to load can be tried again`() {
        for ((width, height) in listOf(1240 to 900, 1100 to 700)) {
            SilentDevice.refusedRates += 48_000
            start(DYNAMICS, width = width, height = height)
            val message = checkNotNull(state.message)
            assertNotNull(find(message))
            assertNotNull(find("End session"))

            // Still refused: the message has to come back.
            click(button("Try again"))
            assertNotNull(find(message))

            SilentDevice.refusedRates.clear()
            screen.press(Key.Enter)
            assertWaitingForAnswer(trial = 1)
            assertNull(find(message))
        }
    }

    @Test
    fun `every exercise answers to its buttons and to Enter`() {
        for (exercise in CategoryRegistry.availableExercises) {
            // The last level often asks in another way, with two slots instead of A and B.
            for (level in listOf(exercise.levels.first(), exercise.levels.last()).distinctBy(exercise::taskTypeFor)) {
                start(exercise.id, level.level)
                val slots = if (state.isDiscrimination) setOf("1", "2") else emptySet()
                val tried = mutableSetOf<String>()
                while (true) {
                    screen.press(Key.One)
                    // Shortest first: two wrong answers can lower the level, and
                    // with it go the slots "1" and "2".
                    val control = enabledControls().filterNot { it in tried }.minByOrNull { it.length } ?: break
                    tried += control
                    val where = "${exercise.id} level ${level.level}, $control"
                    val trial = state.trial
                    clickAndCheck(where, control)
                    if (!state.revealAnswer) screen.press(Key.Enter)
                    assertAnsweredOnce(trial, where)

                    val replays = enabledControls().filterNot { it == "Next trial" }
                    val replay = replays[trial % replays.size]
                    clickAndCheck("$where, then $replay", replay)
                    screen.press(Key.Enter)
                    assertWaitingForAnswer(trial + 1, "$where, then $replay")
                }
                assertTrue("${exercise.id} level ${level.level}: $tried", tried.containsAll(slots))
                assertTrue("${exercise.id} level ${level.level}: $tried", tried.size >= 6)
            }
        }
    }

    private fun enabledControls(): List<String> = controls().filter { it.isEnabled }.map(::nameOf).distinct()

    /** Clicks a control of the session, or all answers in turn, and checks that it did what it says. */
    private fun clickAndCheck(where: String, name: String) {
        val before = state
        val targets = controls().filter { it.isEnabled && nameOf(it) == name }
        assertTrue("$where: gone from ${enabledControls()}", targets.isNotEmpty())
        for (target in targets) {
            if (target.isSlider) {
                // A slider takes the value under the mouse, but only of a press that lasts.
                val at = target.boundsInRoot
                val fifth = Offset(at.left + at.width * 0.2f, at.center.y)
                screen.drag(fifth, fifth)
            } else {
                click(target)
            }
            if (name == ANSWERS) assertEquals(where, targets.indexOf(target), state.selectedIndex)
        }

        when {
            name == ANSWERS -> Unit
            name == "Output" -> assertEquals(where, -31.0, state.outputTrimDb, 2.0)
            name == "Notch" -> {
                val range = state.matchRange
                val fifth = range.start * (range.endInclusive / range.start).pow(0.2)
                assertEquals(where, 1.0, state.matchValueHz / fifth, 0.2)
            }

            name.startsWith("Fader ") -> {
                val index = name.removePrefix("Fader ").toInt()
                assertEquals(where, 20.0, state.faderPositions[index], 5.0)
            }

            name == "A" -> assertHeard(where, ComparisonPath.A)
            name == "B" || name == "Correct" || name == "Yours" -> assertHeard(where, ComparisonPath.B)
            name == "1" || name == "2" -> {
                assertEquals(where, name.toInt() - 1, screen.model.activeSlot())
                assertEquals(where, state.activePath, screen.audiblePath)
            }

            name == "Pause" || name == "Play" -> assertEquals(where, !before.isPaused, state.isPaused)
            name == "Different track" -> assertEquals(where, before.takeChanges + 1, state.takeChanges)
            name == "What should I listen for?" -> {
                assertEquals(where, Destination.MANUAL, state.destination)
                click(button("TRAIN"))
            }

            name == "Confirm answer" || name == "Commit notch" || name == "Commit mix" ->
                assertTrue(where, state.revealAnswer)

            else -> fail("$where: a control this test does not know")
        }
    }

    private fun assertHeard(where: String, path: ComparisonPath) {
        assertEquals(where, path, state.activePath)
        // Mix balance moves its faders instead, and mix check renders its version first.
        if (state.faderNames.isEmpty() && !state.generatedMix) assertEquals(where, path, screen.audiblePath)
    }

    /** What can be used in the session itself: no rail, no title bar and no End session. */
    private fun controls(): List<SemanticsNode> = screen.nodes()
        .filter { it.isButton || it.isSlider }
        .filter { it.boundsInRoot.left > RAIL_WIDTH && it.boundsInRoot.top > TITLE_HEIGHT }
        .filterNot { "End session" in it.texts }
        // Half a control at the edge of the scrolling part is not one to aim at.
        .filter { it.boundsInRoot == it.fullBounds }

    /** What a control is called here: answers and sliders have no fixed text of their own. */
    private fun nameOf(control: SemanticsNode): String {
        if (answers().any { it.id == control.id }) return ANSWERS
        if (!control.isSlider) return control.texts.firstOrNull().orEmpty().replace(Regex(" \\(\\d+\\)$"), "")
        val sliders = screen.nodes().filter { it.isSlider }
        val index = sliders.indexOfFirst { it.id == control.id }
        return when {
            index == sliders.lastIndex -> "Output"
            state.faderNames.isEmpty() -> "Notch"
            else -> "Fader $index"
        }
    }

    private fun answers(): List<SemanticsNode> = screen.nodes()
        .filter { it.isButton && it.parent?.config?.contains(SemanticsActions.ScrollToIndex) == true }

    private fun assertOnlyPauseWorks() {
        val before = state
        for (key in listOf(Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.Two)) screen.press(key)
        assertEquals(before, state)
        screen.press(Key.P)
        assertEquals(!before.isPaused, state.isPaused)
        screen.press(Key.P)
        assertEquals(before, state)
    }

    /** One Enter has confirmed the answer, and has not gone on to the next question as well. */
    private fun assertAnsweredOnce(trial: Int, where: String = "Enter") {
        assertTrue("$where: the answer is not confirmed", state.revealAnswer)
        assertEquals("$where: trial", trial, state.trial)
        assertEquals("$where: answered", trial, state.answeredCount)
    }

    private fun assertWaitingForAnswer(trial: Int, where: String = "Enter") {
        assertFalse("$where: there is no open question", state.revealAnswer)
        assertEquals("$where: trial", trial, state.trial)
        assertEquals("$where: answered", trial - 1, state.answeredCount)
    }

    private fun tabTo(wanted: (List<String>) -> Boolean) {
        repeat(40) {
            screen.press(Key.Tab)
            if (screen.nodes().any { it.isFocused && wanted(it.texts) }) return
        }
        fail("Tab does not reach the control")
    }

    private fun click(node: SemanticsNode) = screen.click(node.boundsInRoot.center)

    private fun find(text: String): SemanticsNode? = screen.nodes().firstOrNull { text in it.texts }

    private fun button(text: String): SemanticsNode =
        checkNotNull(screen.nodes().firstOrNull { it.isButton && text in it.texts }) { "no button \"$text\"" }

    private fun start(id: String, level: Int = 1, width: Int = 1240, height: Int = 900) {
        open(id, level, width, height)
        screen.act { screen.model.startSession() }
    }

    private fun open(id: String, level: Int = 1, width: Int = 1240, height: Int = 900) {
        closeScreen()
        val store = TrainerStore(folder.newFolder())
        store.saveSettings(TrainerSettings(rotationMode = "FOCUS", categoryId = id, questionCount = 50))
        store.saveStatistics(TrainingStatistics().recordLevel(id, level))
        screen = TestScreen(width, height, store)
    }

    private companion object {
        const val DYNAMICS = "cat13-dynamics"

        /** The one name all answers share in [nameOf]. */
        const val ANSWERS = "Answers"

        const val RAIL_WIDTH = 75
        const val TITLE_HEIGHT = 57
    }
}
