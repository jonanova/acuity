package com.upmixtrainer.training

import com.upmixtrainer.dsp.BypassEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class ListeningProfileTest {

    private val restricted = ListeningProfile(
        name = "Old earbuds",
        left = EarRange(80.0, 10_000.0),
        right = EarRange(80.0, 10_000.0),
        calibratedEpochMs = 1,
    )

    @Test
    fun `an uncalibrated profile restricts nothing`() {
        val profile = ListeningProfile.untested()
        assertTrue(!profile.isCalibrated)
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels) {
                assertEquals(level, ProfileFilter.apply(level, exercise, profile))
            }
        }
    }

    @Test
    fun `a restricted profile removes options that cannot be heard`() {
        val exercise = LowpassIdExercise()
        val level = exercise.levels.last()
        val filtered = ProfileFilter.apply(level, exercise, restricted)

        assertTrue("nothing was filtered", filtered.optionValues.size < level.optionValues.size)
        assertTrue(
            "an inaudible option survived",
            filtered.optionValues.all { restricted.canHear(abs(it)) },
        )
    }

    @Test
    fun `band ID polarity is respected when filtering`() {
        // Options are signed to encode boost or cut, so the magnitude is what
        // has to be compared against the profile.
        val exercise = BandIdExercise()
        val level = exercise.levels.first { level ->
            level.optionValues.any { it < 0 } && level.optionValues.any { it > 0 }
        }
        val filtered = ProfileFilter.apply(level, exercise, restricted)
        assertTrue(filtered.optionValues.all { restricted.canHear(abs(it)) })
        assertTrue("cuts should survive too", filtered.optionValues.any { it < 0 })
        assertTrue("boosts should survive too", filtered.optionValues.any { it > 0 })
    }

    @Test
    fun `non frequency exercises are left alone`() {
        // Narrowing a pan ladder because someone cannot hear 16 kHz would make
        // no sense.
        val exercises = listOf(
            InterchannelLevelExercise(),
            StereoWidthExercise(),
            DynamicsExercise(),
        )
        for (exercise in exercises) {
            for (level in exercise.levels) {
                assertEquals(level, ProfileFilter.apply(level, exercise, restricted))
            }
        }
    }

    @Test
    fun `a very narrow profile never collapses a ladder`() {
        // Better a guessable question than no question at all: a profile that
        // would leave too few options is ignored rather than applied.
        val extreme = ListeningProfile(
            name = "Broken",
            left = EarRange(900.0, 1100.0),
            right = EarRange(900.0, 1100.0),
            calibratedEpochMs = 1,
        )
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels) {
                val filtered = ProfileFilter.apply(level, exercise, extreme)
                val acceptable = filtered.optionValues.size >= ListeningProfile.MINIMUM_OPTIONS ||
                    filtered.optionValues.size == level.optionValues.size
                assertTrue(
                    "${exercise.id} level ${level.level} was cut from " +
                        "${level.optionValues.size} to ${filtered.optionValues.size} options",
                    acceptable,
                )
                assertTrue(
                    "${exercise.id} level ${level.level} lost every option",
                    filtered.optionValues.isNotEmpty(),
                )
            }
        }
    }

    /** Preferences and the manual promise this, for every result a calibration can have. */
    @Test
    fun `tones that were not heard are left out, except where too few answers would be left`() {
        var exceptions = 0
        for (low in ListeningProfile.LOW_TEST_FREQUENCIES) for (high in ListeningProfile.HIGH_TEST_FREQUENCIES) {
            val range = EarRange(low, high)
            val profile = ListeningProfile(left = range, right = range, calibratedEpochMs = 1)
            for (exercise in CategoryRegistry.availableExercises.filter { it.optionsAreFrequencies }) for (level in exercise.levels) {
                val where = "${exercise.id}, level ${level.level}, heard $low to $high Hz"
                val asked = ProfileFilter.apply(level, exercise, profile).optionValues
                assertTrue("$where: a tone that is too high", asked.all { abs(it) <= high })
                if (asked.all { range.canHear(abs(it)) }) continue
                exceptions++
                assertEquals("$where: all answers or none that is not heard", level.optionValues, asked)
                assertTrue(where, asked.count { range.canHear(abs(it)) } < ListeningProfile.MINIMUM_OPTIONS)
            }
        }
        assertTrue("without an exception the texts need not name one", exceptions > 0)
    }

    /** The screen once said "6 cutoffs" above five answers. */
    @Test
    fun `the line under the level counts the tones that are left`() {
        var fewer = 0
        for (low in ListeningProfile.LOW_TEST_FREQUENCIES) for (high in ListeningProfile.HIGH_TEST_FREQUENCIES) {
            val range = EarRange(low, high)
            val profile = ListeningProfile(left = range, right = range, calibratedEpochMs = 1)
            for (exercise in CategoryRegistry.availableExercises.filter { it.optionsAreFrequencies }) for (level in exercise.levels) {
                val asked = ProfileFilter.apply(level, exercise, profile)
                val tones = asked.optionValues.map { abs(it) }.toSet().size
                for (name in listOf(asked.name.en, asked.name.de)) {
                    val number = Regex("^(\\d+) (cutoffs|boosts|cuts|bands|Frequenzen|Bänder)").find(name)?.groupValues?.get(1) ?: continue
                    assertEquals("${exercise.id}, level ${level.level}, heard $low to $high Hz: \"$name\"", tones, number.toInt())
                    if (asked != level) fewer++
                }
            }
        }
        assertTrue("no level with a number had anything to leave out", fewer > 0)
    }

    @Test
    fun `the calibration sweep covers the range that actually varies`() {
        assertEquals(20_000.0, ListeningProfile.HIGH_TEST_FREQUENCIES.first(), 1e-9)
        assertEquals(20.0, ListeningProfile.LOW_TEST_FREQUENCIES.first(), 1e-9)
        assertTrue(
            "the high sweep must descend",
            ListeningProfile.HIGH_TEST_FREQUENCIES.zipWithNext().all { it.first > it.second },
        )
        assertTrue(
            "the low sweep must ascend",
            ListeningProfile.LOW_TEST_FREQUENCIES.zipWithNext().all { it.first < it.second },
        )
    }

    @Test
    fun `a profile describes itself for the settings screen`() {
        assertTrue(ListeningProfile.untested().describe().en.contains("Not measured yet"))
        assertTrue(restricted.describe().en.contains("10 kHz"))
    }
}

class WeakSpotAnalysisTest {

    private fun answer(correct: Boolean): AnsweredQuestion {
        val options = listOf(
            AnswerOption(1.0, Words.same("100 Hz boost"), "1"),
            AnswerOption(2.0, Words.same("3.15 kHz boost"), "2"),
        )
        val question = Question(
            index = 0,
            taskType = TaskType.IDENTIFY,
            options = options,
            correctIndex = 0,
            effect = BypassEffect,
            level = 1,
            materialDifficulty = MaterialDifficulty.EASY,
        )
        return AnsweredQuestion(question, if (correct) 0 else 1, 400, if (correct) 1.0 else 0.0)
    }

    private fun summary(categoryId: String, correct: Int, wrong: Int) = SessionSummary(
        exerciseId = categoryId,
        mode = TrainingMode.TEST,
        answers = List(correct) { answer(true) } + List(wrong) { answer(false) },
        startLevel = 1,
        endLevel = 1,
        highestLevel = 1,
    )

    @Test
    fun `a category with too few trials is not called a weakness`() {
        // Four bad answers is noise, not evidence.
        val statistics = TrainingStatistics().record(summary("cat03-band-id", 0, 4))
        assertTrue(WeakSpotAnalysis.weakSpots(statistics).isEmpty())
    }

    @Test
    fun `a genuinely weak category is picked up`() {
        val statistics = TrainingStatistics().record(summary("cat03-band-id", 5, 20))
        val weak = WeakSpotAnalysis.weakSpots(statistics)
        assertEquals(1, weak.size)
        assertEquals("cat03-band-id", weak.single().categoryId)
    }

    @Test
    fun `a strong category is left alone`() {
        val statistics = TrainingStatistics().record(summary("cat03-band-id", 24, 1))
        assertTrue(WeakSpotAnalysis.weakSpots(statistics).isEmpty())
    }

    @Test
    fun `weak spots are ranked worst first`() {
        val statistics = TrainingStatistics()
            .record(summary("cat03-band-id", 12, 13))
            .record(summary("cat06-interchannel-level", 4, 21))
            .record(summary("cat01-lowpass", 16, 9))

        val weak = WeakSpotAnalysis.weakSpots(statistics)
        assertEquals("cat06-interchannel-level", weak.first().categoryId)
        assertTrue(weak.zipWithNext().all { it.first.accuracy <= it.second.accuracy })
    }

    @Test
    fun `practice cannot create or hide a weak spot`() {
        val practice = SessionSummary(
            exerciseId = "cat03-band-id",
            mode = TrainingMode.PRACTICE,
            answers = List(40) { answer(false) },
            startLevel = 1,
            endLevel = 1,
            highestLevel = 1,
        )
        val statistics = TrainingStatistics().record(practice)
        assertTrue(
            "a bad practice run must not be reported as a weakness",
            WeakSpotAnalysis.weakSpots(statistics).isEmpty(),
        )
    }

    @Test
    fun `a weak spot explains itself with the mistake actually made`() {
        val statistics = TrainingStatistics().record(summary("cat03-band-id", 5, 20))
        val description = WeakSpotAnalysis.weakSpots(statistics).single().describe().en
        assertTrue(description.contains("Band ID"))
        assertTrue(description.contains("%"))
    }

    @Test
    fun `untried categories are reported separately from weaknesses`() {
        val statistics = TrainingStatistics().record(summary("cat03-band-id", 5, 20))
        val untried = WeakSpotAnalysis.untried(statistics)
        assertTrue("band ID has been tried", !untried.contains("cat03-band-id"))
        assertTrue("others have not", untried.isNotEmpty())
    }
}

class DiscriminationTaskTest {

    private val exercise = ReverberantExercise()

    private fun thresholdLevel(): LevelDefinition =
        exercise.levels.first { exercise.taskTypeFor(it) == TaskType.DISCRIMINATE }

    @Test
    fun `presence attributes switch to a two interval task near threshold`() {
        val attributes = listOf(
            ColouredExercise(),
            ReverberantExercise(),
            NoisyExercise(),
            HumExercise(),
        )
        for (attribute in attributes) {
            assertEquals(
                "${attribute.id} should estimate magnitude when the fault is obvious",
                TaskType.IDENTIFY,
                attribute.taskTypeFor(attribute.levels.first()),
            )
            assertEquals(
                "${attribute.id} should switch to 2AFC at the hardest rung",
                TaskType.DISCRIMINATE,
                attribute.taskTypeFor(attribute.levels.last()),
            )
        }
    }

    @Test
    fun `a two interval question offers exactly two presentations`() {
        val question = exercise.nextQuestion(
            index = 0,
            level = thresholdLevel(),
            taskType = TaskType.DISCRIMINATE,
            compensateLevel = false,
            random = Random(1),
        )
        assertEquals(2, question.options.size)
        assertEquals(listOf(FIRST, SECOND), question.options.map { it.label })
        assertTrue(question.isDiscrimination)
    }

    @Test
    fun `the processed presentation is not always the same one`() {
        // If it were, the listener would learn the pattern instead of the sound.
        val slots = (1..200).map { seed ->
            exercise.nextQuestion(
                index = 0,
                level = thresholdLevel(),
                taskType = TaskType.DISCRIMINATE,
                compensateLevel = false,
                random = Random(seed),
            ).correctIndex
        }
        assertTrue("the answer was always the same slot", slots.toSet().size == 2)

        val first = slots.count { it == 0 }
        assertTrue(
            "the split was $first out of ${slots.size}, which is not balanced",
            abs(first - slots.size / 2) < slots.size / 5,
        )
    }

    @Test
    fun `the swap flag matches the correct answer`() {
        for (seed in 1..50) {
            val question = exercise.nextQuestion(
                index = 0,
                level = thresholdLevel(),
                taskType = TaskType.DISCRIMINATE,
                compensateLevel = false,
                random = Random(seed),
            )
            // Swapped means the processed audio is the first presentation.
            assertEquals(
                if (question.presentationSwapped) 0 else 1,
                question.correctIndex,
            )
        }
    }

    @Test
    fun `discrimination coaching does not quote meaningless values`() {
        val hint = ListeningHints.forDiscrimination(exercise)
        assertNotNull(hint)
        assertTrue(hint.listenFor.isNotEmpty())
        assertTrue("should coach switching technique", hint.why!!.en.contains("switch", true))
    }
}

class TimePressureTest {

    @Test
    fun `ring-out is timed because speed is the skill`() {
        val exercise = FeedbackNotchExercise()
        for (level in exercise.levels) {
            val limit = exercise.timeLimitSecondsFor(level)
            assertNotNull("level ${level.level} has no time limit", limit)
            assertTrue("a limit of $limit s is unreasonable", limit!! in 5..60)
        }
    }

    @Test
    fun `the allowance tightens as the ring gets subtler`() {
        val exercise = FeedbackNotchExercise()
        val first = exercise.timeLimitSecondsFor(exercise.levels.first())!!
        val last = exercise.timeLimitSecondsFor(exercise.levels.last())!!
        assertTrue("expected less time at the top, $first then $last", last < first)
    }

    @Test
    fun `categories where speed is not the point are untimed`() {
        val untimed = listOf(BandIdExercise(), StereoWidthExercise(), ReverberantExercise())
        for (exercise in untimed) {
            assertNull(exercise.timeLimitSecondsFor(exercise.levels.first()))
        }
    }
}

