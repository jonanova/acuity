package com.upmixtrainer.training

import com.upmixtrainer.dsp.MixPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MixCheckReportTest {
    @Test fun `each part is scored on the questions that were about it`() {
        val engine = SessionEngine(MixCheckExercise(), SessionConfig(questionCount = 20, startLevel = 2), Random(8))
        while (true) {
            val question = engine.nextQuestion() ?: break
            val aboutReverb = MixFault.of(question.correctOption.value).part == MixPart.REVERB
            engine.answer(if (aboutReverb) (question.correctIndex + 1) % question.options.size else question.correctIndex, 300)
        }
        val scores = MixCheckReport.of(engine.summary())
        assertEquals(MixPart.values().toList(), scores.map { it.part })
        assertEquals(20, scores.sumOf { it.asked })
        for (score in scores) assertEquals(if (score.part == MixPart.REVERB) 0 else score.asked, score.correct)
    }

    @Test fun `a part that never came up is not shown as a failure`() {
        assertEquals("Reverb: not asked", PartScore(MixPart.REVERB, 0, 0).text.en)
        assertEquals("Drums: 5 of 6", PartScore(MixPart.DRUMS, 6, 5).text.en)
    }

    @Test fun `answers without a distance do not claim one`() {
        val mix = SessionEngine(MixCheckExercise(), random = Random(1))
        val question = mix.nextQuestion()!!
        assertEquals("", mix.answer((question.correctIndex + 1) % question.options.size, 300).distancePhrase.en)
        val filter = SessionEngine(LowpassIdExercise(), random = Random(1))
        val other = filter.nextQuestion()!!
        assertTrue(filter.answer((other.correctIndex + 1) % other.options.size, 300).distancePhrase.en.endsWith(" octaves"))
    }

    @Test fun `a summary of another category gives four parts with nothing asked`() {
        val engine = SessionEngine(InterchannelLevelExercise(), random = Random(1))
        val question = engine.nextQuestion()!!
        engine.answer(question.correctIndex, 300)
        val scores = MixCheckReport.of(engine.summary())
        assertEquals(MixPart.values().toList(), scores.map { it.part })
        assertEquals(0, scores.sumOf { it.asked })
    }
}
