package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * The fader bank must not give the answer away.
 *
 * An earlier version showed each channel's distance from where it belonged, in
 * decibels. Every fader read 0.0 when the mix was right, so dragging them all
 * to zero scored full marks without listening to anything at all. These tests
 * exist so that cannot come back.
 */
class MixFaderScaleTest {

    private val sampleRate = 48_000
    private val exercise = MixBalanceExercise()

    private fun setup(seed: Int = 5, level: LevelDefinition = exercise.levels[3]) =
        exercise.buildSetup(level, kotlin.random.Random(seed), sampleRate)

    @Test
    fun `putting every fader in the same place is not a balanced mix`() {
        // The specific cheat. A balanced mix has the kick well above the
        // cymbals, so a flat row of faders cannot be right.
        val setup = setup()
        val channels = setup.channelNames.size

        for (position in listOf(0.0, 25.0, 50.0, 75.0, 100.0)) {
            for (i in 0 until channels) setup.setPosition(i, position)
            val error = setup.worstErrorDb(setup.currentOffsetsDb())
            assertTrue(
                "every fader at $position scored $error dB, which should not pass",
                error > setup.toleranceDb,
            )
        }
    }

    @Test
    fun `the reference positions are not all the same and not round numbers`() {
        val setup = setup()
        val reference = setup.referencePositions()

        assertTrue("the reference is a flat row of faders", reference.distinct().size > 1)

        val spread = reference.max() - reference.min()
        assertTrue("the reference barely varies (spread $spread)", spread > 5.0)
    }

    @Test
    fun `a fader is as far from its mark as the figure beside it says`() {
        val random = kotlin.random.Random(7)
        for (level in exercise.levels) repeat(20) { round ->
            val setup = setup(seed = round, level = level)
            // The listener has moved everything, the loudness of the whole mix too.
            for (i in setup.channelNames.indices) setup.setPosition(i, random.nextDouble(35.0, 75.0))
            val offsets = setup.currentOffsetsDb()
            val figures = setup.deviationsDb(offsets)
            val marks = setup.referencePositions(loudnessDb = offsets[0] - figures[0])
            for ((i, name) in setup.channelNames.withIndex()) {
                if (marks[i] <= 0.0 || marks[i] >= 100.0) continue
                val away = MixSetup.decibelsOf(setup.positions()[i]) - MixSetup.decibelsOf(marks[i])
                assertEquals("level ${level.level}, $name", figures[i], away, 1e-6)
            }
        }
    }

    @Test
    fun `the correct positions move between questions`() {
        // Otherwise the picture could be learned once and reproduced without
        // listening, which is the same cheat wearing a different hat.
        val first = setup(seed = 1).referencePositions()
        val second = setup(seed = 2).referencePositions()
        val third = setup(seed = 3).referencePositions()

        val anchors = listOf(first, second, third).map { it.first() }
        assertTrue(
            "the reference sits in the same place every question ($anchors)",
            anchors.distinct().size > 1,
        )
    }

    @Test
    fun `setting the reference positions scores as balanced`() {
        // The other half of the contract: the positions shown after committing
        // have to be the ones that actually pass.
        for (seed in listOf(4, 9, 14)) {
            val setup = setup(seed = seed)
            val reference = setup.referencePositions()
            for (i in reference.indices) setup.setPosition(i, reference[i])

            val error = setup.worstErrorDb(setup.currentOffsetsDb())
            assertEquals("seed $seed", 0.0, error, 0.5)
        }
    }

    @Test
    fun `positions and decibels convert back and forth`() {
        for (db in listOf(-40.0, -30.0, -13.0, -4.0, 0.0, 5.0)) {
            val roundTrip = MixSetup.decibelsOf(MixSetup.positionOf(db))
            assertEquals(db, roundTrip, 1e-9)
        }
        // And the scale runs the right way round.
        assertTrue(MixSetup.positionOf(-4.0) > MixSetup.positionOf(-13.0))
    }

    @Test
    fun `a channel left buried is reported as the worst`() {
        val setup = setup()
        val reference = setup.referencePositions()
        for (i in reference.indices) setup.setPosition(i, reference[i])

        // Bury one non-anchor channel well below where it belongs.
        val victim = reference.indices.first { it != setup.anchorChannel }
        setup.setPosition(victim, (reference[victim] - 20.0).coerceAtLeast(0.0))

        val offsets = setup.currentOffsetsDb()
        assertEquals(victim, setup.worstChannel(offsets))
        assertTrue(
            "burying a channel should register as an error",
            setup.worstErrorDb(offsets) > setup.toleranceDb,
        )
        assertTrue("the buried channel should read as too quiet", setup.relativeToAnchor(offsets)[victim] < 0.0)
    }
}

