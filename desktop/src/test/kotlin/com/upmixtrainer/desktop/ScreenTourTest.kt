package com.upmixtrainer.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.desktop.ui.PreferencePage
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.tr
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.RECORDINGS
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.AppLogo
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.FIRST
import com.upmixtrainer.training.Instructions
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.MixSetup
import com.upmixtrainer.training.SECOND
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
        checkLogo("about", AppInfo.NAME)

        wholeSession()
        screen.act { screen.model.navigateTo(Destination.PROGRESS) }
        visit("progress-after-a-session")
        screen.act { screen.model.startCalibration() }
        visit("calibration")
        screen.act { screen.model.confirmCalibrationLevel() }
        while (state.calibration != null) {
            visit("calibration-${state.calibration!!.stage}-${state.calibration!!.ear}")
            val asked = state.calibration!!.prompt
            while (state.calibration?.prompt == asked) screen.act { screen.model.answerCalibration(false) }
        }
        screen.act { screen.model.openPreferences() }
        visit("preferences-measured")

        assertNoProblems()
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
        assertNoProblems()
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
        assertNoProblems()
    }
}

abstract class Tour(private val language: Language, part: String) : ScreenTest() {

    private val pictures = File("build/screens/${language.code}/$part").apply { deleteRecursively() }
    protected val problems = mutableListOf<String>()

    /** The texts that are the same in both languages, with the screens they were seen on. */
    private val untranslated = mutableMapOf<String, String>()

    protected fun assertNoProblems() {
        assertEquals(problems.joinToString("\n"), 0, problems.size)
        val forgotten = untranslated.filterKeys { text -> text !in SAME_WORD && LETTERS.containsMatchIn(NAMES.fold(text) { left, name -> left.replace(name, "") }) }
        assertEquals("the same in both languages: $forgotten", 0, forgotten.size)
    }

    protected fun visit(name: String) {
        screen.savePicture(File(pictures, "${name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}.png"))
        switchLanguage(name)
        val all = screen.textNodes()
        for (text in all) {
            val layout = mutableListOf<TextLayoutResult>()
                .also { text.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }.first()
            val lines = 0 until layout.lineCount
            // Sizes are whole pixels, so up to one can be missing without a trace.
            // What is scrolled out of sight can be reached, but has to fit on its button all the same.
            val room = generateSequence(text.parent) { it.parent }.firstOrNull { it.isButton }?.fullBounds
            val hidden = when {
                !text.canScroll -> max(text.fullBounds.width - text.boundsInRoot.width, text.fullBounds.height - text.boundsInRoot.height)
                room != null -> text.fullBounds.run { maxOf(room.left - left, right - room.right, room.top - top, bottom - room.bottom) }
                else -> 0f
            }
            val missing = max(lines.maxOf { layout.getLineRight(it) - layout.getLineLeft(it) } - layout.size.width, layout.getLineBottom(lines.last) - layout.size.height)
            val written = layout.layoutInput.text.text.trimEnd()
            val seen = layout.getLineEnd(lines.last, visibleEnd = true)
            if (seen < written.length) problems += "$name: only \"${written.take(seen)}\" is left of \"$written\""
            if (max(hidden, missing) > 1) problems += "$name: ${text.texts} is cut off by ${max(hidden, missing)} pixels"
        }
        val texts = all.filterNot { it.canScroll }
        // These two lie over another screen.
        if (state.showPreferences || state.calibration != null) return
        checkLogo(name, AppInfo.NAME.uppercase())
        val paused = tr("Paused on ", "Pause bei ")
        val heard = texts.flatMap { it.texts }.filter { it.startsWith(tr("Now hearing ", "Du hörst: ")) || it.startsWith(paused) }
        if (state.inSession && heard.count { it.startsWith(paused) == state.isPaused } != 1) {
            problems += "$name: $heard, paused: ${state.isPaused}"
        }
        for ((i, one) in texts.withIndex()) for (other in texts.drop(i + 1)) {
            val shared = one.fullBounds.intersect(other.fullBounds)
            if (shared.width > 1 && shared.height > 1) problems += "$name: ${one.texts} and ${other.texts} overlap"
        }
    }

    /** Every text follows the setting at once, also in the middle of a question, and nothing else changes. */
    private fun switchLanguage(name: String) {
        val here = textsInSight()
        val before = state
        val other = Language.values().single { it != language }
        screen.act { screen.model.setLanguage(other) }
        val there = textsInSight()
        if (there.size != here.size) problems += "$name: ${here.size} texts, but ${there.size} in $other"
        for (text in here.intersect(there.toSet())) untranslated.putIfAbsent(text, name)
        if (state.copy(language = language) != before) problems += "$name: the session has changed with the language"
        screen.act { screen.model.setLanguage(language) }
        if (textsInSight() != here) problems += "$name: not the same after switching back"
    }

    private fun textsInSight(): List<String> = screen.nodes().filterNot { it.boundsInRoot.isEmpty }.flatMap { it.texts }

    /** The picture left of [title] is the logo of the icon files. */
    protected fun checkLogo(where: String, title: String) {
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
    protected fun window(height: Dp, store: TrainerStore) =
        TestScreen(2 * COMPACT_WIDTH.value.toInt(), 2 * (height.value.toInt() - 28), store, density = 2f, language = language)

    protected companion object {
        /** Higher than the longest page. */
        val PAGE_HEIGHT = 2600.dp

        /** Words that are the same in both languages. Everything here was looked at one by one. */
        val SAME_WORD = setOf(
            "ACUITY", "Acuity", "Language \u00B7 Sprache", "English \u00B7 Deutsch", "English", "Deutsch",
            "Pause", "OK", "EQ", "Mono", "Original", "Mix", "FADER", "Kick", "Snare", "Bass", "Percussion",
        )

        /** Songs and people. */
        val NAMES = BandSong.values().flatMap { listOf(it.title, it.artist) } + RECORDINGS.flatMap { listOf(it.artist, it.title.en.substringAfter(": ")) } + AppInfo.AUTHOR

        /** Figures and units are no words. */
        val LETTERS = Regex("(?!\\b(?:k?Hz|dB|ms|\u00B5s|ok|LUFS)\\b)\\b\\p{L}{2,}")

        val LOGO_COLOURS = AppLogo.steps(64).map { it.colour.toInt() }.toSet()
    }
}
