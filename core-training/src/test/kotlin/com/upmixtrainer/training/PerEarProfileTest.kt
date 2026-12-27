package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PerEarProfileTest {

    @Test
    fun `the better ear decides whether an option is usable`() {
        // A change only one ear can hear is still a change the listener can
        // detect, so excluding it would remove an answerable question.
        val asymmetric = ListeningProfile(
            name = "Asymmetric",
            perEar = true,
            left = EarRange(20.0, 16_000.0),
            right = EarRange(20.0, 8_000.0),
            calibratedEpochMs = 1,
        )
        assertTrue("the good ear reaches 12.5 kHz", asymmetric.canHear(12_500.0))
        assertTrue("but not with both ears", !asymmetric.bothEarsHear(12_500.0))
        assertTrue("neither ear reaches 18 kHz", !asymmetric.canHear(18_000.0))
    }

    @Test
    fun `asymmetry between the ears is measured and surfaced`() {
        val asymmetric = ListeningProfile(
            name = "Asymmetric",
            perEar = true,
            left = EarRange(20.0, 16_000.0),
            right = EarRange(20.0, 8_000.0),
            calibratedEpochMs = 1,
        )
        assertEquals("one octave apart", 1.0, asymmetric.highEndAsymmetryOctaves, 0.01)
        assertTrue(asymmetric.hasNotableAsymmetry)
        assertTrue(asymmetric.describe().en.contains("ears differ"))
    }

    @Test
    fun `matched ears are not reported as asymmetric`() {
        val matched = ListeningProfile(
            name = "Matched",
            perEar = true,
            left = EarRange(20.0, 15_000.0),
            right = EarRange(20.0, 15_000.0),
            calibratedEpochMs = 1,
        )
        assertEquals(0.0, matched.highEndAsymmetryOctaves, 1e-9)
        assertTrue(!matched.hasNotableAsymmetry)
    }

    @Test
    fun `the sweeps use third-octave steps`() {
        // Coarse steps put a hard rolloff in the wrong place by half an octave,
        // which then removes options the listener could actually have heard.
        val high = ListeningProfile.HIGH_TEST_FREQUENCIES
        assertTrue("expected a fine sweep, got ${high.size} points", high.size >= 8)
        assertEquals(20_000.0, high.first(), 1e-9)
        assertTrue("must descend", high.zipWithNext().all { it.first > it.second })

        // Consecutive steps should be about a third of an octave apart.
        for ((upper, lower) in high.zipWithNext()) {
            val octaves = abs(kotlin.math.ln(upper / lower) / kotlin.math.ln(2.0))
            assertTrue("step from $upper to $lower is $octaves octaves", octaves < 0.5)
        }
    }

    @Test
    fun `the low sweep ascends in third-octave steps`() {
        val low = ListeningProfile.LOW_TEST_FREQUENCIES
        assertEquals(20.0, low.first(), 1e-9)
        assertTrue("must ascend", low.zipWithNext().all { it.first < it.second })
        for ((lower, upper) in low.zipWithNext()) {
            val octaves = abs(kotlin.math.ln(upper / lower) / kotlin.math.ln(2.0))
            assertTrue("step from $lower to $upper is $octaves octaves", octaves < 0.5)
        }
    }

    @Test
    fun `a reference level is recorded with the calibration`() {
        // A range measured at an unknown volume describes the volume knob, not
        // the setup, so the level it was taken at is part of the result.
        val profile = ListeningProfile(
            name = "HD 650",
            referenceTrimDb = -8.0,
            calibratedEpochMs = 1,
        )
        assertEquals(-8.0, profile.referenceTrimDb, 1e-9)
        assertEquals(-20.0, ListeningProfile.REFERENCE_LEVEL_DBFS, 1e-9)
    }

    @Test
    fun `speaker mode shares one range across both ears`() {
        val speakers = ListeningProfile(
            name = "Monitors",
            perEar = false,
            left = EarRange(35.0, 18_000.0),
            right = EarRange(35.0, 18_000.0),
            calibratedEpochMs = 1,
        )
        assertTrue(!speakers.describe().en.contains("Left"))
        assertTrue(speakers.canHear(15_000.0))
    }

    @Test
    fun `option filtering uses the better ear`() {
        val asymmetric = ListeningProfile(
            name = "Asymmetric",
            perEar = true,
            left = EarRange(20.0, 16_000.0),
            right = EarRange(20.0, 6_000.0),
            calibratedEpochMs = 1,
        )
        val exercise = LowpassIdExercise()
        val level = exercise.levels.last()
        val filtered = ProfileFilter.apply(level, exercise, asymmetric)

        assertTrue(
            "options the good ear can reach should survive",
            filtered.optionValues.any { it > 8_000.0 },
        )
        assertTrue(
            "options neither ear can reach should go",
            filtered.optionValues.none { it > 16_000.0 },
        )
    }
}
