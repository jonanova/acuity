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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Swapping the programme must not swap the question.
 *
 * The whole defence of a "different track" button is that it repairs
 * unsuitable material rather than hunting for an easier answer. If a swap
 * could change what is being asked, the button would be a way to reroll until
 * an easy question turned up, and every recorded score would be worthless.
 */
class DifferentTakeTest {

    private val sampleRate = 48_000
    private val tracks = (1..8).map { MaterialReference("p", "track-$it", "Track $it") }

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

    private suspend fun load(reference: MaterialReference): ProgramMaterial = material(reference)

    private fun controller(
        questionCount: Int = 10,
        from: List<MaterialReference> = tracks,
    ) = TrainingSessionController(
        exercise = BandIdExercise(),
        pool = MaterialPool(from, kotlin.random.Random(17)),
        config = SessionConfig(questionCount = questionCount),
    )

    @Test
    fun `a different take leaves the question and its answer alone`() = runBlocking {
        val controller = controller()
        val presentation = controller.nextQuestion(::load) ?: error("no question")

        val correctIndex = presentation.question.correctIndex
        val correctValue = presentation.question.correctOption.value
        val optionLabels = presentation.question.options.map { it.label }

        controller.differentTake(::load)
        controller.differentTake(::load)

        // The originally correct answer is still the correct answer.
        val result = controller.answer(correctIndex, 500)
        assertTrue("swapping material changed which answer was right", result.answered.isCorrect)
        assertEquals(correctValue, result.answered.question.correctOption.value, 0.0)
        assertEquals(optionLabels, result.answered.question.options.map { it.label })
    }

    @Test
    fun `a different take does not consume a trial`() = runBlocking {
        // Otherwise a listener repairing bad material would be shortening
        // their own session as a penalty for it.
        val controller = controller(questionCount = 10)
        var asked = 0
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.differentTake(::load)
            controller.answer(presentation.question.correctIndex, 400)
            asked += 1
        }
        assertEquals(10, asked)
    }

    @Test
    fun `swaps are counted so a run can be read honestly`() = runBlocking {
        val controller = controller()
        assertEquals(0, controller.takeChanges)

        controller.nextQuestion(::load)
        controller.differentTake(::load)
        controller.differentTake(::load)
        controller.differentTake(::load)

        assertEquals(3, controller.takeChanges)
    }

    @Test
    fun `a track that plays is left alone when the same one comes next`() = runBlocking {
        // With one track it always is the same. Moving it would be heard as a
        // jump, and would mix up the loudness that is measured on it.
        val controller = controller(from = tracks.take(1))
        val first = controller.nextQuestion(::load) ?: error("no question")
        val playing = first.material.loop
        playing.seek(12_345)

        val other = controller.differentTake(::load) ?: error("no material")
        assertEquals("a different take", 12_345, playing.position)

        other.loop.seek(23_456)
        controller.answer(first.question.correctIndex, 500)
        controller.nextQuestion(::load)
        assertEquals("the next question", 23_456, other.loop.position)
    }

    @Test
    fun `a swap before any question does nothing`() = runBlocking {
        val controller = controller()
        assertEquals(null, controller.differentTake(::load))
        assertEquals(0, controller.takeChanges)
    }
}
