package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Preparing a question must not run on the caller's thread.
 *
 * Both front ends drive the controller from their UI dispatcher. Preparing a
 * question decodes a file or synthesises a whole multi-part mix sample by
 * sample, and doing that inline blocked the UI: Android raised "Acuity is not
 * responding" and the desktop window froze, which merely looked like slow
 * loading.
 *
 * This pins the contract by running the controller on a single known thread
 * and asserting the heavy work happened somewhere else.
 */
class QuestionPreparationThreadTest {

    private val sampleRate = 48_000
    private val tracks = (1..6).map { MaterialReference("p", "track-$it", "Track $it") }

    private fun material(reference: MaterialReference) = ProgramMaterial(
        metadata = MaterialMetadata(
            id = reference.externalId,
            title = Words.same(reference.title),
            source = "test",
            licence = "test",
            kind = MaterialKind.USER_IMPORT,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 2000,
            sampleRate = sampleRate,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(sampleRate * 2), sampleRate),
    )

    @Test
    fun `loading happens off the calling thread`() {
        // A single-threaded dispatcher standing in for a UI thread: if the
        // load runs inline, it runs on this thread and the test sees it.
        val uiExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "fake-ui-thread") }
        val uiDispatcher = uiExecutor.asCoroutineDispatcher()

        try {
            val controller = TrainingSessionController(
                exercise = BandIdExercise(),
                pool = MaterialPool(tracks, kotlin.random.Random(4)),
                config = SessionConfig(questionCount = 10),
            )

            var loadThread: String? = null
            var callerThread: String? = null

            runBlocking {
                withContext(uiDispatcher) {
                    callerThread = Thread.currentThread().name
                    controller.nextQuestion { reference ->
                        loadThread = Thread.currentThread().name
                        material(reference)
                    }
                }
            }

            assertTrue(
                "the test did not actually run on the fake UI thread (was $callerThread)",
                callerThread?.startsWith("fake-ui-thread") == true,
            )
            assertNotNull("material was never loaded", loadThread)
            assertTrue(
                "material was loaded on the calling thread ($loadThread), which would " +
                    "freeze the interface",
                loadThread?.startsWith("fake-ui-thread") != true,
            )
        } finally {
            uiExecutor.shutdown()
        }
    }

    @Test
    fun `asking for a different take also stays off the calling thread`() {
        val uiExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "fake-ui-thread") }
        val uiDispatcher = uiExecutor.asCoroutineDispatcher()

        try {
            val controller = TrainingSessionController(
                exercise = BandIdExercise(),
                pool = MaterialPool(tracks, kotlin.random.Random(6)),
                config = SessionConfig(questionCount = 10),
            )

            var loadThread: String? = null
            runBlocking {
                withContext(uiDispatcher) {
                    controller.nextQuestion { material(it) }
                    controller.differentTake { reference ->
                        loadThread = Thread.currentThread().name
                        material(reference)
                    }
                }
            }

            assertNotNull("no material was loaded for the new take", loadThread)
            assertTrue(
                "the replacement take was loaded on the calling thread ($loadThread)",
                loadThread?.startsWith("fake-ui-thread") != true,
            )
        } finally {
            uiExecutor.shutdown()
        }
    }
}


