package com.upmixtrainer.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.desktop.ui.PreferencePage
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.AppLogo
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.MixSetup
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Goes through every screen of the app at the size its window opens with.
 *
 * It checks what a program can check, and leaves a picture of each in
 * `build/screens`. Whether they look right only shows when somebody looks at
 * them, which `CLAUDE.md` asks for before anything is called done.
 */
class ScreenTourTest : ScreenTest() {

    private val pictures = File("build/screens").apply { deleteRecursively() }
    private val problems = mutableListOf<String>()

    @Test
    fun `every screen is whole and makes sense`() {
        screen = window(COMPACT_HEIGHT, TrainerStore(folder.newFolder()))
        visit("train")
        for (destination in listOf(Destination.PROGRESS, Destination.MANUAL)) {
            screen.act { screen.model.navigateTo(destination) }
            visit(destination.label)
        }
        screen.act { screen.model.navigateTo(Destination.TRAIN) }
        screen.act { screen.model.openPreferences() }
        for (page in PreferencePage.entries) {
            click(button(page.title))
            visit("preferences-${page.title}")
        }
        checkLogo("about", AppInfo.NAME)

        for (exercise in CategoryRegistry.availableExercises) {
            for (level in listOf(exercise.levels.first(), exercise.levels.last())) {
                closeScreen()
                val store = TrainerStore(folder.newFolder())
                store.saveSettings(TrainerSettings(rotationMode = "FOCUS", categoryId = exercise.id))
                store.saveStatistics(TrainingStatistics().recordLevel(exercise.id, level.level))
                screen = window(SESSION_HEIGHT, store)
                screen.act { screen.model.startSession() }
                val name = "${exercise.id}-level-${level.level}"
                visit(name)
                checkQuestion(name)
                val hints = state.keyHints
                screen.press(Key.One)
                if ("1-" in hints != (state.selectedIndex == 0)) problems += "$name: \"$hints\", but 1 selected ${state.selectedIndex}"
                // Louder as a whole: the balance stays as it is, and the marks have to follow.
                state.faderPositions.forEachIndexed { i, position -> screen.act { screen.model.setFader(i, position + 6.0) } }
                screen.press(Key.Enter)
                assertTrue("$name is not answered", state.revealAnswer)
                visit("$name-answered")
                checkAnswer(name)
            }
        }

        wholeSession()
        screen.act { screen.model.startCalibration() }
        visit("calibration")
        assertEquals(problems.joinToString("\n"), 0, problems.size)
    }

    /** The narrow header beside a plot with a long history, and what comes after the last question. */
    private fun wholeSession() {
        closeScreen()
        val store = TrainerStore(folder.newFolder())
        store.saveSettings(TrainerSettings(rotationMode = "FOCUS", categoryId = "live-room-modes", questionCount = 20, sessionMode = TrainingMode.TEST.name))
        screen = window(SESSION_HEIGHT, store)
        screen.act { screen.model.startSession() }
        while (state.trial < state.totalTrials) {
            screen.press(Key.One)
            screen.press(Key.Enter)
            screen.press(Key.Enter)
        }
        visit("session-last-trial")
        screen.press(Key.One)
        screen.press(Key.Enter)
        screen.press(Key.Enter)
        assertTrue("the session goes on", !state.inSession)
        visit("session-over")
        val result = "Your last session: ${state.correctCount} of 20 correct"
        if (find(result) == null) problems += "session-over: no \"$result\""
    }

    private fun visit(name: String) {
        screen.savePicture(File(pictures, "${name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}.png"))
        val texts = screen.textNodes().filterNot { it.canScroll }
        for (text in texts) {
            val layout = mutableListOf<TextLayoutResult>()
                .also { text.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }.first()
            val lines = 0 until layout.lineCount
            // Sizes are whole pixels, so up to one can be missing without a trace.
            val hidden = max(text.fullBounds.width - text.boundsInRoot.width, text.fullBounds.height - text.boundsInRoot.height)
            val missing = max(lines.maxOf(layout::getLineRight) - layout.size.width, layout.getLineBottom(lines.last) - layout.size.height)
            if (lines.any(layout::isLineEllipsized) || max(hidden, missing) > 1) {
                problems += "$name: ${text.texts} is cut off by ${max(hidden, missing)} pixels"
            }
        }
        // These two lie over another screen.
        if (state.showPreferences || state.calibration != null) return
        checkLogo(name, AppInfo.NAME.uppercase())
        val heard = texts.flatMap { it.texts }.filter { it.startsWith("Now hearing") || it.startsWith("Paused on") }
        if (state.inSession && heard.count { it.startsWith("Paused on") == state.isPaused } != 1) {
            problems += "$name: $heard, paused: ${state.isPaused}"
        }
        for ((i, one) in texts.withIndex()) for (other in texts.drop(i + 1)) {
            val shared = one.fullBounds.intersect(other.fullBounds)
            if (shared.width > 1 && shared.height > 1) problems += "$name: ${one.texts} and ${other.texts} overlap"
        }
    }

    /** What is asked, what can be answered and what the keys do belong together. */
    private fun checkQuestion(name: String) {
        val twoVersions = state.optionLabels == listOf("First", "Second")
        val asksWhichOne = "Which one, 1 or 2?" in state.instruction
        if (twoVersions != asksWhichOne) problems += "$name: \"${state.instruction}\" with the answers ${state.optionLabels}"
        if (twoVersions && state.curves.isNotEmpty()) problems += "$name: curves that are no answers"
    }

    /** The answer is in sight, and a fader is as far from its mark as the figure beside it says. */
    private fun checkAnswer(name: String) {
        val faders = state.faderNames.indices.filter { state.faderDeviationsDb != null }
        for (i in faders) {
            val mark = state.faderReferencePositions!![i]
            val offMark = MixSetup.decibelsOf(state.faderPositions[i]) - MixSetup.decibelsOf(mark)
            val figure = state.faderDeviationsDb!![i]
            // A mark at the end of the scale may belong beyond it.
            if (mark > 0.0 && mark < 100.0 && abs(offMark - figure) > 0.01) {
                problems += "$name: ${state.faderNames[i]} is $figure dB out and $offMark dB off its mark"
            }
        }
        if (faders.isNotEmpty() || state.optionLabels.isEmpty()) return
        val shown = screen.textNodes().filter { "CORRECT ANSWER" in it.texts && it.boundsInRoot.height > it.fullBounds.height - 2 }
        if (shown.size != 1) problems += "$name: the correct answer is out of sight"
    }

    /** The picture left of [title] is the logo of the icon files. */
    private fun checkLogo(where: String, title: String) {
        val name = screen.textNodes().last { title in it.texts }.fullBounds
        val background = screen.colourAt(name.left.toInt() - 2, name.top.toInt())
        val height = name.top.toInt() - 40..name.bottom.toInt() + 40
        val drawn = (name.left.toInt() - 100 until name.left.toInt()).flatMap { x -> height.map { y -> x to y } }
            .filter { (x, y) -> y > 0 && screen.colourAt(x, y) != background && screen.colourAt(x, y) in LOGO_COLOURS }
        val left = drawn.minOfOrNull { it.first } ?: return run { problems += "$where: no logo at \"$title\"" }
        val top = drawn.minOf { it.second }
        val steps = AppLogo.stepsIn(drawn.maxOf { it.first } - left + 1, drawn.maxOf { it.second } - top + 1)
        val wrong = steps.count { screen.colourAt(left + it.x + it.width / 2, top + it.y + it.height / 2) != it.colour.toInt() }
        if (steps.size != 14 || wrong > 0) problems += "$where: $wrong of ${steps.size} steps of the logo are wrong at \"$title\""
    }

    private val SemanticsNode.canScroll: Boolean
        get() = generateSequence(this) { it.parent }.any { SemanticsProperties.VerticalScrollAxisRange in it.config }

    /** The inside of the app's window as it opens, below the title bar of a Mac. */
    private fun window(height: Dp, store: TrainerStore) =
        TestScreen(2 * COMPACT_WIDTH.value.toInt(), 2 * (height.value.toInt() - 28), store, density = 2f)

    private companion object {
        val LOGO_COLOURS = AppLogo.steps(64).map { it.colour.toInt() }.toSet()
    }
}
