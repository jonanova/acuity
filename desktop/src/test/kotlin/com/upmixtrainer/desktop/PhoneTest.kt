package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.Words
import com.upmixtrainer.training.CategoryStatistics
import com.upmixtrainer.training.LevelStatistics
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
    ) {
        store = TrainerStore(folder.newFolder())
        store.saveSettings(TrainerSettings(rotationMode = "FOCUS", categoryId = id, questionCount = 50, sessionMode = mode.name))
        store.saveStatistics(statistics)
        phone = PhoneScreen(store, Language.ENGLISH, width, height)
    }

    private companion object {
        /** So many answers that the first one is hardly ever right twice. */
        const val MANY_ANSWERS = "cat03-band-id"
    }
}
