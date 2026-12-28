package com.upmixtrainer.desktop

import com.upmixtrainer.app.ui.Destination
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.CalibrationStage
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Goes through every screen of the Android app, as [ScreenTourTest] does with
 * the desktop. The letters are those of the computer, not of the phone.
 */
class PhoneTourTest : PhoneTour(Language.ENGLISH)
class GermanPhoneTourTest : PhoneTour(Language.GERMAN)

abstract class PhoneTour(private val language: Language) {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var phone: PhoneScreen
    private lateinit var report: TourReport

    @After
    fun close() {
        if (::phone.isInitialized) phone.close()
    }

    @Test
    fun `every screen is whole and makes sense`() {
        report = TourReport(language, "android/app")
        open(TrainerStore(folder.newFolder()), HIGH)
        visit("train")
        report.checkLogo("train", phone, AppInfo.NAME.uppercase())
        phone.act { phone.app.openPreferences() }
        visit("preferences")
        phone.act { phone.app.navigateTo(Destination.PROGRESS) }
        visit("progress")

        wholeSession(TrainingMode.TEST)
        visit("session-over")
        phone.act { phone.app.navigateTo(Destination.PROGRESS) }
        visit("progress-after-a-session")
        report.assertNoProblems()
    }

    /** Each step in every shape of phone, and what is said about the result. The left ear hears less than the right one. */
    @Test
    fun `the calibration is whole and makes sense`() {
        report = TourReport(language, "android/calibration")
        for ((shape, open) in mapOf(
            "" to { open(TrainerStore(folder.newFolder())) },
            "on-its-side-" to { open(TrainerStore(folder.newFolder()), height = 320, width = USUAL) },
            "large-letters-" to { open(TrainerStore(folder.newFolder()), letters = 1.5f) },
        )) {
            open()
            measure { visit("$shape$it") }
        }

        for (perEar in listOf(true, false)) {
            val store = TrainerStore(folder.newFolder())
            open(store)
            phone.act { phone.app.setPerEarCalibration(perEar) }
            measure {}
            open(store, HIGH)
            val name = if (perEar) "headphones" else "speakers"
            visit("measured-with-$name-train")
            phone.act { phone.app.openPreferences() }
            visit("measured-with-$name-preferences")
            open(store, HIGH, letters = 1.5f)
            phone.act { phone.app.openPreferences() }
            visit("large-letters-measured-with-$name-preferences")
        }
        report.assertNoProblems()
    }

    private fun measure(eachStep: (name: String) -> Unit) {
        phone.act { phone.app.openPreferences() }
        phone.act { phone.training.startCalibration(phone.app.state.value.profile, phone.app::saveProfile) }
        eachStep("volume")
        phone.act { phone.training.confirmCalibrationLevel() }
        while (true) {
            val step = phone.state.calibration ?: break
            eachStep("${step.ear}-${step.stage}")
            val misses = if (step.ear.left && step.stage == CalibrationStage.HIGH_END) 6 else 2
            repeat(misses) { phone.act { phone.training.answerCalibration(false) } }
            phone.act { phone.training.answerCalibration(true) }
        }
    }

    /** Every exercise at its first and last level, before and after a mistake. */
    @Test
    fun `every question is whole and makes sense`() {
        report = TourReport(language, "android/sessions")
        for (exercise in CategoryRegistry.availableExercises) for (level in listOf(exercise.levels.first(), exercise.levels.last())) {
            val store = store(exercise.id, TrainingMode.TEST)
            store.saveStatistics(TrainingStatistics().recordLevel(exercise.id, level.level))
            open(store)
            begin()
            val name = "${exercise.id}-level-${level.level}"
            visit(name)

            // The help is about this exercise, and leads back to this question.
            phone.tap(tr("What should I listen for?", "Worauf soll ich achten?"))
            val page = checkNotNull(Manual.forCategory(exercise.id)).title.text
            if (phone.find(page) == null) report += "$name: the help does not show \"$page\""
            phone.goBack()
            if (phone.find(phone.state.instruction.text) == null) report += "$name: the way back from the help does not lead to the question"

            phone.answer()
            while (!phone.isWrong) {
                assertTrue("$name: ${phone.state.trial} right answers in a row", phone.state.trial < 20)
                phone.next()
                phone.answer()
            }
            visit("$name-answered")
            val verdict = checkNotNull(phone.state.feedback).text
            if (phone.find(verdict) == null) report += "$name: \"$verdict\" is not in sight"
        }
        report.assertNoProblems()
    }

    /** From top to bottom in one picture. */
    @Test
    fun `every page of the manual can be read as a whole`() {
        report = TourReport(language, "android/manual")
        open(TrainerStore(folder.newFolder()), HIGH)
        phone.act { phone.app.navigateTo(Destination.MANUAL) }
        visit("contents")
        for (section in Manual.sections) {
            phone.tap(section.title.text)
            visit(section.id)
            val end = section.blocks.last().texts.last().text
            val last = phone.textNodes().lastOrNull { node -> node.texts.any { it.endsWith(end) } }
            if (last == null || last.fullBounds != last.boundsInRoot) report += "${section.id}: does not end with \"$end\""
            phone.goBack()
        }
        report.assertNoProblems()
    }

    private fun visit(name: String) {
        report.visit(name, phone, setLanguage = phone.app::setLanguage)
        for (button in phone.nodes().filter { it.isButton && !it.boundsInRoot.isEmpty }) {
            val size = button.fullBounds.size / 2f
            if (size.minDimension < FINGER) report += "$name: ${button.texts} is only ${size.width.toInt()} by ${size.height.toInt()} dp"
        }
    }

    private fun wholeSession(mode: TrainingMode) {
        open(store("live-room-modes", mode), HIGH)
        begin()
        while (phone.app.state.value.inSession) {
            phone.answer()
            phone.next()
        }
    }

    private fun store(categoryId: String, mode: TrainingMode) = TrainerStore(folder.newFolder()).apply {
        saveSettings(TrainerSettings(rotationMode = "FOCUS", categoryId = categoryId, questionCount = 20, sessionMode = mode.name))
    }

    private fun open(store: TrainerStore, height: Int = USUAL, width: Int = 360, letters: Float = 1f) {
        close()
        phone = PhoneScreen(store, language, width, height, letters)
    }

    private fun begin() = phone.tap(tr("Start session", "Training starten"))

    private companion object {
        /** What a phone of the usual shape leaves an app, in dp. */
        const val USUAL = 740

        /** Smaller buttons are hard to hit, in dp. */
        const val FINGER = 30

        /** Higher than the longest page. */
        const val HIGH = 5000
    }
}
