package com.upmixtrainer.training

import com.upmixtrainer.dsp.ResponseGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CategoryRegistryTest {

    @Test
    fun `categories are numbered consecutively with no gaps or duplicates`() {
        val numbers = CategoryRegistry.entries.map { it.number }
        assertEquals((1..numbers.size).toList(), numbers.sorted())
        assertEquals(numbers.size, numbers.distinct().size)
    }

    @Test
    fun `the specification's thirteen upmix categories are all present`() {
        assertEquals((1..13).toList(), CategoryRegistry.upmixEntries.map { it.number }.sorted())
    }

    @Test
    fun `the attribute exercises are all implemented`() {
        val attributes = CategoryRegistry.attributeEntries
        assertTrue("expected attribute exercises", attributes.isNotEmpty())
        assertTrue(
            "attribute exercises should all be playable",
            attributes.all { it.status == CategoryStatus.AVAILABLE },
        )
    }

    @Test
    fun `category ids are unique`() {
        val ids = CategoryRegistry.entries.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun `available categories resolve to a working exercise`() {
        for (entry in CategoryRegistry.entries.filter { it.status == CategoryStatus.AVAILABLE }) {
            val exercise = CategoryRegistry.exercise(entry.id)
            assertTrue("${entry.id} needs levels", exercise.levels.isNotEmpty())
            assertTrue("${entry.id} needs task types", exercise.taskTypes.isNotEmpty())
        }
    }

    @Test
    fun `planned categories fail loudly rather than silently`() {
        val planned = CategoryRegistry.entries.first { it.status == CategoryStatus.PLANNED }
        val result = runCatching { CategoryRegistry.exercise(planned.id) }
        assertTrue(result.isFailure)
    }

    @Test
    fun `every level ladder gets harder or at least no easier`() {
        for (exercise in CategoryRegistry.availableExercises) {
            val levels = exercise.levels
            assertEquals(
                "${exercise.id} levels must be numbered 1..n",
                (1..levels.size).toList(),
                levels.map { it.level },
            )
            for (level in levels) {
                assertTrue(
                    "${exercise.id} level ${level.level} needs at least two options",
                    level.optionValues.size >= 2,
                )
                assertEquals(
                    "${exercise.id} level ${level.level} has duplicate options",
                    level.optionValues.size,
                    level.optionValues.distinct().size,
                )
            }
            assertTrue(
                "${exercise.id} should not get easier at the top",
                levels.last().optionValues.size >= levels.first().optionValues.size,
            )
        }
    }

    @Test
    fun `every option of every level produces a usable effect`() {
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels) {
                for (value in level.optionValues) {
                    val effect = exercise.createEffect(value, level, compensateLevel = false)
                    effect.prepare(REFERENCE_SAMPLE_RATE)
                    val block = FloatArray(512 * 2) { 0.1f }
                    effect.process(block, 512)
                    assertTrue(
                        "${exercise.id} level ${level.level} value $value produced non-finite output",
                        block.all { it.isFinite() },
                    )
                }
            }
        }
    }

    @Test
    fun `option labels are unique within a level`() {
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels) {
                val labels = level.optionValues.map { exercise.formatValue(it) }
                assertEquals(
                    "${exercise.id} level ${level.level} has ambiguous labels: $labels",
                    labels.size,
                    labels.distinct().size,
                )
            }
        }
    }

    @Test
    fun `option badges are unique within a level`() {
        for (exercise in CategoryRegistry.availableExercises) {
            for (level in exercise.levels) {
                val badges = level.optionValues.mapIndexed { i, v -> exercise.badgeFor(i, v, level) }
                assertEquals(
                    "${exercise.id} level ${level.level} has duplicate badges: $badges",
                    badges.size,
                    badges.distinct().size,
                )
            }
        }
    }
}

class LevelCompensationTest {

    @Test
    fun `level compensation removes the loudness cue of a lowpass`() {
        val exercise = LowpassIdExercise()
        val level = exercise.levels.first()

        for (value in level.optionValues) {
            val uncompensated = measureRmsChangeDb(exercise, value, level, compensate = false)
            val compensated = measureRmsChangeDb(exercise, value, level, compensate = true)

            assertTrue(
                "lowpass at $value Hz should lose level when uncompensated, got $uncompensated dB",
                uncompensated < -0.5,
            )
            assertTrue(
                "compensated lowpass at $value Hz still shifts level by $compensated dB",
                abs(compensated) < 0.35,
            )
        }
    }

    @Test
    fun `band boost and cut are level compensated`() {
        val exercise = BandIdExercise()
        val level = exercise.levels.first { it.optionValues.any { v -> v < 0 } }

        for (value in level.optionValues) {
            val compensated = measureRmsChangeDb(exercise, value, level, compensate = true)
            assertTrue(
                "band $value still shifts level by $compensated dB after compensation",
                abs(compensated) < 0.35,
            )
        }
    }

    private fun measureRmsChangeDb(
        exercise: Exercise,
        value: Double,
        level: LevelDefinition,
        compensate: Boolean,
    ): Double {
        val effect = exercise.createEffect(value, level, compensateLevel = compensate)
        return -com.upmixtrainer.dsp.LevelCompensation.measureGainDb(effect, REFERENCE_SAMPLE_RATE)
    }
}

class ResponseCurveTest {

    private val grid = ResponseGrid(points = 64)

    @Test
    fun `every curve has its number to itself, and a click on the number picks it`() {
        var plots = 0
        for (exercise in CategoryRegistry.availableExercises) for (level in exercise.levels) {
            val curves = exercise.responseCurves(level)
            if (curves.isEmpty()) continue
            plots++
            // The plot in the desktop window and on a phone.
            for ((width, height) in listOf(590f to 300f, 340f to 260f)) {
                val geometry = com.upmixtrainer.dsp.PlotGeometry.DEFAULT
                for ((index, curve) in curves.withIndex()) {
                    val below = if (curve.badgeMagnitudeDb >= 0) -10f else 10f
                    val x = geometry.xFor(curve.badgeFrequencyHz, width)
                    val y = geometry.yFor(curve.badgeMagnitudeDb, height) + below
                    assertEquals(
                        "${exercise.id} level ${level.level}: the curve at the number ${curve.badge}",
                        index, geometry.curveAt(curves, x, y, width, height),
                    )
                }
            }
        }
        assertTrue("only $plots plots", plots > 40)
    }

    @Test
    fun `spectral categories provide one curve per option`() {
        val spectral = listOf(LowpassIdExercise(), HighpassIdExercise(), BandIdExercise())
        for (exercise in spectral) {
            for (level in exercise.levels) {
                val curves = exercise.responseCurves(level, grid)
                assertEquals(
                    "${exercise.id} level ${level.level}",
                    level.optionValues.size,
                    curves.size,
                )
            }
        }
    }

    @Test
    fun `non spectral categories provide no curves rather than flat lines`() {
        val nonSpectral = listOf(
            InterchannelLevelExercise(),
            InterchannelDelayExercise(),
            StereoWidthExercise(),
            DynamicsExercise(),
        )
        for (exercise in nonSpectral) {
            assertTrue(
                "${exercise.id} should not claim a frequency response",
                exercise.responseCurves(exercise.levels.first(), grid).isEmpty(),
            )
        }
    }

    @Test
    fun `band id curves peak at the band frequency with the right polarity`() {
        val exercise = BandIdExercise()
        val level = exercise.levels.first { it.optionValues.any { v -> v < 0 } }
        val curves = exercise.responseCurves(level, ResponseGrid(points = 512))

        for ((index, value) in level.optionValues.withIndex()) {
            val curve = curves[index]
            val expectedHz = abs(value)
            val octaveError = abs(kotlin.math.log2(curve.badgeFrequencyHz / expectedHz))
            assertTrue(
                "curve for $value peaks at ${curve.badgeFrequencyHz} Hz, expected $expectedHz Hz",
                octaveError < 0.2,
            )
            if (value > 0) {
                assertTrue("boost at $value should be positive", curve.badgeMagnitudeDb > 0)
            } else {
                assertTrue("cut at $value should be negative", curve.badgeMagnitudeDb < 0)
            }
        }
    }

    @Test
    fun `lowpass curves are flat in the passband and fall in the stopband`() {
        val exercise = LowpassIdExercise()
        val level = exercise.levels.first()
        val curves = exercise.responseCurves(level, ResponseGrid(points = 512))

        for ((index, cutoff) in level.optionValues.withIndex()) {
            val curve = curves[index]
            val passbandIndex = curve.frequenciesHz.indexOfFirst { it >= cutoff / 4 }
            assertTrue(
                "passband of the $cutoff Hz lowpass is not flat",
                abs(curve.magnitudesDb[passbandIndex]) < 0.5,
            )
            assertTrue(
                "stopband of the $cutoff Hz lowpass does not fall",
                curve.magnitudesDb.last() < -20.0,
            )
        }
    }

    @Test
    fun `badges match the screenshot convention for mixed polarity levels`() {
        val exercise = BandIdExercise()
        val mixed = exercise.levels.first { level ->
            level.optionValues.any { it < 0 } && level.optionValues.any { it > 0 }
        }
        val badges = mixed.optionValues.mapIndexed { i, v -> exercise.badgeFor(i, v, mixed) }
        assertTrue("expected signed badges, got $badges", badges.contains("-1"))
        assertTrue("expected plain badges, got $badges", badges.contains("1"))
    }

    @Test
    fun `categories name their comparison paths in domain terms`() {
        assertEquals("Flat", LowpassIdExercise().referenceLabel.en)
        assertEquals("Filtered", LowpassIdExercise().processedLabel.en)
        assertEquals("EQ", BandIdExercise().processedLabel.en)
        assertEquals("Original", StereoWidthExercise().referenceLabel.en)
    }
}

