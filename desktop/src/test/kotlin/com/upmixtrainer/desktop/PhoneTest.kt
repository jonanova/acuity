package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.Words
import com.upmixtrainer.training.Calibration
import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.EarRange
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.LevelStatistics
import com.upmixtrainer.training.LowpassIdExercise
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.math.abs

/** The Android app does what the manual says about it. The listener's hands and ears are here, the phone is not. */
class PhoneTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var store: TrainerStore
    private lateinit var phone: PhoneScreen

    @After
    fun close() = phone.close()

    @Test
    fun `the help in a session leads back to the running question`() {
        start("live-room-modes")
        phone.answer()
        phone.next()
        val question = phone.state
        val page = checkNotNull(Manual.forCategory("live-room-modes")).title.en

        for (wayBack in listOf<() -> Unit>(phone::goBack, { phone.tap("\u2039 Back to the question") }, { phone.tap("TRAIN") })) {
            phone.tap("What should I listen for?")
            assertNotNull(phone.find(page))
            assertNull(phone.find(question.instruction.en))
            assertTrue("the music has stopped", phone.engine.isRunning)
            wayBack()
            assertNotNull(phone.find(question.instruction.en))
            assertEquals(question.trial, phone.state.trial)
            assertTrue(phone.app.state.value.inSession)
        }
    }

    @Test
    fun `a question can be answered on a phone that lies on its side`() {
        open("cat13-dynamics", width = 740, height = 320)
        phone.tap("Start session")
        val question = phone.state
        assertNotNull(phone.find(question.instruction.en))
        val middle = Offset(740f, 320f)
        phone.scroll(middle, 3f)
        phone.tap(question.optionLabels.first().en)
        phone.scroll(middle, 100f)
        phone.tap("Confirm answer")
        assertTrue(phone.state.revealAnswer)
        phone.scroll(middle, 100f)
        phone.tap("Next question")
        assertEquals(2, phone.state.trial)
        assertNotNull("the new question does not start at its top", phone.find(phone.state.instruction.en))
    }

    @Test
    fun `the manual opens at its contents after the help was read`() {
        start("live-room-modes")
        phone.tap("What should I listen for?")
        phone.goBack()
        phone.tap("MANUAL")
        assertNotNull(phone.find(Manual.sections.first().title.en))
        // From here the way back is to the contents, not to the question.
        phone.tap(Manual.sections.first().title.en)
        assertNotNull(phone.find("\u2039 Contents"))
        phone.goBack()
        assertNotNull(phone.find(Manual.sections.first().title.en))
        assertNull(phone.find("What should I listen for?"))
    }

    @Test
    fun `the preferences can be reached with letters of every size`() {
        for (letters in listOf(1f, 1.3f, 2f)) for (language in Language.values()) {
            phone = PhoneScreen(TrainerStore(folder.newFolder()), language, letters = letters)
            val gear = checkNotNull(phone.find(Words("Preferences", "Einstellungen").inLanguage(language)))
            assertEquals("$language, $letters", Size(96f, 96f), gear.fullBounds.size)
            assertEquals("$language, $letters", gear.fullBounds, gear.boundsInRoot)
            close()
        }
        open("live-room-modes")
        phone.tap("Preferences")
        assertTrue(phone.app.state.value.showPreferences)
    }

    @Test
    fun `each channel check is heard where it says`() {
        open("live-room-modes")
        phone.act { phone.app.openPreferences() }
        assertFalse(phone.engine.isRunning)
        for (check in ChannelCheck.entries) {
            phone.tap(check.label.en)
            assertTrue(phone.engine.isRunning)
            val (left, right) = phone.engine.heard().toList().chunked(2) { it[0] to it[1] }.unzip()
            val loudest = (left + right).maxOf(::abs)
            assertTrue("$check is silent", loudest > 0.01f)
            fun assertSame(what: String, one: List<Float>, other: List<Float>) =
                assertArrayEquals("$check: $what", one.toFloatArray(), other.toFloatArray(), loudest / 1000)
            val silence = left.map { 0f }
            when (check) {
                ChannelCheck.LEFT_ONLY -> assertSame("right is silent", silence, right)
                ChannelCheck.RIGHT_ONLY -> assertSame("left is silent", silence, left)
                ChannelCheck.MONO -> assertSame("both are the same", left, right)
                ChannelCheck.OUT_OF_PHASE -> assertSame("one is the other upside down", left, right.map { -it })
            }
            assertNotNull("$check: nothing tells what to expect", phone.find(check.expectation.en))
        }
        // Another tap on the one that plays.
        phone.tap(ChannelCheck.OUT_OF_PHASE.label.en)
        assertFalse(phone.engine.isRunning)
    }

    @Test
    fun `a channel check ends with the preferences`() {
        open("live-room-modes")
        phone.act { phone.app.openPreferences() }
        phone.tap(ChannelCheck.MONO.label.en)
        phone.tap("Done")
        assertFalse(phone.engine.isRunning)
    }

    @Test
    fun `a question goes on after a channel check`() {
        start("live-room-modes")
        val before = phone.state
        phone.act { phone.app.openPreferences() }
        phone.tap(ChannelCheck.LEFT_ONLY.label.en)
        assertTrue(phone.engine.heard().withIndex().all { (i, sample) -> i % 2 == 0 || sample == 0f })
        phone.goBack()

        assertTrue(phone.engine.isRunning)
        assertTrue("still the check", phone.engine.heard().withIndex().any { (i, sample) -> i % 2 == 1 && sample != 0f })
        assertEquals(before, phone.state)
        assertNotNull(phone.find(before.instruction.en))
    }

    @Test
    fun `the calibration finds out what each ear hears, and it is kept`() {
        open("live-room-modes")
        openHearing()
        assertNotNull(phone.find(ListeningProfile.untested().describe().en))
        val left = EarRange(31.5, 14_000.0)
        val right = EarRange(63.0, 8000.0)
        assertEquals("two edges for each ear", 4, calibrate(left, right).distinctBy { (sides, hz) -> sides to (hz > 1000) }.size)

        assertFalse("still playing", phone.engine.isRunning)
        assertNotNull(phone.find("You hear: Left 31.5 Hz to 14 kHz, right 63 Hz to 8 kHz (your ears differ)"))
        scrollTo(Calibration.EARS_DIFFER.en)
        // As it is when the app is opened again.
        phone.close()
        phone = PhoneScreen(store, Language.ENGLISH)
        assertEquals(left to right, phone.app.state.value.profile.run { this.left to this.right })
        assertNotNull(phone.find("You hear: 31.5 Hz \u2013 14 kHz"))

        openHearing()
        phone.tap("Delete")
        assertFalse(store.loadSettings().profile.isCalibrated)
        assertNotNull(phone.find(ListeningProfile.untested().describe().en))
    }

    @Test
    fun `speakers are measured with both ears at once`() {
        open("live-room-modes")
        openHearing()
        phone.tap(Calibration.SPEAKERS.en)
        assertFalse(store.loadSettings().profile.perEar)
        val range = EarRange(40.0, 12_500.0)
        assertEquals("sides that played", setOf(true to true), calibrate(range, range).map { it.first }.toSet())
        assertNotNull(phone.find("You hear: 40 Hz to 12.5 kHz"))
        assertEquals(range to range, store.loadSettings().profile.run { left to right })
    }

    @Test
    fun `nobody is asked about tones that the calibration found missing`() {
        val exercise = LowpassIdExercise()
        val top = exercise.levels.last()
        open(exercise.id, TrainingStatistics().recordLevel(exercise.id, top.level))
        fun offered() = phone.state.optionLabels.also { phone.act(phone.training::stop); phone.act(phone.app::sessionEnded) }
        fun labels(values: List<Double>) = values.map(exercise::formatValue)

        phone.tap("Start session")
        assertEquals("before", labels(top.optionValues).toSet(), offered().toSet())
        openHearing()
        val range = EarRange(20.0, 10_000.0)
        calibrate(range, range)
        phone.goBack()
        phone.tap("Start session")
        val heard = top.optionValues.filter { it <= 10_000 }
        assertTrue("nothing to leave out", heard.size in 3 until top.optionValues.size)
        assertEquals("after", labels(heard).toSet(), offered().toSet())
    }

    @Test
    fun `a question goes on after a calibration`() {
        start("live-room-modes")
        val before = phone.state
        val everything = EarRange()
        for ((name, end) in mapOf<String, () -> Unit>(
            "cancelled" to { phone.tap("Cancel") },
            "gone back" to { phone.goBack() },
            "finished" to { while (phone.state.calibration != null) answerTone(everything, everything) },
        )) {
            openHearing()
            phone.tap(Calibration.start(phone.app.state.value.profile).en)
            phone.tap("This is comfortable")
            assertTrue("$name: no tone on the left alone", heardTone().let { it.first == (true to false) })
            end()
            // Back where it was started, not at the top of the page.
            assertNotNull(name, phone.find(Calibration.PURPOSE.en))
            phone.goBack()
            assertTrue(name, phone.engine.isRunning)
            assertEquals("$name: still the tone", true to true, heardTone().first)
            assertEquals(name, before, phone.state)
            assertNotNull(name, phone.find(before.instruction.en))
        }
    }

    @Test
    fun `a calibration waits while the app is out of sight`() {
        open("live-room-modes")
        openHearing()
        phone.tap("Start measuring")
        phone.tap("This is comfortable")
        phone.tap("I hear nothing")
        val before = heardTone()
        val step = phone.state.calibration
        phone.act(phone.training::leaveScreen)
        assertFalse(phone.engine.isRunning)
        phone.act(phone.training::returnToScreen)
        assertTrue(phone.engine.isRunning)
        assertEquals(before, heardTone())
        assertEquals(step, phone.state.calibration)
        phone.goBack()
        assertFalse(phone.engine.isRunning)
    }

    /** At its rate 20 kHz would come out as 2 kHz, which everybody hears. */
    @Test
    fun `a song with a low sample rate does not make the highest tones deeper`() {
        open("cat13-dynamics", songs = listOf(writeSteadyTone(File(folder.root, "low.wav"), sampleRate = 22_050)))
        phone.tap("Start session")
        assertEquals(22_050, phone.engine.sampleRate)
        openHearing()
        phone.tap("Start measuring")
        phone.tap("This is comfortable")
        assertTrue("${phone.engine.sampleRate}", phone.engine.sampleRate > 2 * 20_000)
        assertEquals(20_000.0, heardTone().second, 0.0)
        phone.tap("Cancel")
        assertEquals("the question goes on at another speed", 22_050, phone.engine.sampleRate)
        assertTrue(phone.engine.isRunning)

        phone.act { phone.training.toggleCheck(ChannelCheck.MONO) }
        phone.act(phone.training::leaveScreen)
        assertFalse("sound while the app is out of sight", phone.engine.isRunning)
        phone.act(phone.training::returnToScreen)
        assertTrue(phone.engine.isRunning)
        assertEquals("the question goes on at another speed", 22_050, phone.engine.sampleRate)
    }

    @Test
    fun `a calibration takes the place of a channel check`() {
        open("live-room-modes")
        openHearing()
        phone.act { phone.training.toggleCheck(ChannelCheck.LEFT_ONLY) }
        phone.tap("Start measuring")
        assertEquals("still the check", true to true, heardTone().first)
        phone.tap("Cancel")
        assertNull(phone.state.activeCheck)
        assertFalse(phone.engine.isRunning)
    }

    @Test
    fun `the calibration can be done with letters of every size and on the side`() {
        for ((width, height, letters) in listOf(Triple(360, 740, 1.3f), Triple(360, 740, 2f), Triple(740, 320, 1f), Triple(740, 320, 1.3f))) {
            for (language in Language.entries) {
                phone = PhoneScreen(TrainerStore(folder.newFolder()), language, width, height, letters)
                phone.act { phone.training.startCalibration(phone.app.state.value.profile, phone.app::saveProfile) }
                phone.act(phone.app::openPreferences)
                fun check(vararg buttons: Words) = buttons.forEach { button ->
                    val where = "$language, $width x $height, $letters: ${button.en}"
                    val node = checkNotNull(phone.find(button.inLanguage(language))) { "$where is not there" }
                    assertEquals("$where is cut off", node.fullBounds, node.boundsInRoot)
                    assertTrue("$where is only ${node.size.height / 2} dp high", node.size.height >= 2 * 40)
                }
                check(Calibration.LEVEL_IS_SET, Calibration.CANCEL)
                phone.tap(Calibration.LEVEL_IS_SET.inLanguage(language))
                check(Calibration.HEARD, Calibration.NOT_HEARD, Calibration.CANCEL)
                close()
            }
        }
        open("live-room-modes")
    }

    @Test
    fun `what to listen for comes only after a mistake`() {
        start("cat13-dynamics", mode = TrainingMode.PRACTICE)
        val seen = mutableSetOf<Boolean>()
        while (seen.size < 2) {
            assertNull("before the answer", phone.find("LISTEN FOR"))
            phone.answer()
            assertEquals("wrong: ${phone.isWrong}", phone.isWrong, phone.find("LISTEN FOR") != null)
            seen += phone.isWrong
            assertTrue("only $seen in 20 questions", phone.state.trial < 20)
            phone.next()
        }
    }

    @Test
    fun `the way to the next level is shown`() {
        start("cat13-dynamics")
        assertNotNull(phone.find("0 of 3 correct in a row"))
        do {
            assertTrue("no right answer in 20 questions", phone.state.trial < 20)
            if (phone.state.revealAnswer) phone.next()
            phone.answer()
        } while (phone.isWrong)
        assertNotNull(phone.find("1 of 3 correct in a row"))
    }

    @Test
    fun `a new level of a test is saved at once, one of practice is not`() {
        for (mode in listOf(TrainingMode.TEST, TrainingMode.PRACTICE)) {
            start(MANY_ANSWERS, level = 8, mode = mode)
            while (phone.state.levelChange == null) {
                assertTrue("no new level in 20 questions", phone.state.trial < 20)
                if (phone.state.revealAnswer) phone.next()
                phone.answer()
            }
            val reached = phone.state.level
            assertTrue("$reached", reached != 8)
            assertNotNull(phone.find(checkNotNull(phone.state.levelChange).en))
            // As it is when the app is closed now, in the middle of the session.
            assertEquals("$mode", if (mode.isRecorded) reached else 8, store.loadStatistics().resumeLevel(MANY_ANSWERS))
            close()
        }
        start(MANY_ANSWERS)
    }

    @Test
    fun `progress tells how often every level was right`() {
        val category = CategoryStatistics(
            MANY_ANSWERS, sessions = 1, questions = 8, correct = 5,
            levels = listOf(LevelStatistics(1, 4, 3), LevelStatistics(2, 4, 2)),
        )
        open("live-room-modes", TrainingStatistics(listOf(category)))
        phone.tap("PROGRESS")
        val texts = phone.nodes().flatMap { it.texts }
        assertEquals(
            listOf("L1", Words.percent(0.75).en, "L2", Words.percent(0.5).en),
            texts.dropWhile { it != "Hit rate on every level" }.drop(1).take(4),
        )
    }

    /** Opens Preferences and scrolls to the calibration. */
    private fun openHearing() {
        phone.act(phone.app::openPreferences)
        scrollTo("Start measuring", Calibration.DELETE.en)
    }

    /** Scrolls down until one of [texts] is in sight. */
    private fun scrollTo(vararg texts: String) {
        var turns = 0
        while (texts.none { phone.find(it) != null }) {
            assertTrue("there is no ${texts.toList()}", turns++ < 40)
            phone.scroll(Offset(360f, 900f), 1f)
        }
    }

    /** Goes through the calibration with these ears. Returns every tone that was played, and on which sides. */
    private fun calibrate(left: EarRange, right: EarRange): List<Pair<Pair<Boolean, Boolean>, Double>> {
        phone.tap(Calibration.start(phone.app.state.value.profile).en)
        assertNotNull(phone.find("Set a comfortable volume"))
        assertEquals("noise on both sides", true to true, heardTone().first)
        phone.tap("This is comfortable")
        return buildList { while (phone.state.calibration != null) add(answerTone(left, right)) }
    }

    /** Answers as somebody with these ears does, by the sound alone. The screen has to say the same as the sound. */
    private fun answerTone(left: EarRange, right: EarRange): Pair<Pair<Boolean, Boolean>, Double> {
        val tone = heardTone()
        val (sides, hz) = tone
        val ear = if (sides.first && sides.second) "Both" else if (sides.first) "Left" else "Right"
        assertNotNull("$tone", phone.find("$ear: can you hear this tone?"))
        assertNotNull("$tone", phone.find(ThirdOctave.format(hz).en))
        assertEquals("$tone", sides, isLit("L") to isLit("R"))
        phone.tap(if (sides.first && left.canHear(hz) || sides.second && right.canHear(hz)) "I can hear it" else "I hear nothing")
        return tone
    }

    private fun isLit(side: String): Boolean = checkNotNull(phone.find(side)).fullBounds.run {
        phone.colourAt(left.toInt() - 6, center.y.toInt()) == AcuityColours.Accent.toArgb()
    }

    /** Whether the left and the right side play, and the tone in Hz, which is one of those the calibration has. */
    private fun heardTone(): Pair<Pair<Boolean, Boolean>, Double> {
        val sound = phone.engine.heard(blocks = 100)
        val sides = List(2) { side -> sound.filterIndexed { i, _ -> i % 2 == side } }
        val (left, right) = sides.map { side -> side.any { abs(it) > 0.001f } }
        val waves = (if (left) sides[0] else sides[1]).zipWithNext().count { (one, next) -> one < 0 && next >= 0 }
        val hz = waves * phone.engine.sampleRate / (sound.size / 2.0)
        return (left to right) to (ListeningProfile.HIGH_TEST_FREQUENCIES + ListeningProfile.LOW_TEST_FREQUENCIES).minBy { abs(it - hz) }
    }

    private fun start(id: String, level: Int = 1, mode: TrainingMode = TrainingMode.TEST) {
        open(id, TrainingStatistics().recordLevel(id, level), mode)
        phone.tap("Start session")
        assertEquals(1, phone.state.trial)
    }

    private fun open(
        id: String,
        statistics: TrainingStatistics = TrainingStatistics(),
        mode: TrainingMode = TrainingMode.TEST,
        width: Int = 360,
        height: Int = 740,
        songs: List<File> = emptyList(),
    ) {
        store = TrainerStore(folder.newFolder())
        store.saveSettings(TrainerSettings(rotationMode = "FOCUS", categoryId = id, questionCount = 50, sessionMode = mode.name))
        store.saveStatistics(statistics)
        phone = PhoneScreen(store, Language.ENGLISH, width, height, songs = songs)
    }

    private companion object {
        /** So many answers that the first one is hardly ever right twice. */
        const val MANY_ANSWERS = "cat03-band-id"
    }
}
