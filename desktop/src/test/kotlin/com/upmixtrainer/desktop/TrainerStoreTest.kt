package com.upmixtrainer.desktop

import com.upmixtrainer.language.Words
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.AnsweredQuestion
import com.upmixtrainer.training.AnswerOption
import com.upmixtrainer.training.Question
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TaskType
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import com.upmixtrainer.dsp.BypassEffect
import com.upmixtrainer.media.MaterialDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrainerStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun store() = TrainerStore(folder.root)

    private fun answer(correctLabel: String, chosenLabel: String, level: Int = 1): AnsweredQuestion {
        val options = listOf(
            AnswerOption(1.0, Words.same(correctLabel), "1"),
            AnswerOption(2.0, Words.same(chosenLabel), "2"),
        )
        val question = Question(
            index = 0,
            taskType = TaskType.IDENTIFY,
            options = options,
            correctIndex = 0,
            effect = BypassEffect,
            level = level,
            materialDifficulty = MaterialDifficulty.EASY,
        )
        val chosenIndex = if (correctLabel == chosenLabel) 0 else 1
        return AnsweredQuestion(question, chosenIndex, 750, if (chosenIndex == 0) 1.0 else 0.0)
    }

    private fun summary(categoryId: String, answers: List<AnsweredQuestion>) = SessionSummary(
        exerciseId = categoryId,
        mode = TrainingMode.TEST,
        answers = answers,
        startLevel = 1,
        endLevel = 3,
        highestLevel = 3,
    )

    @Test
    fun `settings survive a restart`() {
        val settings = TrainerSettings(
            trackPaths = listOf("C:/music/a.wav", "C:/music/b.flac"),
            lastFolder = "C:/music",
            categoryId = "cat06-interchannel-level",
            rotationMode = "FOCUS",
            mixedCategoryIds = listOf("cat01-lowpass", "cat03-band-id"),
            questionCount = 35,
            compensateLevel = false,
            outputTrimDb = -14.0,
        )
        store().saveSettings(settings)

        // A brand new store, as if the application had been restarted.
        assertEquals(settings, store().loadSettings())
    }

    @Test
    fun `statistics survive a restart`() {
        val statistics = TrainingStatistics()
            .record(summary("cat03-band-id", listOf(answer("A", "A"), answer("A", "B"))))
            .record(summary("cat01-lowpass", listOf(answer("1 kHz", "1 kHz"))))

        store().saveStatistics(statistics)
        val reloaded = store().loadStatistics()

        assertEquals(3, reloaded.totalQuestions)
        assertEquals(2, reloaded.totalCorrect)
        assertEquals(1, reloaded.totalWrong)
        assertEquals(2, reloaded.categories.size)
        assertEquals(statistics, reloaded)
    }

    @Test
    fun `a missing file yields defaults rather than an error`() {
        assertEquals(TrainerSettings(), store().loadSettings())
        assertEquals(TrainingStatistics(), store().loadStatistics())
    }

    @Test
    fun `a corrupt file is set aside and defaults are used`() {
        File(folder.root, "settings.json").writeText("{ this is not json")

        // Must not throw: a bad file cannot be allowed to stop the app starting.
        assertEquals(TrainerSettings(), store().loadSettings())
        assertTrue(
            "the corrupt file should be kept for diagnosis",
            File(folder.root, "settings.json.bad").isFile,
        )
    }

    @Test
    fun `an unknown field from a newer version is ignored`() {
        File(folder.root, "settings.json").writeText(
            """{ "questionCount": 42, "somethingFromTheFuture": true }""",
        )
        assertEquals(42, store().loadSettings().questionCount)
    }

    @Test
    fun `saving twice leaves no temporary files behind`() {
        val store = store()
        store.saveSettings(TrainerSettings(questionCount = 11))
        store.saveSettings(TrainerSettings(questionCount = 12))

        val leftovers = folder.root.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("temporary files were left behind: $leftovers", leftovers.isEmpty())
        assertEquals(12, store.loadSettings().questionCount)
    }

    @Test
    fun `statistics accumulate across sessions rather than replacing`() {
        val store = store()
        var statistics = store.loadStatistics()

        repeat(3) {
            statistics = statistics.record(
                summary("cat03-band-id", listOf(answer("A", "A"), answer("A", "B"))),
            )
            store.saveStatistics(statistics)
            statistics = store.loadStatistics()
        }

        val category = statistics.forCategory("cat03-band-id")!!
        assertEquals(3, category.sessions)
        assertEquals(6, category.questions)
        assertEquals(3, category.correct)
        assertEquals(3, category.wrong)
    }

    @Test
    fun `resume level comes back after a restart`() {
        val store = store()
        store.saveStatistics(
            TrainingStatistics().record(summary("cat03-band-id", listOf(answer("A", "A")))),
        )
        assertEquals(3, store.loadStatistics().resumeLevel("cat03-band-id"))
        assertEquals(1, store.loadStatistics().resumeLevel("never-played"))
    }

    @Test
    fun `a level reached mid-session survives an abrupt exit`() {
        // Levels used to be written only when a session finished, so closing
        // the window part way through threw away every promotion earned in it.
        val store = store()
        store.saveStatistics(store.loadStatistics().recordLevel("cat03-band-id", 5))

        // Nothing else was recorded: no session, no answers.
        val reloaded = store.loadStatistics()
        assertEquals(5, reloaded.resumeLevel("cat03-band-id"))
        assertEquals(5, reloaded.forCategory("cat03-band-id")!!.bestLevel)
    }

    @Test
    fun `recording a level does not invent accuracy history`() {
        val statistics = TrainingStatistics().recordLevel("cat03-band-id", 4)
        assertEquals(0, statistics.totalQuestions)
        assertEquals(0, statistics.totalSessions)
        assertEquals(4, statistics.resumeLevel("cat03-band-id"))
    }

    @Test
    fun `a level drop is remembered but the best level is not lost`() {
        val statistics = TrainingStatistics()
            .recordLevel("cat03-band-id", 6)
            .recordLevel("cat03-band-id", 3)
        val category = statistics.forCategory("cat03-band-id")!!
        assertEquals("should resume where the listener actually is", 3, category.lastLevel)
        assertEquals("the best level reached is still history", 6, category.bestLevel)
    }

    @Test
    fun `confusions are preserved so coaching survives a restart`() {
        val store = store()
        store.saveStatistics(
            TrainingStatistics().record(
                summary("cat03-band-id", listOf(answer("100 Hz boost", "3.15 kHz boost"))),
            ),
        )
        val confusions = store.loadStatistics().forCategory("cat03-band-id")!!.topConfusions()
        assertEquals(1, confusions.size)
        assertEquals("100 Hz boost", confusions.single().correctLabel)
        assertEquals("3.15 kHz boost", confusions.single().chosenLabel)
    }
}


