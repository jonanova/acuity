package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.MaterialAnalysis
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Whether every exercise has its tracks, and whether a session keeps to them. */
class MaterialChoiceTest {

    private val builtIn = BuiltInSignalProvider.SIGNALS
    private val own = MaterialReference("desktop-files", "own", "A song of the listener")

    /** The exercises that play the listener's or the built-in tracks. */
    private val drawing = CategoryRegistry.availableExercises.filter {
        !it.suppliesOwnComparison && it.buildMaterial(REFERENCE_SAMPLE_RATE, Random(1)) == null
    }

    private suspend fun load(reference: MaterialReference) = ProgramMaterial(
        metadata = MaterialMetadata(
            id = reference.externalId,
            title = reference.title,
            source = "test",
            licence = "test",
            kind = MaterialKind.USER_IMPORT,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 100,
            sampleRate = REFERENCE_SAMPLE_RATE,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(REFERENCE_SAMPLE_RATE / 5), REFERENCE_SAMPLE_RATE),
    )

    /** Every track a session of [exercise] plays, different takes included. */
    private fun played(exercise: Exercise, tracks: List<MaterialReference>): Set<String> = runBlocking {
        val controller = TrainingSessionController(exercise, MaterialPool(tracks, Random(3)))
        val ids = mutableSetOf<String>()
        repeat(40) {
            ids += controller.nextQuestion(::load)!!.material.metadata.id
            ids += controller.differentTake(::load)!!.metadata.id
        }
        ids
    }

    @Test
    fun `every exercise that plays a track from the pool says which ones suit it`() {
        val known = builtIn.map { it.externalId }.toSet()
        for (exercise in drawing) {
            val tracks = MaterialChoice.builtInFor(exercise.id)
            assertTrue("${exercise.id} has no entry in MaterialChoice", !tracks.isNullOrEmpty())
            assertEquals("${exercise.id} names unknown tracks", emptySet<String>(), tracks!! - known)
        }
        for (exercise in CategoryRegistry.availableExercises - drawing.toSet()) {
            assertNull("${exercise.id} brings its own material", MaterialChoice.builtInFor(exercise.id))
        }
    }

    @Test
    fun `a session plays the built-in tracks that suit the exercise, and no others`() {
        for (exercise in drawing) {
            assertEquals(exercise.id, MaterialChoice.builtInFor(exercise.id), played(exercise, builtIn))
        }
    }

    @Test
    fun `the listener's own tracks are played in every exercise`() {
        for (exercise in drawing) assertTrue(exercise.id, MaterialChoice.accepts(exercise, own))

        val width = StereoWidthExercise()
        val speech = builtIn.first { it.externalId == BuiltInSignalProvider.SPEECH }
        assertEquals(setOf("own"), played(width, listOf(speech, own)))
        // Nothing suitable was chosen, but it was the listener who chose.
        assertEquals(setOf("speech"), played(width, listOf(speech)))
    }

    @Test
    fun `noise and hum questions start where the programme pauses`() = runBlocking {
        val half = REFERENCE_SAMPLE_RATE * 16
        val samples = PinkNoise.stereoBuffer(half * 2)
        for (i in half * 2 until samples.size) {
            if (i / 2 % REFERENCE_SAMPLE_RATE > REFERENCE_SAMPLE_RATE * 7 / 10) samples[i] = 0f
        }
        Loudness.normaliseInPlace(samples)
        val song = ProgramMaterial(
            metadata = load(own).metadata,
            loop = LoopBuffer(samples, REFERENCE_SAMPLE_RATE),
            analysis = MaterialAnalysis.analyse(samples, REFERENCE_SAMPLE_RATE),
        )
        for (exercise in listOf(NoisyExercise(), HumExercise())) {
            val controller = TrainingSessionController(exercise, MaterialPool(listOf(own)))
            repeat(10) {
                val start = controller.nextQuestion { song }!!.material.loop.position
                assertTrue("${exercise.id} starts at $start, in the dense half", start >= half)
            }
        }
    }

    @Test
    fun `width is never asked on a mono track`() {
        val tracks = MaterialChoice.builtInFor("cat08-width")!!
        assertFalse(BuiltInSignalProvider.SPEECH in tracks)
        assertFalse(BuiltInSignalProvider.PINK_NOISE_MONO in tracks)
    }
}
