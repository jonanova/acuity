package com.upmixtrainer.training

import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.ProgramMaterial
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Twenty questions in a row, as a listener gets them: is it bearable? */
class SessionVarietyTest {

    @Test fun `no two questions in a row play the same passage`() {
        val provider = BuiltInSignalProvider()
        val decoded = HashMap<String, ProgramMaterial>()
        for (exercise in CategoryRegistry.availableExercises.filter { it !is MixBalanceExercise }) {
            val random = Random(7)
            val session = TrainingSessionController(
                FocusPlan(exercise.id), MaterialPool(BuiltInSignalProvider.SIGNALS, random), SessionConfig(questionCount = 20), random = random,
            )
            val heard = List(20) {
                val shown = runBlocking {
                    session.nextQuestion { track -> decoded.getOrPut(track.externalId) { provider.load(track, REFERENCE_SAMPLE_RATE) } }
                }!!
                if (shown.question.isMatch) session.answerMatch(shown.question.matchTarget!!, 500)
                else session.answer(if (random.nextInt(3) > 0) shown.question.correctIndex else 0, 500)
                val loop = shown.material.loop
                val start = loop.position
                val sound = FloatArray(PASSAGE_FRAMES * 2).also { loop.read(it, PASSAGE_FRAMES) }
                loop.seek(start)
                shown.material.metadata.title to sound.contentHashCode()
            }
            heard.zipWithNext().forEachIndexed { index, (a, b) -> assertNotEquals("${exercise.id}, questions ${index + 1} and ${index + 2}", a, b) }
            val fewest = when {
                exercise.suppliesOwnComparison -> 7 // Of nine.
                exercise.materialPreference == MaterialPreference.QUIET_MOMENTS -> 4 // Two recordings with two real pauses each.
                else -> 8
            }
            assertTrue("${exercise.id}: ${heard.distinct().size} passages in 20 questions", heard.distinct().size >= fewest)
        }
    }

    @Test fun `every number is written the same way, whatever the computer's language`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val labels = CategoryRegistry.availableExercises.flatMap { e -> e.levels.flatMap { l -> (l.optionValues.map(e::formatValue) + l.name).map { it.en } } }
            assertTrue(labels.filter { Regex("""\d,\d""") in it }.distinct().toString(), labels.none { Regex("""\d,\d""") in it })
        } finally {
            Locale.setDefault(before)
        }
    }

    private companion object {
        /** Enough to tell two passages apart. */
        const val PASSAGE_FRAMES = 4_800
    }
}
