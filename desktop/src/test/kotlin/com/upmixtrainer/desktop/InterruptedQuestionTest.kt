package com.upmixtrainer.desktop

import androidx.compose.ui.input.key.Key
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.training.MixCheckExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Channel check and calibration during a session: the open question goes on when they are over. */
class InterruptedQuestionTest : ScreenTest() {

    /** Each begins with a test signal, and calls its argument while that one plays. */
    private val interruptions = mapOf<String, (whilePlaying: () -> Unit) -> Unit>(
        "check, Preferences closed" to { whilePlaying ->
            act { openPreferences() }
            act { playCheck(ChannelCheck.values().first()) }
            whilePlaying()
            act { closePreferences() }
        },
        "check, stopped" to { whilePlaying ->
            act { openPreferences() }
            act { playCheck(ChannelCheck.values().first()) }
            act { playCheck(ChannelCheck.values().last()) }
            whilePlaying()
            act { playCheck(ChannelCheck.values().last()) }
            act { closePreferences() }
        },
        "calibration, cancelled" to { whilePlaying ->
            act { startCalibration() }
            whilePlaying()
            act { confirmCalibrationLevel() }
            act { cancelCalibration() }
        },
        "calibration, finished" to { whilePlaying ->
            act { startCalibration() }
            whilePlaying()
            act { confirmCalibrationLevel() }
            while (state.calibration != null) act { answerCalibration(true) }
        },
    )

    @Test
    fun `the open question plays again, on the same side and as loud as before`() {
        // Six decibels up or down, so that the level tells which version plays.
        start("dyn-level-match", tracks = listOf(writeSteadyTone(File(folder.root, "tone.wav"))))
        for ((name, interruption) in interruptions) {
            for (side in listOf(ComparisonPath.A, ComparisonPath.B)) {
                screen.act { screen.model.switchTo(side) }
                goesOnAfter("$name, on $side", interruption)
            }
            answerWrong()
            for (replay in listOf("Yours", "Correct")) {
                click(button(replay))
                goesOnAfter("$name, $replay", interruption)
            }
            screen.press(Key.Enter)
            goesOnAfter("$name, next question", interruption)
        }
    }

    @Test
    fun `a channel check does not seem to go on after a calibration`() {
        open(DYNAMICS)
        act { openPreferences() }
        act { playCheck(ChannelCheck.LEFT_ONLY) }
        act { startCalibration() }
        act { cancelCalibration() }
        assertFalse(screen.isPlaying)
        assertNull(state.activeCheck)
    }

    @Test
    fun `a song with a low sample rate does not make the highest tones deeper`() {
        start(DYNAMICS, tracks = listOf(writeSteadyTone(File(folder.root, "low.wav"), sampleRate = 22_050)))
        val before = SilentDevice.level()
        act { startCalibration() }
        act { confirmCalibrationLevel() }
        val asked = checkNotNull(state.calibration?.frequencyHz)
        assertTrue("$asked Hz cannot be played at ${SilentDevice.openedAt} Hz", SilentDevice.openedAt > 2 * asked)
        act { cancelCalibration() }
        assertEquals("the question goes on at another speed", 22_050, SilentDevice.openedAt)
        assertEquals(before, SilentDevice.level(), before * 0.01)
    }

    /** "1" is wrong about every other time. */
    private fun answerWrong() {
        while (true) {
            screen.press(Key.One)
            screen.press(Key.Enter)
            if (find("Yours") != null) return
            screen.press(Key.Enter)
        }
    }

    private fun goesOnAfter(where: String, interruption: (whilePlaying: () -> Unit) -> Unit) {
        val before = state
        val level = SilentDevice.level()
        interruption {}
        assertEquals(where, level, SilentDevice.level(), level * 0.01)
        assertEquals(where, before.activePath, state.activePath)
        assertEquals(where, before.activePath, screen.audiblePath)
        assertEquals(where, before.audition, state.audition)
        assertEquals(where, before.nowPlaying, state.nowPlaying)
        assertNull(where, state.activeCheck)
    }

    @Test
    fun `a question that brings its own sound goes on as well`() {
        for (exercise in listOf(MixCheckExercise.ID, MIX_BALANCE, FEEDBACK_NOTCH)) {
            start(exercise)
            screen.act { screen.model.switchTo(ComparisonPath.B) }
            val path = screen.audiblePath
            for ((name, interruption) in interruptions) {
                interruption {}
                assertTrue("$exercise, $name", SilentDevice.level() > 0.0)
                assertEquals("$exercise, $name", path, screen.audiblePath)
            }
        }
    }

    @Test
    fun `a paused question is still paused`() {
        start(DYNAMICS)
        for ((name, interruption) in interruptions) {
            screen.press(Key.P)
            // What is heard now can only be the test signal.
            interruption { assertTrue("$name is silent", SilentDevice.level() > 0.0) }
            assertTrue(name, state.isPaused)
            assertEquals(name, 0.0, SilentDevice.level(), 0.0)
            screen.press(Key.P)
            assertFalse(name, state.isPaused)
            assertTrue(name, SilentDevice.level() > 0.0)
        }
    }

    @Test
    fun `without a session the output is closed again`() {
        open(DYNAMICS)
        for ((name, interruption) in interruptions) {
            interruption { assertTrue("$name is silent", SilentDevice.level() > 0.0) }
            assertFalse(name, screen.isPlaying)
        }
    }

    private fun act(block: DesktopTrainerModel.() -> Unit) = screen.act { screen.model.block() }
}
