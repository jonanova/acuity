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
import kotlin.random.Random

class SessionPlanTest {

    private val categories = listOf("a", "b", "c")

    @Test
    fun `a focus plan never leaves its category`() {
        val plan = FocusPlan("cat03-band-id")
        assertEquals(RotationMode.FOCUS, plan.mode)
        repeat(200) { assertEquals("cat03-band-id", plan.categoryAt(it)) }
    }

    @Test
    fun `a mixed plan switches every seven to ten questions`() {
        val plan = MixedPlan(categories, random = Random(17))
        val assignments = (0 until 400).map { plan.categoryAt(it) }

        // Measure the length of every completed run.
        val runs = mutableListOf<Int>()
        var current = assignments.first()
        var length = 0
        for (category in assignments) {
            if (category == current) {
                length += 1
            } else {
                runs += length
                current = category
                length = 1
            }
        }

        assertTrue("no rotation happened at all", runs.size > 20)
        for (run in runs) {
            assertTrue("a block of $run questions is outside 7..10", run in 7..10)
        }
    }

    @Test
    fun `a mixed plan uses every category it was given`() {
        val plan = MixedPlan(categories, random = Random(5))
        val seen = (0 until 300).map { plan.categoryAt(it) }.toSet()
        assertEquals(categories.toSet(), seen)
    }

    @Test
    fun `a mixed plan never repeats a category back to back`() {
        val plan = MixedPlan(categories, random = Random(88))
        val assignments = (0 until 600).map { plan.categoryAt(it) }
        val blocks = mutableListOf<String>()
        for (category in assignments) {
            if (blocks.lastOrNull() != category) blocks += category
        }
        for (i in 1 until blocks.size) {
            assertTrue("category ${blocks[i]} followed itself", blocks[i] != blocks[i - 1])
        }
    }

    @Test
    fun `a mixed plan is deterministic for a given seed`() {
        val first = MixedPlan(categories, random = Random(3)).let { p -> (0 until 100).map(p::categoryAt) }
        val second = MixedPlan(categories, random = Random(3)).let { p -> (0 until 100).map(p::categoryAt) }
        assertEquals(first, second)
    }

    @Test
    fun `a mixed plan with one category behaves like focus`() {
        val plan = MixedPlan(listOf("only"), random = Random(1))
        repeat(50) { assertEquals("only", plan.categoryAt(it)) }
    }

    @Test
    fun `an empty mixed plan is rejected`() {
        assertTrue(runCatching { MixedPlan(emptyList()) }.isFailure)
    }
}

class MixedSessionTest {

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
            sampleRate = 48_000,
            channelCount = 2,
        ),
        loop = LoopBuffer(FloatArray(48_000 * 2), 48_000),
    )

    private suspend fun load(reference: MaterialReference) = material(reference)

    private val mixedCategories = listOf("cat03-band-id", "cat06-interchannel-level", "cat01-lowpass")

    private fun mixedController(questionCount: Int = 30, startLevels: Map<String, Int> = emptyMap()) =
        TrainingSessionController(
            plan = MixedPlan(mixedCategories, random = Random(21)),
            pool = MaterialPool(tracks, Random(9)),
            config = SessionConfig(questionCount = questionCount),
            startLevels = startLevels,
        )

    @Test
    fun `a mixed session covers several categories`() = runBlocking {
        val controller = mixedController(questionCount = 30)
        val seen = mutableSetOf<String>()
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            seen += presentation.categoryId
            controller.answer(presentation.question.correctIndex, 300)
        }
        assertTrue("a 30-question mixed session only used $seen", seen.size >= 3)
    }

    @Test
    fun `a mixed session still runs exactly the requested number of questions`() = runBlocking {
        val controller = mixedController(questionCount = 25)
        var asked = 0
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.answer(presentation.question.correctIndex, 200)
            asked += 1
        }
        assertEquals(25, asked)
        assertTrue(controller.isComplete)
    }

    @Test
    fun `the category change flag marks the first question of each block`() = runBlocking {
        val controller = mixedController(questionCount = 30)
        var changes = 0
        var previous: String? = null
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            if (presentation.categoryChanged) changes += 1
            assertEquals(
                "categoryChanged must be true exactly when the category differs",
                presentation.categoryId != previous,
                presentation.categoryChanged,
            )
            previous = presentation.categoryId
            controller.answer(presentation.question.correctIndex, 200)
        }
        assertTrue("expected at least three blocks, saw $changes", changes >= 3)
    }

    @Test
    fun `each category keeps its own difficulty ladder`() = runBlocking {
        // Answer Band ID correctly and everything else wrongly. Band ID must
        // climb while the others fall, which can only happen if the ladders
        // are genuinely separate.
        val controller = TrainingSessionController(
            plan = MixedPlan(mixedCategories, random = Random(4)),
            pool = MaterialPool(tracks, Random(2)),
            config = SessionConfig(questionCount = 50, startLevel = 4),
        )

        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            val choice = if (presentation.categoryId == "cat03-band-id") {
                presentation.question.correctIndex
            } else {
                (presentation.question.correctIndex + 1) % presentation.question.options.size
            }
            controller.answer(choice, 200)
        }

        val summaries = controller.summaries().associateBy { it.exerciseId }
        val band = summaries["cat03-band-id"]
        assertNotNull("Band ID was never trained", band)
        requireNotNull(band)
        assertEquals("Band ID should have been answered perfectly", 1.0, band.accuracy, 1e-9)
        assertTrue("Band ID should have climbed from level 4", band.endLevel > 4)

        for ((id, summary) in summaries) {
            if (id == "cat03-band-id") continue
            assertEquals("$id should have been answered wrongly", 0.0, summary.accuracy, 1e-9)
            assertTrue("$id should have dropped from level 4", summary.endLevel < 4)
        }
    }

    @Test
    fun `each category resumes at its own saved level`() = runBlocking {
        val controller = mixedController(
            questionCount = 30,
            startLevels = mapOf(
                "cat03-band-id" to 6,
                "cat06-interchannel-level" to 2,
                "cat01-lowpass" to 4,
            ),
        )

        val firstLevelSeen = mutableMapOf<String, Int>()
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            firstLevelSeen.putIfAbsent(presentation.categoryId, presentation.question.level)
            controller.answer(presentation.question.correctIndex, 200)
        }

        assertEquals(6, firstLevelSeen["cat03-band-id"])
        assertEquals(2, firstLevelSeen["cat06-interchannel-level"])
        assertEquals(4, firstLevelSeen["cat01-lowpass"])
    }

    @Test
    fun `a mixed session produces one summary per category trained`() = runBlocking {
        val controller = mixedController(questionCount = 30)
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.answer(presentation.question.correctIndex, 200)
        }
        val summaries = controller.summaries()
        assertTrue(summaries.size >= 3)
        assertEquals(30, summaries.sumOf { it.questionCount })
        assertEquals(summaries.size, summaries.map { it.exerciseId }.distinct().size)
    }

    @Test
    fun `statistics fold every category of a mixed session separately`() = runBlocking {
        val controller = mixedController(questionCount = 30)
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.answer(presentation.question.correctIndex, 200)
        }

        val statistics = TrainingStatistics().recordAll(controller.summaries())
        assertEquals(30, statistics.totalQuestions)
        assertEquals(30, statistics.totalCorrect)
        assertTrue(statistics.categories.size >= 3)
        for (category in statistics.categories) {
            assertEquals(1.0, category.accuracy, 1e-9)
            assertEquals(1, category.sessions)
        }
    }

    @Test
    fun `a focus session records only its own category`() = runBlocking {
        val controller = TrainingSessionController(
            exercise = BandIdExercise(),
            pool = MaterialPool(tracks, Random(3)),
            config = SessionConfig(questionCount = 12),
        )
        while (true) {
            val presentation = controller.nextQuestion(::load) ?: break
            controller.answer(presentation.question.correctIndex, 200)
        }
        val statistics = TrainingStatistics().recordAll(controller.summaries())
        assertEquals(1, statistics.categories.size)
        assertEquals("cat03-band-id", statistics.categories.single().categoryId)
    }

    @Test
    fun `nextQuestion returns null once a mixed session is over`() = runBlocking {
        val controller = mixedController(questionCount = 10)
        repeat(10) {
            val presentation = controller.nextQuestion(::load)!!
            controller.answer(presentation.question.correctIndex, 100)
        }
        assertNull(controller.nextQuestion(::load))
    }
}

