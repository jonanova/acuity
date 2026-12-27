package com.upmixtrainer.desktop

import com.upmixtrainer.desktop.audio.DesktopAudioEngine
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import com.upmixtrainer.desktop.ui.DesktopUiState
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingStatistics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.Executors

/**
 * What the listener can still do when a question cannot be loaded, on the real
 * model and engine with a [SilentDevice].
 */
class FailedQuestionTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** The model expects to be called on one thread, as the window does it. */
    private val ui = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val engine = DesktopAudioEngine()
    private lateinit var model: DesktopTrainerModel
    private val state: DesktopUiState get() = model.state.value
    private var held: RandomAccessFile? = null

    @Before
    fun useSilentDevice() = SilentDevice.use()

    @After
    fun stopEngine() {
        held?.close()
        engine.stop()
        ui.close()
    }

    @Test
    fun `a first question that cannot be read can be tried again`() {
        val track = tone("tone.wav")
        open(track)
        val away = File(folder.root, "away.wav")
        track.renameTo(away)
        firstQuestionCanBeTriedAgain { away.renameTo(track) }
    }

    @Test
    fun `a first question whose track cannot be opened can be tried again`() {
        val track = tone("tone.wav")
        open(track)
        lock(track)
        firstQuestionCanBeTriedAgain { unlock(track) }
    }

    @Test
    fun `a first question without an audio output can be tried again`() {
        open(tone("tone.wav"))
        SilentDevice.refusedRates += 48_000
        firstQuestionCanBeTriedAgain { SilentDevice.refusedRates.clear() }
    }

    @Test
    fun `a first question that fails in an unforeseen way can be tried again`() {
        open(tone("tone.wav"))
        SilentDevice.refusedRates += 48_000
        SilentDevice.refusal = { IllegalStateException("unforeseen") }
        firstQuestionCanBeTriedAgain { SilentDevice.refusedRates.clear() }
    }

    private fun firstQuestionCanBeTriedAgain(repair: () -> Unit) {
        act { model.startSession() }
        assertNotNull(state.message)

        // The question behind the message was never seen, so nothing may score it.
        repeat(3) {
            act { model.select(it) }
            act { model.confirmOrContinue() }
        }
        assertEquals(0, state.answeredCount)
        assertFalse(state.revealAnswer)
        assertNotNull(state.message)

        repair()
        assertTrue(state.canContinue)
        act { model.confirmOrContinue() }
        assertEquals(1, state.trial)
        assertNull(state.message)
        answer()
        assertEquals(1, state.answeredCount)
    }

    @Test
    fun `the answered question stays usable after an unreadable track`() {
        val missing = tone("missing.wav")
        open(missing, tone("tone.wav"))
        missing.delete()
        answeredQuestionSurvivesFailedLoads()
    }

    @Test
    fun `the answered question stays usable after the output fails`() {
        open(tone("other rate.wav", sampleRate = 44_100), tone("tone.wav"))
        SilentDevice.refusedRates += 44_100
        answeredQuestionSurvivesFailedLoads()
    }

    @Test
    fun `the answered question stays usable after an unforeseen failure`() {
        open(tone("other rate.wav", sampleRate = 44_100), tone("tone.wav"))
        SilentDevice.refusedRates += 44_100
        SilentDevice.refusal = { IllegalStateException("unforeseen") }
        answeredQuestionSurvivesFailedLoads()
    }

    @Test
    fun `a different track that cannot be opened leaves the question as it was`() {
        val locked = tone("locked.wav")
        open(locked, tone("tone.wav"))
        lock(locked)
        act { model.startSession() }
        if (state.trial == 0) act { model.confirmOrContinue() }

        act { model.useDifferentTake() }
        assertEquals("\"locked\" could not be read.", state.message?.en)
        assertEquals("tone", state.nowPlaying.en)
        assertFalse(state.canContinue)
        answer()
        assertEquals(1, state.answeredCount)
    }

    @Test
    fun `a load that fails after its session ended does not touch the next session`() {
        val track = tone("tone.wav")
        open(track)
        val away = File(folder.root, "away.wav")
        track.renameTo(away)

        runBlocking(ui) {
            model.startSession()
            // Queued behind the load, so by now the load is running. Its failure
            // has to wait for this thread, and arrives in the next session.
            launch {
                Thread.sleep(200)
                model.endSession()
                away.renameTo(track)
                model.startSession()
            }
        }
        await { it.trial == 1 && !it.busy }
        assertFalse(state.canContinue)
        assertNull(state.message)
    }

    /**
     * Of two tracks the pool never takes one twice in a row, so with one of them
     * unusable every other load fails. Some of those failures fall on a change
     * of category, where the session is already one category ahead of the screen.
     */
    private fun answeredQuestionSurvivesFailedLoads() {
        act { model.startSession() }
        if (state.trial == 0) act { model.confirmOrContinue() }

        repeat(40) { round ->
            assertEquals(round + 1, state.trial)
            answer()
            val correct = levelOf { model.auditionCorrect() }
            val chosen = levelOf { model.auditionChosen() }
            val help = helpPage()

            act { model.confirmOrContinue() }
            assertNotNull("this load was meant to fail", state.message)
            val where = "round $round, ${state.categoryTitle}"
            assertEquals(where, correct, levelOf { model.auditionCorrect() }, 0.002)
            assertEquals(where, chosen, levelOf { model.auditionChosen() }, 0.002)
            assertEquals(where, help, helpPage())
            assertEquals(round + 1, state.answeredCount)

            act { model.confirmOrContinue() }
        }
    }

    private fun open(vararg tracks: File) {
        val store = TrainerStore(folder.newFolder())
        store.saveSettings(
            TrainerSettings(
                trackPaths = tracks.map { it.path },
                rotationMode = "MIXED",
                mixedCategoryIds = listOf("dyn-level-match", "cat01-lowpass"),
                questionCount = 50,
            ),
        )
        store.saveStatistics(TrainingStatistics().recordLevel("dyn-level-match", 2))
        model = DesktopTrainerModel(CoroutineScope(SupervisorJob() + ui), engine, store = store)
        await { it.tracks.size == tracks.size }
    }

    /**
     * Leaves [track] in its place, where nobody can read it. Windows has no such
     * right to take away, but keeps others out of a file that somebody holds.
     */
    private fun lock(track: File) {
        track.setReadable(false)
        if (track.canRead()) held = RandomAccessFile(track, "rw").also { it.channel.lock() }
        assertTrue("the test can still read it", runCatching { track.readBytes() }.isFailure)
    }

    private fun unlock(track: File) {
        held?.close()
        track.setReadable(true)
    }

    private fun answer() = act {
        model.select(0)
        model.submit()
    }

    private fun levelOf(replay: () -> Unit): Double {
        act(replay)
        return SilentDevice.level()
    }

    private fun helpPage(): String? {
        act { model.openHelpForCurrentCategory() }
        return state.helpSectionId
    }

    /** Runs [block] as a key press or click would, and waits for a load it started. */
    private fun act(block: () -> Unit) {
        runBlocking(ui) { block() }
        await { !it.busy }
    }

    private fun await(ready: (DesktopUiState) -> Boolean) = runBlocking {
        withTimeout(30_000) { model.state.first(ready) }
    }

    private fun tone(name: String, sampleRate: Int = 48_000): File =
        writeSteadyTone(File(folder.root, name), sampleRate)
}
