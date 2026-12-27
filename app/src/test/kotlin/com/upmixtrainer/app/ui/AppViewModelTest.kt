package com.upmixtrainer.app.ui

import com.upmixtrainer.language.Language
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

            assertEquals("Your last session: 10 of 10 correct", model.state.value.lastSession.resultTitle.en)
            assertEquals("$mode", if (mode == TrainingMode.TEST) 10 else 0, model.state.value.statistics.totalQuestions)
        }
    }

    @Test
    fun `the app follows the phone until a language is chosen, and keeps the choice`() {
        val store = TrainerStore(folder.newFolder())
        val model = AppViewModel(store, phoneLanguage = Language.ENGLISH)
        fun assertSpeaks(language: Language, where: AppViewModel = model) {
            assertEquals(language, where.state.value.language)
            assertEquals(language, Language.current)
        }
        assertSpeaks(Language.ENGLISH)
        model.followPhone(Language.GERMAN)
        assertSpeaks(Language.GERMAN)

        model.setLanguage(Language.ENGLISH)
        assertSpeaks(Language.ENGLISH)
        model.followPhone(Language.GERMAN)
        assertSpeaks(Language.ENGLISH)
        assertSpeaks(Language.ENGLISH, AppViewModel(store, phoneLanguage = Language.GERMAN))
    }
}
