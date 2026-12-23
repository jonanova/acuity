package com.upmixtrainer.training

import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MixCheckSessionTest {
    private val track = MaterialReference("test", "1", "A song")
    private fun controller(exercise: Exercise) =
        TrainingSessionController(exercise, MaterialPool(listOf(track), Random(1)), SessionConfig(questionCount = 10))
    private val refuse: suspend (MaterialReference) -> ProgramMaterial = { error("the user's song was loaded") }

    @Test fun `a question arrives with both versions and never loads the user's song`() = runBlocking {
        val controller = controller(MixCheckExercise())
        val shown = controller.nextQuestion(refuse)!!
        val comparison = shown.comparison!!
        assertSame(comparison.reference, shown.material)
        assertEquals(
            comparison.reference.loop.loopFrames,
            comparison.version(shown.question.correctValue!!).loopFrames,
        )
        assertTrue(controller.answer(shown.question.correctIndex, 500).answered.isCorrect)
    }

    @Test fun `a different track is refused`() = runBlocking {
        val controller = controller(MixCheckExercise())
        controller.nextQuestion(refuse)
        assertNull(controller.differentTake(refuse))
        assertEquals(0, controller.takeChanges)
    }

    @Test fun `hints tell a wrong direction from a wrong part`() {
        val exercise = MixCheckExercise()
        val direction = ListeningHints.forAnswer(exercise, correctValue = 1.0, chosenValue = -1.0)!!
        val distance = ListeningHints.forAnswer(exercise, correctValue = 4.0, chosenValue = -1.0)!!
        assertTrue(direction.why!!.contains("the other way round"))
        assertTrue(distance.why!!.contains("Distance has two causes"))
    }
}
