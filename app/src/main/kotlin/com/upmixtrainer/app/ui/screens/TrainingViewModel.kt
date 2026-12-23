package com.upmixtrainer.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.ResponseCurve
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import com.upmixtrainer.media.UnsupportedMaterialException
import com.upmixtrainer.training.AnswerResult
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.Exercise
import com.upmixtrainer.training.Instructions
import com.upmixtrainer.training.LevelDefinition
import com.upmixtrainer.training.Question
import com.upmixtrainer.training.RenderedComparison
import com.upmixtrainer.training.SessionConfig
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.FocusPlan
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.SessionPlan
import com.upmixtrainer.training.TrainingStatistics
import com.upmixtrainer.training.TrainingSessionController
import com.upmixtrainer.training.distancePhrase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which answer path B plays once the question is answered. */
enum class Audition { CORRECT, YOURS }

/** Everything the training screen needs to draw itself. */
data class TrainingUiState(
    val categoryTitle: String = "",
    val instruction: String = "",
    val referenceLabel: String = "A",
    val processedLabel: String = "B",
    /** Whether the reference may not be heard yet, because this level hides it until the answer. */
    val referenceHidden: Boolean = false,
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
    /** Which version plays. Stays on A in a two-interval question, or it would tell the answer. */
    val activePath: ComparisonPath = ComparisonPath.A,
    /**
     * In a two-interval question, which presentation plays: 0 for "1", 1 for
     * "2". Null in every other question.
     */
    val activeSlot: Int? = null,
    /** Which answer is playing. Null while the reference plays, and before the answer. */
    val audition: Audition? = null,
    val isPlaying: Boolean = false,
    val materialTitle: String = "",
    val warning: String? = null,
    /** Whether a question is being prepared. The one before stays on the screen meanwhile. */
    val loading: Boolean = false,
    /** Whether the last question could not be loaded, so the listener has to be able to ask for another. */
    val loadFailed: Boolean = false,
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
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope) {

    private val _state = MutableStateFlow(TrainingUiState())
    val state: StateFlow<TrainingUiState> = _state.asStateFlow()

    private var controller: TrainingSessionController? = null

    // The question on screen, with what it takes to play its answers again. The
    // controller may already be ahead, in another category.
    private var currentQuestion: Question? = null
    private var currentLevel: LevelDefinition? = null
    private var currentExercise: Exercise? = null
    private var questionShownAt: Long = 0

    /** The next question being prepared; rendering a mix check takes about a second. */
    private var loading: Job? = null

    /** For questions that render their own versions: the reference and those versions. */
    private var comparison: RenderedComparison? = null

    /** False while the app is out of sight, when nothing may start playing. */
    private val onScreen = MutableStateFlow(true)
    private var playingWhenLeft = false

    /** Handed the summaries when a session ends, so statistics can be saved. */
    private var recordSession: (List<SessionSummary>) -> Unit = {}

    /**
     * Starts a session over a pool of tracks.
     *
     * Each question draws a different track that suits the exercise, so the
     * listener cannot answer from familiarity with one passage.
     */
    fun startSession(
        categoryId: String,
        materials: List<MaterialReference>,
        mode: TrainingMode = TrainingMode.TEST,
        questionCount: Int = 20,
        compensateLevel: Boolean = true,
    ) {
        val entry = CategoryRegistry.entry(categoryId)
        if (entry.exercise == null) {
            _state.update { it.copy(warning = "${entry.workingTitle} is not implemented yet.") }
            return
        }
        startSession(
            plan = FocusPlan(categoryId),
            materials = materials,
            mode = mode,
            questionCount = questionCount,
            compensateLevel = compensateLevel,
        )
    }

    /**
     * Starts a session over one or more categories.
     *
     * Takes a plan rather than a single category so that mixed rotation works
     * here exactly as it does on the desktop, including each category keeping
     * its own place on the ladder.
     */
    fun startSession(
        plan: SessionPlan,
        materials: List<MaterialReference>,
        mode: TrainingMode = TrainingMode.TEST,
        questionCount: Int = 20,
        compensateLevel: Boolean = true,
        statistics: TrainingStatistics = TrainingStatistics(),
        profile: ListeningProfile = ListeningProfile.untested(),
        onSessionRecorded: (List<SessionSummary>) -> Unit = {},
    ) {
        val trainable = materials.filter { catalog.canTrainOn(it) }
        if (trainable.isEmpty()) {
            val reason = materials.firstNotNullOfOrNull { catalog.trainingBlockedReason(it) }
            _state.update { it.copy(warning = reason ?: "Choose at least one track to train on.") }
            return
        }

        recordSession = onSessionRecorded

        // A question still loading belongs to the session this one replaces.
        loading?.cancel()
        controller = TrainingSessionController(
            plan = plan,
            pool = MaterialPool(trainable),
            config = SessionConfig(
                questionCount = questionCount,
                mode = mode,
                compensateLevel = compensateLevel,
            ),
            // Every category resumes where it was left, so mixing does not
            // throw away progress made while focusing on one of them.
            startLevels = plan.categoryIds.associateWith { statistics.resumeLevel(it) },
            profile = profile,
        )

        val first = CategoryRegistry.entry(plan.categoryIds.first())
        _state.update {
            TrainingUiState(
                categoryTitle = first.workingTitle,
                totalTrials = questionCount,
                mode = mode,
            )
        }

        nextQuestion()
    }

    fun nextQuestion() {
        val activeController = controller ?: return
        // Two questions prepared at once would show one and score the other.
        if (loading?.isActive == true) return
        _state.update { it.copy(loading = true, loadFailed = false) }

        loading = viewModelScope.launch {
            try {
                val presentation = activeController.nextQuestion(::load)

                if (presentation == null) {
                    recordSession(activeController.summaries())
                    // Over: another press must not record it again.
                    controller = null
                    _state.update { it.copy(loading = false, summary = activeController.summary()) }
                    return@launch
                }

                // Out of sight, the question waits for the listener to return.
                onScreen.first { it }

                val exercise = presentation.exercise
                currentQuestion = presentation.question
                currentLevel = presentation.level
                currentExercise = exercise
                questionShownAt = System.currentTimeMillis()

                // Tracks in a pool may differ in sample rate, and the output
                // follows the material rather than resampling it.
                val material = presentation.material
                val rendered = presentation.comparison
                comparison = rendered
                val withheld = rendered?.referenceWithheld == true
                // "1" always comes first. Starting on the unchanged version
                // would light its number, and that is the answer.
                val twoIntervals = presentation.question.isDiscrimination
                val startPath = when {
                    twoIntervals -> pathOf(FIRST, presentation.question)
                    withheld -> ComparisonPath.B
                    else -> ComparisonPath.A
                }

                // The path comes first: a hidden reference must not be selected
                // at the moment it is loaded.
                audioEngine.selectedPath = startPath
                if (!audioEngine.isRunning || audioEngine.sampleRate != material.metadata.sampleRate) {
                    audioEngine.start(material.metadata.sampleRate)
                }
                if (rendered != null) {
                    // The controller has already rendered this version, so
                    // nothing heavy runs here on the UI thread.
                    audioEngine.setSourcePair(
                        rendered.reference.loop,
                        rendered.version(presentation.question.correctOption.value),
                    )
                } else {
                    audioEngine.setSource(material.loop)
                    audioEngine.setEffect(presentation.question.effect)
                }

                _state.update {
                    it.copy(
                        loading = false,
                        categoryTitle = presentation.categoryTitle,
                        instruction = Instructions.of(exercise, presentation.question),
                        referenceLabel = exercise.referenceLabel,
                        processedLabel = exercise.processedLabel,
                        referenceHidden = withheld,
                        level = presentation.question.level,
                        trial = presentation.trial,
                        totalTrials = presentation.totalTrials,
                        // The curves are settings. Where the answers are "First"
                        // and "Second" there is no curve to pick.
                        curves = if (twoIntervals) {
                            emptyList()
                        } else {
                            runCatching { exercise.responseCurves(presentation.level) }
                                .getOrDefault(emptyList())
                        },
                        optionLabels = presentation.question.options.map { option -> option.label },
                        optionBadges = presentation.question.options.map { option -> option.badge },
                        selectedIndex = null,
                        correctIndex = null,
                        revealAnswer = false,
                        feedback = null,
                        activePath = if (twoIntervals) ComparisonPath.A else startPath,
                        activeSlot = if (twoIntervals) FIRST else null,
                        audition = null,
                        isPlaying = true,
                        materialTitle = material.metadata.title,
                    )
                }
            } catch (e: UnsupportedMaterialException) {
                // A track that fails after its session has ended is not news.
                if (controller !== activeController) return@launch
                _state.update {
                    it.copy(warning = e.userFacingMessage, loading = false, loadFailed = true)
                }
            }
        }
    }

    /**
     * Decodes a track. A deleted or damaged file can fail in many ways, and to
     * the listener they all mean the same: this one is no use, try the next.
     */
    private suspend fun load(reference: MaterialReference): ProgramMaterial = try {
        catalog.provider(reference.providerId).load(reference, DEFAULT_SAMPLE_RATE)
    } catch (e: CancellationException) {
        throw e
    } catch (e: UnsupportedMaterialException) {
        throw e
    } catch (e: Exception) {
        throw UnsupportedMaterialException("\"${reference.title}\" could not be read.", e)
    }

    fun select(index: Int) {
        if (_state.value.revealAnswer) return
        _state.update { it.copy(selectedIndex = index) }
    }

    fun switchTo(path: ComparisonPath) {
        // A hidden reference stays hidden until the answer is in, however it
        // is asked for.
        if (comparison?.canHear(path, _state.value.revealAnswer) == false) return
        // Once it is answered B is the correct answer, whatever it played last.
        if (path == ComparisonPath.B && _state.value.revealAnswer) return auditionCorrect()
        audioEngine.selectedPath = path
        _state.update { it.copy(activePath = path, audition = null) }
    }

    /** Plays presentation [slot] of a two-interval question: 0 for "1", 1 for "2". */
    fun selectPresentation(slot: Int) {
        val question = currentQuestion ?: return
        audioEngine.selectedPath = pathOf(slot, question)
        _state.update { it.copy(activeSlot = slot) }
    }

    /**
     * The changed version is always on path B. Which presentation that is was
     * drawn at random with the question.
     */
    private fun pathOf(slot: Int, question: Question): ComparisonPath =
        if ((slot == FIRST) != question.presentationSwapped) ComparisonPath.A else ComparisonPath.B

    /** Commits the selected answer. */
    fun submit() {
        val activeController = controller ?: return
        val question = currentQuestion ?: return
        val selected = _state.value.selectedIndex ?: return
        if (_state.value.revealAnswer) return
        // The controller moves on before the screen does, so an answer given
        // now would be scored against a question nobody has seen.
        if (loading?.isActive == true) return

        val result = activeController.answer(
            chosenIndex = selected,
            responseTimeMs = System.currentTimeMillis() - questionShownAt,
        )
        val progress = activeController.progress()

        _state.update {
            it.copy(
                correctIndex = question.correctIndex,
                revealAnswer = true,
                referenceHidden = false,
                // B becomes "Correct" at this moment. If it is playing, that
                // button has to show it.
                audition = Audition.CORRECT.takeIf { _ ->
                    it.activePath == ComparisonPath.B && it.activeSlot == null
                },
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
        return "Correct: $correct. You chose $chosen${result.distancePhrase}."
    }

    /** Auditions the correct answer for comparison with what the listener picked (FR-5). */
    fun auditionCorrect() {
        val question = currentQuestion ?: return
        // Match questions carry their answer in matchTarget and may have no
        // options at all, so correctOption would throw on one.
        val value = question.correctValue ?: return
        audition(value, Audition.CORRECT)
    }

    /** Auditions the listener's own answer. */
    fun auditionChosen() {
        val question = currentQuestion ?: return
        val selected = _state.value.selectedIndex ?: return
        audition(question.options[selected].value, Audition.YOURS)
    }

    private fun audition(value: Double, target: Audition) {
        val activeController = controller ?: return
        val level = currentLevel ?: return
        val exercise = currentExercise ?: return
        val question = currentQuestion ?: return

        // The state moves first: mix check renders each answer as its own mix,
        // which takes a moment, and the last tap has to win.
        _state.update { it.copy(activePath = ComparisonPath.B, audition = target) }
        val rendered = comparison
        if (rendered != null) {
            viewModelScope.launch {
                val version = withContext(Dispatchers.Default) { rendered.version(value) }
                // Back on the thread that loads questions, and nothing below
                // suspends, so a version cannot land in a later question.
                if (comparison !== rendered || _state.value.audition != target) return@launch
                audioEngine.setProcessedSource(version)
                audioEngine.selectedPath = ComparisonPath.B
            }
            return
        }

        audioEngine.setEffect(activeController.auditionEffectFor(value, question, level, exercise))
        audioEngine.selectedPath = ComparisonPath.B
    }

    fun setOutputTrimDb(value: Double) {
        audioEngine.outputTrimDb = value
    }

    fun dismissWarning() {
        _state.update { it.copy(warning = null) }
    }

    /**
     * The app went out of sight. Releasing the track keeps us from holding the
     * low-latency path while the listener is elsewhere.
     */
    fun leaveScreen() {
        playingWhenLeft = audioEngine.isRunning
        onScreen.value = false
        audioEngine.stop()
    }

    /**
     * The app is back. A question that was ready meanwhile appears and plays;
     * otherwise the one on screen goes on from where it stopped, on the same path.
     */
    fun returnToScreen() {
        onScreen.value = true
        if (playingWhenLeft) audioEngine.start(audioEngine.sampleRate)
    }

    /** Leaves the session. Ended early, it still counts as far as it went. */
    fun stop() {
        // A question that arrived after this would start playing on its own.
        loading?.cancel()
        audioEngine.stop()
        // One that ran to its end is saved already, and has no controller.
        controller?.let { recordSession(it.summaries()) }
        controller = null
        _state.update { it.copy(isPlaying = false, loading = false, summary = null) }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE = 48_000

        /** The presentation called "1". */
        private const val FIRST = 0
    }
}

