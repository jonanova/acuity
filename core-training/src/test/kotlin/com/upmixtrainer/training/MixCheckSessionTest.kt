package com.upmixtrainer.training

import com.upmixtrainer.dsp.MixPart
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

    @Test fun `the hint describes the fault that was there, not its opposite`() {
        fun hint(correct: MixFault, chosen: MixFault) = ListeningHints.forAnswer(MixCheckExercise(), correct.code, chosen.code)!!.listenFor.en
        val loud = hint(MixFault(MixPart.VOCALS, true), MixFault(MixPart.DRUMS, true))
        val quiet = hint(MixFault(MixPart.VOCALS, false), MixFault(MixPart.DRUMS, false))
        assertTrue(loud, "right in front of you" in loud)
        assertTrue(quiet, "try hard to understand" in quiet)
    }

    @Test fun `hints tell a wrong part from a wrong distance`() {
        val exercise = MixCheckExercise()
        val part = ListeningHints.forAnswer(exercise, correctValue = 1.0, chosenValue = 3.0)!!
        val distance = ListeningHints.forAnswer(exercise, correctValue = 4.0, chosenValue = 1.0)!!
        assertTrue(part.why!!.en.contains("You chose \"Drums\""))
        assertTrue(distance.why!!.en.contains("just after a word or a hit"))
    }
}
