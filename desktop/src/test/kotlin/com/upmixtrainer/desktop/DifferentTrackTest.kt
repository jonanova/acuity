package com.upmixtrainer.desktop

import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.training.CategoryRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.log10

/** "Different track": the same question on other material, while the old one is playing. */
class DifferentTrackTest : ScreenTest() {

    /**
     * These two empty and refill their filters when they are prepared. Done to
     * the one that is playing, it could end the audio thread.
     */
    @Test
    fun `the sound goes on, however often the track is changed`() {
        for (exercise in listOf("live-room-modes", "live-stage-wash")) {
            // Matching the loudness takes 30 ms each time, so fewer with it.
            for ((compensate, times) in listOf(false to 3_000, true to 300)) {
                start(exercise, compensateLevel = compensate)
                changeTrack(times)
                assertEquals(exercise, times, state.takeChanges)
                assertTrue(exercise, SilentDevice.level() > 0.0)
            }
        }
    }

    /** What is built anew for each exercise is compared in `TwoIntervalAuditionTest`; here, that it is played. */
    @Test
    fun `a different track leaves the change that was asked about as it was`() {
        // With a single track the different one is the same, so only the effect can differ.
        val tone = writeSteadyTone(File(folder.root, "tone.wav"))
        for (id in listOf("dyn-level-match", DYNAMICS)) {
            val exercise = CategoryRegistry.exercise(id)
            // The last level asks in another way, with two slots instead of A and B.
            for (level in listOf(exercise.levels.first(), exercise.levels[3], exercise.levels.last())) {
                for (compensate in listOf(true, false)) {
                    open(id, level.level, tracks = listOf(tone))
                    screen.act {
                        screen.model.setCompensateLevel(compensate)
                        screen.model.startSession()
                    }
                    val before = changedLevel()
                    changeTrack(times = 1)
                    assertEquals(1, state.takeChanges)
                    assertEquals("$id level ${level.level}, compensated: $compensate", before, changedLevel(), 0.05)
                }
            }
        }
    }

    /** Without drawing the screen in between, which takes longer than the change itself. */
    private fun changeTrack(times: Int) = runBlocking(Dispatchers.Main) {
        repeat(times) {
            screen.model.useDifferentTake()
            screen.model.state.first { !it.busy }
        }
    }

    private fun changedLevel(): Double {
        screen.act { screen.model.switchTo(ComparisonPath.B) }
        return 20 * log10(SilentDevice.settledSound().first())
    }
}
