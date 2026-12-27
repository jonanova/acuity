package com.upmixtrainer.desktop

import androidx.activity.compose.backHandlers
import androidx.compose.ui.semantics.SemanticsNode
import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.app.ui.AcuityApp
import com.upmixtrainer.app.ui.AppViewModel
import com.upmixtrainer.app.ui.screens.TrainingUiState
import com.upmixtrainer.app.ui.screens.TrainingViewModel
import com.upmixtrainer.app.ui.theme.UpmixTrainerTheme
import com.upmixtrainer.language.Language
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.training.TrainerStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** The real app for Android, without a phone. Sizes are in dp, and [letters] is the size of the letters set on the phone. */
class PhoneScreen(store: TrainerStore, language: Language, width: Int = 360, height: Int = 740, letters: Float = 1f) :
    DrawnScreen(2 * width, 2 * height, density = 2f, letters) {

    val engine = SilentPhone()
    val app = onUi { AppViewModel(store, language) }
    val training = onUi { TrainingViewModel(engine, MaterialCatalog(listOf(BuiltInSignalProvider())), scope) }
    val state: TrainingUiState get() = training.state.value

    init {
        app.setTracks(BuiltInSignalProvider.SIGNALS)
        show { UpmixTrainerTheme { AcuityApp(app, training, onAddMusic = {}, onRemoveTrack = {}) } }
    }

    fun goBack() = act { backHandlers.last()() }

    fun find(text: String): SemanticsNode? = nodes().firstOrNull { text in it.texts && !it.boundsInRoot.isEmpty }

    /** Taps the button that says [text]. */
    fun tap(text: String) = click(
        checkNotNull(nodes().firstOrNull { it.isButton && text in it.texts && !it.boundsInRoot.isEmpty }) { "no button \"$text\"" }.boundsInRoot.center,
    )

    /** Answers with the first of the answers, or with whatever is set. */
    fun answer() = act {
        training.select(0)
        training.submit()
    }

    fun next() = act { training.nextQuestion() }

    /** Whether the answer was a mistake. A mix nobody has touched always is. */
    val isWrong: Boolean get() = state.sweep?.let { !it.correct } ?: (state.faders != null || state.selectedIndex != state.correctIndex)

    override fun awaitIdle(): Unit = runBlocking {
        withTimeout(30_000) { training.state.first { !it.loading } }
    }
}

/** A phone whose sound nobody hears. */
class SilentPhone : AudioEngine() {

    override var isRunning = false
        private set

    override fun start(sampleRate: Int) {
        this.sampleRate = sampleRate
        renderCore.prepare(sampleRate)
        isRunning = true
    }

    override fun stop() {
        isRunning = false
    }

    /** What plays now, left and right by turns. Every fade is over by then. */
    fun heard(): FloatArray = FloatArray(blockFrames * 2).also { block -> repeat(8) { render(block) } }
}
