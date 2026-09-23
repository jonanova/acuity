package com.upmixtrainer.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.ResponseCurve
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.UnsupportedMaterialException
import com.upmixtrainer.training.AnswerResult
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.LevelDefinition
import com.upmixtrainer.training.Question
import com.upmixtrainer.training.SessionConfig
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingSessionController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the training screen needs to draw itself. */
data class TrainingUiState(
    val categoryTitle: String = "",
    val instructionKey: String = "instruction_generic",
    val referenceLabel: String = "A",
    val processedLabel: String = "B",
    val level: Int = 1,
    val trial: Int = 0,
    val totalTrials: Int = 20,
    val scorePercent: Double = 0.0,
    val curves: List<ResponseCurve> = emptyList(),
    val optionLabels: List<String> = emptyList(),
    val optionBadges: List<String> = emptyList(),
    val selectedIndex: Int? = null,
    val correctIndex: Int? = null,
    val revealAnswer: Boolean = false,
    val feedback: String? = null,
    val activePath: ComparisonPath = ComparisonPath.A,
    val isPlaying: Boolean = false,
    val materialTitle: String = "",
    val warning: String? = null,
    val summary: SessionSummary? = null,
    val mode: TrainingMode = TrainingMode.TEST,
)

/**
 * Drives one training session.
 *
 * Deliberately thin: sequencing, track rotation, scoring and difficulty live in
 * [TrainingSessionController], and audio lives in [AudioEngine]. This class only
 * translates between them and the UI, which keeps the parts that need rigorous
 * testing out of the Android framework and shared with the desktop harness.
 */
class TrainingViewModel(
    private val audioEngine: AudioEngine,
    private val catalog: MaterialCatalog,
) : ViewModel() {

    private val _state = MutableStateFlow(TrainingUiState())
    val state: StateFlow<TrainingUiState> = _state.asStateFlow()

    private var controller: TrainingSessionController? = null
    private var currentQuestion: Question? = null
    private var currentLevel: LevelDefinition? = null
    private var questionShownAt: Long = 0

    /**
     * Starts a session over a pool of tracks.
     *
     * Each question draws a different track at a random offset, so the listener
     * cannot answer from familiarity with one passage.
     */
    fun startSession(
        categoryId: String,
        materials: List<MaterialReference>,
        mode: TrainingMode = TrainingMode.TEST,
        questionCount: Int = 20,
        compensateLevel: Boolean = true,
    ) {
        val entry = CategoryRegistry.entry(categoryId)
        val exercise = entry.exercise ?: run {
            _state.update { it.copy(warning = "${entry.workingTitle} is not implemented yet.") }
            return
        }

        val trainable = materials.filter { catalog.canTrainOn(it) }
        if (trainable.isEmpty()) {
            val reason = materials.firstNotNullOfOrNull { catalog.trainingBlockedReason(it) }
            _state.update { it.copy(warning = reason ?: "Choose at least one track to train on.") }
            return
        }

        controller = TrainingSessionController(
            exercise = exercise,
            pool = MaterialPool(trainable),
            config = SessionConfig(
                questionCount = questionCount,
                mode = mode,
                taskType = exercise.taskTypes.first(),
                compensateLevel = compensateLevel && exercise.levelCompensationAvailable,
            ),
        )

        _state.update {
            TrainingUiState(
                categoryTitle = entry.workingTitle,
                instructionKey = exercise.instructionKey,
                referenceLabel = exercise.referenceLabel,
                processedLabel = exercise.processedLabel,
                totalTrials = questionCount,
                mode = mode,
            )
        }

        nextQuestion()
    }

    fun nextQuestion() {
        val activeController = controller ?: return

        viewModelScope.launch {
            try {
                val presentation = activeController.nextQuestion { reference ->
                    catalog.provider(reference.providerId).load(reference, DEFAULT_SAMPLE_RATE)
                }

                if (presentation == null) {
                    _state.update {
                        it.copy(summary = activeController.summary(), revealAnswer = false)
                    }
                    return@launch
                }

                currentQuestion = presentation.question
                currentLevel = presentation.level
                questionShownAt = System.currentTimeMillis()

                // Tracks in a pool may differ in sample rate, and the output
                // follows the material rather than resampling it.
                val material = presentation.material
                if (!audioEngine.isRunning || audioEngine.sampleRate != material.metadata.sampleRate) {
                    audioEngine.start(material.metadata.sampleRate)
                }
                audioEngine.setSource(material.loop)
                audioEngine.setEffect(presentation.question.effect)
                audioEngine.selectedPath = ComparisonPath.A

                val exercise = activeController.exercise
                _state.update {
                    it.copy(
                        level = presentation.question.level,
                        trial = presentation.trial,
                        totalTrials = presentation.totalTrials,
                        curves = runCatching { exercise.responseCurves(presentation.level) }
                            .getOrDefault(emptyList()),
                        optionLabels = presentation.question.options.map { option -> option.label },
                        optionBadges = presentation.question.options.map { option -> option.badge },
                        selectedIndex = null,
                        correctIndex = null,
                        revealAnswer = false,
                        feedback = null,
                        activePath = ComparisonPath.A,
                        isPlaying = true,
                        materialTitle = material.metadata.title,
                    )
                }
            } catch (e: UnsupportedMaterialException) {
                _state.update { it.copy(warning = e.userFacingMessage) }
            }
        }
    }

    fun select(index: Int) {
        if (_state.value.revealAnswer) return
        _state.update { it.copy(selectedIndex = index) }
    }

    fun switchTo(path: ComparisonPath) {
        audioEngine.selectedPath = path
        _state.update { it.copy(activePath = path) }
    }

    fun toggleComparison() {
        switchTo(
            if (_state.value.activePath == ComparisonPath.A) ComparisonPath.B else ComparisonPath.A,
        )
    }

    /** Commits the selected answer. */
    fun submit() {
        val activeController = controller ?: return
        val question = currentQuestion ?: return
        val selected = _state.value.selectedIndex ?: return
        if (_state.value.revealAnswer) return

        val result = activeController.answer(
            chosenIndex = selected,
            responseTimeMs = System.currentTimeMillis() - questionShownAt,
        )
        val progress = activeController.progress()

        _state.update {
            it.copy(
                correctIndex = question.correctIndex,
                revealAnswer = true,
                feedback = describe(result),
                scorePercent = if (progress.answered == 0) 0.0
                else progress.correct * 100.0 / progress.answered,
                level = progress.currentLevel,
            )
        }
    }

    private fun describe(result: AnswerResult): String {
        val correct = result.answered.question.correctOption.label
        if (result.answered.isCorrect) return "Correct: $correct"

        val chosen = result.answered.chosenOption.label
        val error = String.format("%.1f", result.errorInUnit)
        return "Correct: $correct. You chose $chosen, out by $error ${result.errorUnit}."
    }

    /** Auditions the correct answer for comparison with what the listener picked (FR-5). */
    fun auditionCorrect() {
        val question = currentQuestion ?: return
        // Match questions carry their answer in matchTarget and may have no
        // options at all, so correctOption would throw on one.
        val value = question.correctValue ?: return
        audition(value)
    }

    /** Auditions the listener's own answer. */
    fun auditionChosen() {
        val question = currentQuestion ?: return
        val selected = _state.value.selectedIndex ?: return
        audition(question.options[selected].value)
    }

    private fun audition(value: Double) {
        val activeController = controller ?: return
        val level = currentLevel ?: return
        audioEngine.setEffect(activeController.effectFor(value, level))
        switchTo(ComparisonPath.B)
    }

    fun setOutputTrimDb(value: Double) {
        audioEngine.outputTrimDb = value
    }

    fun dismissWarning() {
        _state.update { it.copy(warning = null) }
    }

    fun stop() {
        audioEngine.stop()
        controller = null
        _state.update { it.copy(isPlaying = false) }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE = 48_000
    }
}
