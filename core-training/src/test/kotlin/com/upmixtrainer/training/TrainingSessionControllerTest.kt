package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingSessionControllerTest {

    private val tracks = (1..8).map { MaterialReference("p", "track-$it", "Track $it") }

    private var decodeCount = 0

    private fun material(reference: MaterialReference) = ProgramMaterial(
        metadata = MaterialMetadata(
            id = reference.externalId,
            title = Words.same(reference.title),
            source = "test",
            licence = "test",
            kind = MaterialKind.USER_IMPORT,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 2000,
            sampleRate = 48_000,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(48_000 * 2), 48_000),
    )

    private fun controller(questionCount: Int = 20) = TrainingSessionController(
        exercise = BandIdExercise(),
        pool = MaterialPool(tracks, kotlin.random.Random(31)),
        config = SessionConfig(questionCount = questionCount),
    )

    private suspend fun load(reference: MaterialReference): ProgramMaterial {
        decodeCount += 1
        return material(reference)
    }

    @Test
    fun `a session runs for the configured number of questions`() = runBlocking {
        val controller = controller(questionCount = 15)
        var asked = 0
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.answer(presentation.question.correctIndex, 500)
            asked += 1
        }
        assertEquals(15, asked)
        assertTrue(controller.isComplete)
    }

    @Test
    fun `questions rotate through the pool instead of repeating one track`() = runBlocking {
        val controller = controller(questionCount = 30)
        val heard = mutableSetOf<String>()
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            heard += presentation.material.metadata.id
            controller.answer(presentation.question.correctIndex, 300)
        }
        assertTrue("only ${heard.size} of 8 tracks were used", heard.size >= 6)
    }

    @Test
    fun `each track is decoded at most once per session`() = runBlocking {
        decodeCount = 0
        val controller = controller(questionCount = 40)
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.answer(presentation.question.correctIndex, 100)
        }
        assertTrue(
            "decoded $decodeCount times for 8 tracks; the cache is not working",
            decodeCount <= tracks.size,
        )
    }

    @Test
    fun `consecutive questions never reuse the same track`() = runBlocking {
        val controller = controller(questionCount = 30)
        var previous: String? = null
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            assertTrue(
                "the same track was used twice in a row",
                presentation.material.metadata.id != previous,
            )
            assertTrue("materialChanged should be set on every rotation", presentation.materialChanged)
            previous = presentation.material.metadata.id
            controller.answer(presentation.question.correctIndex, 100)
        }
    }

    @Test
    fun `playback starts at a different point each question`() = runBlocking {
        val controller = controller(questionCount = 20)
        val positions = mutableSetOf<Int>()
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            positions += presentation.material.loop.position
            controller.answer(presentation.question.correctIndex, 100)
        }
        assertTrue(
            "start offsets were not randomised: only ${positions.size} distinct positions",
            positions.size > 10,
        )
    }

    @Test
    fun `trial numbering runs from one to the session length`() = runBlocking {
        val controller = controller(questionCount = 12)
        val trials = mutableListOf<Int>()
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            trials += presentation.trial
            assertEquals(12, presentation.totalTrials)
            controller.answer(presentation.question.correctIndex, 100)
        }
        assertEquals((1..12).toList(), trials)
    }

    @Test
    fun `the summary reflects the answers given`() = runBlocking {
        val controller = controller(questionCount = 10)
        var answered = 0
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            // Alternate right and wrong so accuracy is predictable.
            val choice = if (answered % 2 == 0) {
                presentation.question.correctIndex
            } else {
                (presentation.question.correctIndex + 1) % presentation.question.options.size
            }
            controller.answer(choice, 250)
            answered += 1
        }
        val summary = controller.summary()
        assertEquals(10, summary.questionCount)
        assertEquals(5, summary.correctCount)
        assertEquals(0.5, summary.accuracy, 1e-9)
    }

    @Test
    fun `a single track pool still works`() = runBlocking {
        val controller = TrainingSessionController(
            exercise = LowpassIdExercise(),
            pool = MaterialPool(listOf(tracks.first())),
            config = SessionConfig(questionCount = 10),
        )
        var asked = 0
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.answer(presentation.question.correctIndex, 100)
            asked += 1
        }
        assertEquals(10, asked)
    }

    @Test
    fun `effects can be rebuilt for auditioning any option`() = runBlocking {
        val controller = controller(questionCount = 10)
        val presentation = controller.nextQuestion(::load)
        assertNotNull(presentation)
        for (option in presentation!!.question.options) {
            val effect = controller.auditionEffectFor(option.value, presentation.question, presentation.level)
            effect.prepare(REFERENCE_SAMPLE_RATE)
            val block = FloatArray(512 * 2) { 0.1f }
            effect.process(block, 512)
            assertTrue(block.all { it.isFinite() })
        }
    }

    @Test
    fun `nextQuestion returns null once the session is over`() = runBlocking {
        val controller = controller(questionCount = 10)
        repeat(10) {
            val presentation = controller.nextQuestion(::load)!!
            controller.answer(presentation.question.correctIndex, 100)
        }
        assertNull(controller.nextQuestion(::load))
    }
}
