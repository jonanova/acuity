package com.upmixtrainer.app.ui

import com.upmixtrainer.training.LowpassIdExercise
import com.upmixtrainer.training.SessionConfig
import com.upmixtrainer.training.SessionEngine
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.resultTitle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppViewModelTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `every session shows its result, and only an assessment is recorded`() {
        for (mode in listOf(TrainingMode.PRACTICE, TrainingMode.TEST)) {
            val model = AppViewModel(TrainerStore(folder.newFolder()))
            val engine = SessionEngine(LowpassIdExercise(), SessionConfig(questionCount = 10, mode = mode))
            repeat(10) { engine.answer(engine.nextQuestion()!!.correctIndex, 100) }

            model.finishSession(listOf(engine.summary()))

            assertEquals("Your last session: 10 of 10 correct", model.state.value.lastSession.resultTitle)
            assertEquals("$mode", if (mode == TrainingMode.TEST) 10 else 0, model.state.value.statistics.totalQuestions)
        }
    }
}
