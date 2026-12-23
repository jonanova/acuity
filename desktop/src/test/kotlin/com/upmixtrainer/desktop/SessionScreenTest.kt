package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.PlotGeometry
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.Exercise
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
    fun `a digit without an answer changes nothing`() {
        start(DYNAMICS)
        assertEquals(2, state.optionLabels.size)
        screen.press(Key.One)
        screen.press(Key.Five)
        assertEquals(0, state.selectedIndex)
        screen.press(Key.Enter)
        assertAnsweredOnce(trial = 1)

        screen.press(Key.Enter)
        screen.press(Key.Five)
        screen.press(Key.Enter)
        assertWaitingForAnswer(trial = 2)
        assertNull(state.selectedIndex)

        // Answered with a control, so there is nothing to select at all.
        for (exercise in listOf("live-feedback-notch", MIX_BALANCE)) {
            start(exercise)
            screen.press(Key.One)
            assertNull(exercise, state.selectedIndex)
        }
    }

    @Test
    fun `an exercise without curves uses the full width`() {
        val checked = mutableSetOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in levelsToDraw(exercise)) for ((width, height) in SIZES) {
                start(exercise.id, level, width, height)
                if (state.curves.isNotEmpty()) continue
                checked += exercise.id
                val where = "${exercise.id} level $level at $width x $height"
                assertOneColumn("$where, before answering")
                screen.press(Key.One)
                screen.press(Key.Enter)
                assertTrue(where, state.revealAnswer)
                assertOneColumn("$where, after answering")
            }
        }
        assertTrue("$checked", checked.size >= 10)
        assertTrue("$checked", MIX_BALANCE in checked)
    }

    @Test
    fun `an exercise with curves keeps the plot beside the answers`() {
        for ((width, height) in SIZES) {
            start("cat03-band-id", width = width, height = height)
            val header = statusHeader()
            val answers = answerArea()
            assertTrue(header.right < answers.left)

            // The plot is below the header, as wide as it, and answers a click on a curve.
            val curve = state.curves[1]
            val geometry = PlotGeometry.DEFAULT
            screen.click(
                Offset(
                    header.left + geometry.xFor(curve.badgeFrequencyHz, header.width),
                    header.bottom + 12f + geometry.yFor(curve.badgeMagnitudeDb, 300f),
                ),
            )
            assertEquals(1, state.selectedIndex)
            screen.press(Key.Enter)
            assertAnsweredOnce(trial = 1)
        }
    }

    @Test
    fun `the controls are inside the window`() {
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in levelsToDraw(exercise)) for ((width, height) in SIZES) {
                val where = "${exercise.id} level $level at $width x $height"
                start(exercise.id, level, width, height)
                assertControlsFit("$where, before answering")
                assertEquals(where, state.faderNames.size, faders().size)
                for (fader in faders()) assertWhole("$where, before answering", fader)
                val bank = faderSteps()
                if (state.curves.isEmpty()) {
                    assertEquals(where, state.optionLabels.size, answers().size)
                    for (answer in answers()) assertWhole("$where, before answering", answer)
                }

                // A wrong answer has the longest explanation.
                screen.press(Key.One)
                screen.press(Key.Enter)
                assertTrue(where, state.revealAnswer)
                assertControlsFit("$where, after answering")
                assertEquals("$where: the faders move apart", bank, faderSteps())
                if (state.curves.isEmpty()) {
                    assertWhole("$where, after answering", checkNotNull(find("Not quite") ?: find("Correct")))
                }
            }
        }
    }

    /** The level with the most answers or faders needs the most room. Mix balance is drawn with the fewest too. */
    private fun levelsToDraw(exercise: Exercise): List<Int> {
        val fullest = exercise.levels.maxBy { it.optionValues.size }.level
        return if (exercise.id == MIX_BALANCE) listOf(1, fullest) else listOf(fullest)
    }

    @Test
    fun `only a quiet line stands in for the first question while it loads`() {
        open(DYNAMICS)
        val texts = screen.textsRightAfter { screen.model.startSession() }
        assertTrue(state.busy)
        assertTrue(texts.toString(), "Loading the first question\u2026" in texts)
        assertTrue("End session" in texts)
        for (label in listOf("TRIAL", "A", "B", "Confirm answer", "What should I listen for?")) {
            assertFalse("$label in $texts", label in texts)
        }

        screen.act {}
        assertNotNull(find("Confirm answer"))
        assertNull(find("Loading the first question\u2026"))
    }

    @Test
    fun `the first question that fails to load can be tried again`() {
        for ((width, height) in SIZES) {
            SilentDevice.refusedRates += 48_000
            start(DYNAMICS, width = width, height = height)
            val message = checkNotNull(state.message)
            assertNotNull(find(message))
            assertNotNull(find("End session"))
            assertWhole("$width x $height", button("Try again"))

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

    /** The faders of Mix balance, without the output level below them. */
    private fun faders(): List<SemanticsNode> =
        if (state.faderNames.isEmpty()) emptyList() else screen.nodes().filter { it.isSlider }.dropLast(1)

    /** How far each fader is from the one above it. */
    private fun faderSteps(): List<Float> =
        faders().map { it.fullBounds.top }.zipWithNext { above, below -> below - above }

    /** The box around all answers, or around all faders with their names and figures. */
    private fun answerArea(): Rect {
        val rows = faders().map { it.fullBounds.center.y }
        val inRows = screen.nodes().filter { node ->
            (node.isSlider || node.texts.isNotEmpty()) && node.fullBounds.left > RAIL_WIDTH &&
                rows.any { it in node.fullBounds.top..node.fullBounds.bottom }
        }
        val all = (answers() + inRows).map { it.fullBounds }
        return Rect(all.minOf { it.left }, all.minOf { it.top }, all.maxOf { it.right }, all.maxOf { it.bottom })
    }

    /** The card with level, trial and score: the box around its first label. */
    private fun statusHeader(): Rect {
        val label = checkNotNull(find("LEVEL"))
        return generateSequence(label) { it.parent }.first { it.fullBounds.width > 300f }.fullBounds
    }

    /** Status, answers and main button below each other in the middle, 760 dp wide. */
    private fun assertOneColumn(where: String) {
        val main = screen.nodes().first { it.isButton && nameOf(it) in MAIN_BUTTONS }
        for (part in listOf(statusHeader(), answerArea(), main.fullBounds)) {
            assertEquals(where, (RAIL_WIDTH + screen.width) / 2f, part.center.x, 1f)
            assertEquals(where, 760f, part.width, 1f)
        }
        assertTrue(where, statusHeader().bottom < answerArea().top)
        assertTrue(where, answerArea().bottom < main.fullBounds.top)
    }

    private fun assertControlsFit(where: String) {
        val fixed = screen.nodes().filter { (it.isButton || it.isSlider) && nameOf(it) in FIXED_CONTROLS }
        // Play, the two or three versions, the main button, the output level and the action bar.
        assertTrue("$where: ${fixed.map(::nameOf)}", fixed.size in 7..8)
        for (control in fixed) assertWhole(where, control)

        val visible = controls() + fixed
        for (one in visible) for (other in visible) {
            if (one.id != other.id) {
                assertFalse(
                    "$where: ${one.texts} and ${other.texts} overlap",
                    one.boundsInRoot.overlaps(other.boundsInRoot),
                )
            }
        }
    }

    private fun assertWhole(where: String, node: SemanticsNode) {
        val window = Rect(0f, 0f, screen.width.toFloat(), screen.height.toFloat())
        val bounds = node.fullBounds
        assertEquals("$where: ${node.texts} is cut off", bounds, node.boundsInRoot)
        assertEquals("$where: ${node.texts} is outside the window", bounds, bounds.intersect(window))
    }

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
        const val MIX_BALANCE = "live-mix-balance"

        /** The one name all answers share in [nameOf]. */
        const val ANSWERS = "Answers"

        /** As large as the window becomes for a session, and about the smallest useful one. */
        val SIZES = listOf(1240 to 900, 1100 to 700)

        val MAIN_BUTTONS = setOf("Confirm answer", "Commit notch", "Commit mix", "Next trial", "Try again")

        /** What must never scroll: everything below the question, and the action bar. */
        val FIXED_CONTROLS = MAIN_BUTTONS + setOf(
            "Pause", "Play", "A", "B", "Correct", "Yours", "1", "2",
            "Output", "Different track", "End session",
        )

        const val RAIL_WIDTH = 75
        const val TITLE_HEIGHT = 57
    }
}
