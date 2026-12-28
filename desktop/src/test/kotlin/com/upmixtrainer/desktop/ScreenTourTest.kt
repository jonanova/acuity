package com.upmixtrainer.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.desktop.ui.PreferencePage
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.Ear
import com.upmixtrainer.training.FIRST
import com.upmixtrainer.training.Instructions
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.MixSetup
import com.upmixtrainer.training.SECOND
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Goes through every screen of the app at the size its window opens with.
 *
 * It checks what a program can check, and leaves a picture of each in
 * `build/screens`. Whether they look right only shows when somebody looks at
 * them, which `CLAUDE.md` asks for before anything is called done.
 */
class ScreenTourTest : ScreenTour(Language.ENGLISH)

/** German is longer, so what fits in English may not fit here. */
class GermanScreenTourTest : ScreenTour(Language.GERMAN)

class SessionTourTest : SessionTour(Language.ENGLISH)
class GermanSessionTourTest : SessionTour(Language.GERMAN)

class ManualTourTest : ManualTour(Language.ENGLISH)
class GermanManualTourTest : ManualTour(Language.GERMAN)

/** Everything but the questions and the pages of the manual. */
abstract class ScreenTour(language: Language) : Tour(language, "app") {

    @Test
    fun `every screen is whole and makes sense`() {
        screen = window(COMPACT_HEIGHT, TrainerStore(folder.newFolder()))
        visit("train")
        for (destination in listOf(Destination.PROGRESS, Destination.MANUAL)) {
            screen.act { screen.model.navigateTo(destination) }
            visit(destination.label.en)
        }
        screen.act { screen.model.navigateTo(Destination.TRAIN) }
        screen.act { screen.model.openPreferences() }
        for (page in PreferencePage.entries) {
            click(button(page.title.text))
            visit("preferences-${page.title.en}")
        }
        problems.checkLogo("about", screen, AppInfo.NAME)

        wholeSession()
        screen.act { screen.model.navigateTo(Destination.PROGRESS) }
        visit("progress-after-a-session")
        screen.act { screen.model.startCalibration() }
        visit("calibration")
        screen.act { screen.model.confirmCalibrationLevel() }
        while (true) {
            val step = state.calibration ?: break
            visit("calibration-${step.stage}-${step.ear}")
            // The right ear hears everything, the left one next to nothing.
            while (state.calibration?.run { stage to ear } == step.stage to step.ear) {
                screen.act { screen.model.answerCalibration(step.ear == Ear.RIGHT) }
            }
        }
        screen.act { screen.model.openPreferences() }
        click(button(PreferencePage.HEARING.title.text))
        visit("preferences-measured")

        problems.assertNoProblems()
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
        val result = tr("Your last session: ${state.correctCount} of 20 correct", "Dein letztes Training: ${state.correctCount} von 20 richtig")
        if (find(result) == null) problems += "session-over: no \"$result\""
    }
}

/** Every exercise at its first and last level, before and after the answer. */
abstract class SessionTour(language: Language) : Tour(language, "sessions") {

    @Test
    fun `every question is whole and makes sense`() {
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
        problems.assertNoProblems()
    }

    /** What is asked, what can be answered and what the keys do belong together. */
    private fun checkQuestion(name: String) {
        val twoVersions = state.optionLabels == listOf(FIRST, SECOND)
        val asksWhichOne = state.instruction == Instructions.TWO_INTERVALS
        if (twoVersions != asksWhichOne) problems += "$name: \"${state.instruction.en}\" with the answers ${state.optionLabels}"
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
        val shown = screen.textNodes().filter { tr("CORRECT ANSWER", "RICHTIGE ANTWORT") in it.texts && it.boundsInRoot.height > it.fullBounds.height - 2 }
        if (shown.size != 1) problems += "$name: the correct answer is out of sight"
    }
}

abstract class ManualTour(language: Language) : Tour(language, "manual") {

    /** The page behind "What should I listen for?" of every exercise, from top to bottom in one picture. */
    @Test
    fun `every page of the manual can be read as a whole`() {
        screen = window(PAGE_HEIGHT, TrainerStore(folder.newFolder()))
        screen.act { screen.model.navigateTo(Destination.MANUAL) }
        for (section in Manual.sections) {
            click(button(section.title.text))
            visit(section.id)
            val end = section.blocks.last().texts.last().text
            val last = screen.textNodes().lastOrNull { node -> node.texts.any { it.endsWith(end) } }
            if (last == null) problems += "${section.id}: does not end with \"$end\"" else assertWhole(section.id, last)
        }
        problems.assertNoProblems()
    }
}

abstract class Tour(private val language: Language, part: String) : ScreenTest() {

    protected val problems = TourReport(language, part)

    protected fun visit(name: String) {
        // These two lie over another screen.
        val overAnother = state.showPreferences || state.calibration != null
        val before = state
        problems.visit(name, screen, overAnother, screen.model::setLanguage)
        if (state != before) problems += "$name: the session has changed with the language"
        if (overAnother) return
        problems.checkLogo(name, screen, AppInfo.NAME.uppercase())
        val paused = tr("Paused on ", "Pause bei ")
        val heard = screen.textNodes().filterNot { it.canScroll }.flatMap { it.texts }
            .filter { it.startsWith(tr("Now hearing ", "Du hörst: ")) || it.startsWith(paused) }
        if (state.inSession && heard.count { it.startsWith(paused) == state.isPaused } != 1) {
            problems += "$name: $heard, paused: ${state.isPaused}"
        }
    }

    /** The inside of the app's window as it opens, below the title bar of a Mac. */
    protected fun window(height: Dp, store: TrainerStore) =
        TestScreen(2 * COMPACT_WIDTH.value.toInt(), 2 * (height.value.toInt() - 28), store, density = 2f, language = language)

    protected companion object {
        /** Higher than the longest page. */
        val PAGE_HEIGHT = 2600.dp
    }
}
