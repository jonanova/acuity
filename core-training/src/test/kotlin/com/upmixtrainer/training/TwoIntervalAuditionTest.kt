package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "First" and "Second" are numbers of presentations, not settings.
 *
 * Whichever of them is asked for after the answer, what plays is the version
 * that was asked about.
 */
class TwoIntervalAuditionTest {

    private val noise = PinkNoise.stereoBuffer(FRAMES)

    @Test
    fun `hearing an answer again plays the version that was asked about`() = runBlocking {
        val checked = mutableSetOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels.filter { exercise.taskTypeFor(it) == TaskType.DISCRIMINATE }) {
                for (compensate in listOf(true, false)) {
                    val controller = controller(exercise, level, compensate)
                    val presentation = controller.nextQuestion { silence(it) }!!
                    val question = presentation.question
                    assertTrue(question.isDiscrimination)
                    checked += exercise.id

                    val asked = played(question.effect)
                    assertFalse("${exercise.id} changes nothing", asked.contentEquals(noise))
                    for (option in question.options) {
                        val again = played(controller.auditionEffectFor(option.value, question, presentation.level))
                        assertArrayEquals("${exercise.id} level ${level.level}, ${option.label}", asked, again, 0f)
                    }
                }
            }
        }
        assertTrue("$checked", checked.size >= 9)
    }

    /** "Different track" relies on it: the effect of the question is in use by the audio thread. */
    @Test
    fun `the right answer, built anew, sounds like the question`() = runBlocking {
        for (exercise in CategoryRegistry.availableExercises.filterNot { it.suppliesOwnComparison }) {
            for (level in exercise.levels.filter { exercise.taskTypeFor(it) == TaskType.IDENTIFY }) {
                for (compensate in listOf(true, false)) {
                    val controller = controller(exercise, level, compensate)
                    val presentation = controller.nextQuestion { silence(it) }!!
                    val question = presentation.question
                    val anew = controller.auditionEffectFor(question.correctOption.value, question, presentation.level)
                    val where = "${exercise.id} level ${level.level}, compensated: $compensate"
                    assertNotSame(where, question.effect, anew)
                    assertArrayEquals(where, played(question.effect), played(anew), 0f)
                }
            }
        }
    }

    private fun played(effect: StereoEffect): FloatArray {
        effect.prepare(REFERENCE_SAMPLE_RATE)
        return noise.copyOf().also { effect.process(it, FRAMES) }
    }

    private fun controller(exercise: Exercise, level: LevelDefinition, compensate: Boolean) =
        TrainingSessionController(
            plan = FocusPlan(exercise.id),
            pool = MaterialPool(listOf(MaterialReference("p", "t", "Track"))),
            config = SessionConfig(questionCount = 10, compensateLevel = compensate),
            startLevels = mapOf(exercise.id to level.level),
        )

    private fun silence(reference: MaterialReference) = ProgramMaterial(
        metadata = MaterialMetadata(
            id = reference.externalId,
            title = Words.same(reference.title),
            source = "test",
            licence = "test",
            kind = MaterialKind.USER_IMPORT,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 1000,
            sampleRate = REFERENCE_SAMPLE_RATE,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(REFERENCE_SAMPLE_RATE * 2), REFERENCE_SAMPLE_RATE),
    )

    private companion object {
        /** A fifth of a second: enough for every echo and filter to show. */
        const val FRAMES = 9_600
    }
}
