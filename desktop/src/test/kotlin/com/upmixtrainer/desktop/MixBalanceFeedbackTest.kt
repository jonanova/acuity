package com.upmixtrainer.desktop

import androidx.compose.ui.input.key.Key
import com.upmixtrainer.language.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** What the screen says about the faders of Mix balance after the answer. */
class MixBalanceFeedbackTest : ScreenTest() {

    @Test
    fun `the channel that is out is named, also when it is the kick`() {
        // The first level has one channel out, and every fourth time that is the kick.
        start(MIX_BALANCE)
        val named = mutableSetOf<String>()
        while ("Kick" !in named || named.size < 2) {
            assertTrue("only $named in ${state.trial} questions", state.trial < 50)
            screen.press(Key.Enter)

            val marks = checkNotNull(state.faderReferencePositions)
            val out = state.faderNames.indices.single { abs(state.faderPositions[it] - marks[it]) > 0.1 }
            val name = state.faderNames[out].en
            named += name

            val feedback = checkNotNull(state.feedback).en
            assertTrue("$name is out: $feedback", feedback.startsWith("The furthest off is \"$name\": "))
            val texts = screen.nodes().flatMap { it.texts }
            val others = state.faderNames.size - 1
            if (name == "Kick") {
                assertEquals(feedback, others, texts.count { it == "ok" })
                assertTrue("$texts", "dB, compared with the others" in texts)
                screen.act { screen.model.setLanguage(Language.GERMAN) }
                assertNotNull(find("dB, verglichen mit den anderen"))
                screen.act { screen.model.setLanguage(Language.ENGLISH) }
            } else {
                assertEquals(feedback, others - 1, texts.count { it == "ok" })
                assertTrue("$texts", "dB, compared with Kick" in texts)
            }
            screen.press(Key.Enter)
        }
    }
}
