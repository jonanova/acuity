package com.upmixtrainer.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.dsp.ChannelCheckSignal
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.ResponseCurve
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import com.upmixtrainer.media.UnsupportedMaterialException
import com.upmixtrainer.training.Calibration
import com.upmixtrainer.training.CalibrationStage
import com.upmixtrainer.training.CalibrationState
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.Exercise
import com.upmixtrainer.training.FeedbackNotchExercise
import com.upmixtrainer.training.Instructions
import com.upmixtrainer.training.LevelDefinition
import com.upmixtrainer.training.MixBalanceExercise
import com.upmixtrainer.training.MixSetup
import com.upmixtrainer.training.Question
import com.upmixtrainer.training.RenderedComparison
import com.upmixtrainer.training.SessionConfig
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.SweepPlot
import com.upmixtrainer.training.SweepableSystem
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.FocusPlan
import com.upmixtrainer.training.ListeningHint
import com.upmixtrainer.training.ListeningHints
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.SessionPlan
import com.upmixtrainer.training.SessionProgress
import com.upmixtrainer.training.TrainingStatistics
import com.upmixtrainer.training.TrainingSessionController
import com.upmixtrainer.training.Verdicts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.round
import kotlin.random.Random

/** Which answer path B plays once the question is answered. */
enum class Audition { CORRECT, YOURS }

/** The notch of a ring-out question. */
data class Sweep(
    val range: ClosedFloatingPointRange<Double>,
    val valueHz: Double,
    /** Where it was ringing. Null until the answer. */
    val targetHz: Double? = null,
    val correct: Boolean = false,
)

/** The channels of a mix balance question. */
data class Faders(
    val names: List<Words>,
    /** From 0 to 100, without a unit: decibels would tell where a fader belongs. */
    val positions: List<Double>,
    /** Null until the answer. */
    val verdict: FaderVerdict? = null,
)

/** How far each channel ended from where it belonged. */
data class FaderVerdict(
    val belongsAt: List<Double>,
    /** In dB, against the channel [measuredAgainst]. */
    val outByDb: List<Double>,
    /** Null if that channel is the one that is out. The others are the measure then. */
    val measuredAgainst: Int?,
    val toleranceDb: Double,
)

/** The time limit of a question. It starts to run when the listener first hears the fault. */
data class Clock(val limitSeconds: Int, val secondsLeft: Int = limitSeconds, val running: Boolean = false)

/** Everything the training screen needs to draw itself. */
data class TrainingUiState(
    /** The exercise that is asked, whose page of the manual helps with it. */
    val categoryId: String? = null,
    val categoryTitle: Words = Words.NONE,
    val instruction: Words = Words.NONE,
    val referenceLabel: Words = Words.same("A"),
    val processedLabel: Words = Words.same("B"),
    /** Whether the reference may not be heard yet, because this level hides it until the answer. */
    val referenceHidden: Boolean = false,
    val level: Int = 1,
    val trial: Int = 0,
    val totalTrials: Int = 20,
    val scorePercent: Double = 0.0,
    /** How far it is to the next level. */
    val progress: SessionProgress? = null,
    val curves: List<ResponseCurve> = emptyList(),
    val optionLabels: List<Words> = emptyList(),
    val optionBadges: List<String> = emptyList(),
    val selectedIndex: Int? = null,
    val correctIndex: Int? = null,
    /** Where a question is answered with a notch or with faders, there are no options. */
    val sweep: Sweep? = null,
    val faders: Faders? = null,
    /** Null without a time limit, and once the question is answered. */
    val clock: Clock? = null,
    val revealAnswer: Boolean = false,
    val feedback: Words? = null,
    /** What to listen for next time, after a mistake. */
    val hint: ListeningHint? = null,
    val levelChange: Words? = null,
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
    val materialTitle: Words = Words.NONE,
    val warning: Words? = null,
    /** Whether a question is being prepared. The one before stays on the screen meanwhile. */
    val loading: Boolean = false,
    /** Whether the last question could not be loaded, so the listener has to be able to ask for another. */
    val loadFailed: Boolean = false,
    val summary: SessionSummary? = null,
    val mode: TrainingMode = TrainingMode.TEST,
    /** The channel check that is heard instead of everything else. */
    val activeCheck: ChannelCheck? = null,
    /** The hearing calibration under way, which is heard instead of everything else too. */
    val calibration: CalibrationState? = null,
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

    /** Of the track in the question. A test signal can need another one meanwhile. */
    private var questionSampleRate = DEFAULT_SAMPLE_RATE

    /** The next question being prepared; rendering a mix check takes about a second. */
    private var loading: Job? = null

    /** For questions that render their own versions: the reference and those versions. */
    private var comparison: RenderedComparison? = null

    /** For ring-out: the system that is playing, whose notch can be turned. */
    private var liveSystem: SweepableSystem? = null

    /** For mix balance: the channels that are playing, whose faders can be moved. */
    private var channels: MixSetup? = null

    /** Where the listener left the faders, in dB, to go back to from the reference. */
    private var listenerMix: List<Double> = emptyList()

    private var countdown: Job? = null

    /** False while the app is out of sight, when nothing may start playing. */
    private val onScreen = MutableStateFlow(true)
    private var playingWhenLeft = false

    /** Handed the summaries when a session ends, so statistics can be saved. */
    private var recordSession: (List<SessionSummary>) -> Unit = {}

    /** Handed the exercise and its new level the moment that changes. */
    private var recordLevel: (String, Int) -> Unit = { _, _ -> }

    /** What the calibration under way measures anew, and what to do with the result. */
    private var profile = ListeningProfile.untested()
    private var recordProfile: (ListeningProfile) -> Unit = {}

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
            _state.update { it.copy(warning = entry.workingTitle + Words(" is not there yet.", " gibt es noch nicht.")) }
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
        onLevelReached: (categoryId: String, level: Int) -> Unit = { _, _ -> },
    ) {
        val trainable = materials.filter { catalog.canTrainOn(it) }
        if (trainable.isEmpty()) {
            val reason = materials.firstNotNullOfOrNull { catalog.trainingBlockedReason(it) }
            _state.update { it.copy(warning = reason ?: Words("Choose at least one song.", "Wähl mindestens ein Lied aus.")) }
            return
        }

        recordSession = onSessionRecorded
        recordLevel = onLevelReached

        // What is still under way belongs to the session this one replaces.
        loading?.cancel()
        countdown?.cancel()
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
                categoryId = first.id,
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

                // Tracks in a pool may differ in sample rate, and the output
                // follows the material rather than resampling it.
                val material = presentation.material
                val exercise = presentation.exercise
                val mix = (exercise as? MixBalanceExercise)?.let {
                    // Every channel is rendered here, so that moving a fader
                    // later costs nothing.
                    withContext(Dispatchers.Default) {
                        it.buildSetup(presentation.level, Random.Default, material.metadata.sampleRate)
                    }
                }

                // Out of sight, the question waits for the listener to return.
                onScreen.first { it }

                currentQuestion = presentation.question
                currentLevel = presentation.level
                currentExercise = exercise
                questionShownAt = System.currentTimeMillis()

                val system = (exercise as? FeedbackNotchExercise)
                    ?.createSweepableSystem(presentation.level, presentation.question)
                liveSystem = system
                channels = mix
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
                questionSampleRate = material.metadata.sampleRate
                if (rendered != null) {
                    // The controller has already rendered this version, so
                    // nothing heavy runs here on the UI thread.
                    audioEngine.setSourcePair(
                        rendered.reference.loop,
                        rendered.version(presentation.question.correctOption.value),
                    )
                } else {
                    mix?.source?.seekRandom()
                    audioEngine.setSource(mix?.source ?: material.loop)
                    audioEngine.setEffect(system?.chain ?: presentation.question.effect)
                }
                // The answer to a ring-out question silenced the one before.
                audioEngine.isPaused = false

                // The notch opens in the middle of its range, which tells
                // nothing about where the ringing is.
                val sweep = system?.let {
                    presentation.question.matchRange?.let { range -> Sweep(range, it.notchFrequencyHz) }
                }

                _state.update {
                    it.copy(
                        loading = false,
                        categoryId = presentation.categoryId,
                        categoryTitle = presentation.categoryTitle,
                        instruction = Instructions.of(exercise, presentation.question),
                        referenceLabel = exercise.referenceLabel,
                        processedLabel = exercise.processedLabel,
                        referenceHidden = withheld,
                        level = presentation.question.level,
                        trial = presentation.trial,
                        totalTrials = presentation.totalTrials,
                        progress = presentation.progress,
                        curves = SweepPlot.of(exercise, presentation.question, presentation.level, sweep?.valueHz),
                        optionLabels = presentation.question.options.map { option -> option.label },
                        optionBadges = presentation.question.options.map { option -> option.badge },
                        selectedIndex = null,
                        correctIndex = null,
                        sweep = sweep,
                        faders = mix?.let { Faders(it.channelNames, it.positions()) },
                        clock = presentation.timeLimitSeconds?.let { limit -> Clock(limit) },
                        revealAnswer = false,
                        feedback = null,
                        hint = null,
                        levelChange = null,
                        activePath = if (twoIntervals) ComparisonPath.A else startPath,
                        activeSlot = if (twoIntervals) FIRST else null,
                        audition = null,
                        isPlaying = true,
                        materialTitle = mix?.title ?: material.metadata.title,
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
        throw UnsupportedMaterialException.unreadable(reference, e)
    }

    fun select(index: Int) {
        if (_state.value.revealAnswer) return
        // A plot can show curves that are not answers.
        if (index !in _state.value.optionLabels.indices) return
        _state.update { it.copy(selectedIndex = index) }
    }

    /** Turns the notch of a ring-out question, which is heard at once. */
    fun sweepTo(hz: Double) {
        val system = liveSystem ?: return
        val sweep = _state.value.sweep ?: return
        if (_state.value.revealAnswer) return

        startClock()
        // Whole hertz: as fine as anyone hears, and as the screen can show.
        val value = round(hz).coerceIn(sweep.range)
        // The notch that is playing is turned, not replaced. A new one would
        // start the howl again and duck the sound at every step.
        system.notchFrequencyHz = value
        audioEngine.selectedPath = ComparisonPath.B
        _state.update {
            it.copy(
                sweep = sweep.copy(valueHz = value),
                curves = SweepPlot.curves(value),
                activePath = ComparisonPath.B,
            )
        }
    }

    /** Moves one fader of a mix balance question, which is heard at once. */
    fun moveFader(index: Int, position: Double) {
        val mix = channels ?: return
        val faders = _state.value.faders ?: return
        if (_state.value.revealAnswer || index !in faders.positions.indices) return

        mix.setPosition(index, position)
        val positions = faders.positions.toMutableList().also { it[index] = position }
        _state.update { it.copy(faders = faders.copy(positions = positions)) }
    }

    fun switchTo(path: ComparisonPath) {
        channels?.let { return hearMix(it, path) }
        // A hidden reference stays hidden until the answer is in, however it
        // is asked for.
        if (comparison?.canHear(path, _state.value.revealAnswer) == false) return
        // Once it is answered B is the correct answer, whatever it played last.
        if (path == ComparisonPath.B && _state.value.revealAnswer) return auditionCorrect()
        if (path == ComparisonPath.B) startClock()
        audioEngine.selectedPath = path
        audioEngine.isPaused = false
        _state.update { it.copy(activePath = path, audition = null, isPlaying = true) }
    }

    /** The listener's mix and the reference are the same channels, so it is the faders that move. */
    private fun hearMix(mix: MixSetup, path: ComparisonPath) {
        // Before the answer there is no reference to hear.
        if (!_state.value.revealAnswer) return
        if (path == ComparisonPath.B) mix.applyReference() else mix.applyListenerMix(listenerMix)
        _state.update { it.copy(activePath = path) }
    }

    /**
     * Starts the time limit, if there is one. It trains reacting to the
     * ringing, so it does not run before that has been heard.
     */
    private fun startClock() {
        val clock = _state.value.clock ?: return
        if (clock.running) return
        _state.update { it.copy(clock = clock.copy(running = true)) }
        countdown = viewModelScope.launch {
            for (left in clock.limitSeconds - 1 downTo 0) {
                delay(1000)
                // Out of sight nothing is heard, so no time passes either.
                onScreen.first { it }
                _state.update { it.copy(clock = it.clock?.copy(secondsLeft = left)) }
            }
            commit(outOfTime = true)
        }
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

    /** Commits the selected answer, the notch where it stands, or the mix as it is. */
    fun submit() = commit(outOfTime = false)

    private fun commit(outOfTime: Boolean) {
        val activeController = controller ?: return
        val question = currentQuestion ?: return
        if (_state.value.revealAnswer) return
        // The controller moves on before the screen does, so an answer given
        // now would be scored against a question nobody has seen.
        if (loading?.isActive == true) return

        val answered = answerMix(activeController)
            ?: answerSweep(activeController, question)
            ?: answerOption(activeController, question)
            ?: return
        countdown?.cancel()
        val progress = activeController.progress()
        // At once, not at the end of the session: closing the app in between
        // must not take away a level that was reached.
        if (answered.mode.isRecorded && answered.levelChange != null) {
            answered.categoryId?.let { recordLevel(it, progress.currentLevel) }
        }

        _state.value = answered.copy(
            revealAnswer = true,
            referenceHidden = false,
            clock = null,
            feedback = if (outOfTime) OUT_OF_TIME + answered.feedback!! else answered.feedback,
            scorePercent = if (progress.answered == 0) 0.0
            else progress.correct * 100.0 / progress.answered,
            level = progress.currentLevel,
            progress = progress,
        )
    }

    private fun answerOption(controller: TrainingSessionController, question: Question): TrainingUiState? {
        val state = _state.value
        val exercise = currentExercise ?: return null
        val result = controller.answer(state.selectedIndex ?: return null, responseTimeMs())
        return state.copy(
            correctIndex = question.correctIndex,
            // B becomes "Correct" at this moment. If it is playing, that
            // button has to show it.
            audition = Audition.CORRECT.takeIf {
                state.activePath == ComparisonPath.B && state.activeSlot == null
            },
            feedback = Verdicts.choice(result),
            hint = ListeningHints.after(exercise, result),
            levelChange = result.levelChange?.let(Verdicts::levelChange),
        )
    }

    private fun answerSweep(controller: TrainingSessionController, question: Question): TrainingUiState? {
        val state = _state.value
        val sweep = state.sweep ?: return null
        val target = question.matchTarget ?: return null
        val exercise = currentExercise ?: return null
        val result = controller.answerMatch(sweep.valueHz, responseTimeMs())
        val correct = result.answered.isCorrect

        // A howl that has been answered is only noise. The buttons bring back
        // either frequency.
        audioEngine.isPaused = true
        return state.copy(
            isPlaying = false,
            sweep = sweep.copy(targetHz = target, correct = correct),
            curves = SweepPlot.curves(sweep.valueHz, target),
            feedback = Verdicts.ring(exercise, target, sweep.valueHz, result),
            hint = if (correct) null else ListeningHints.forAnswer(exercise, target, sweep.valueHz),
            levelChange = result.levelChange?.let(Verdicts::levelChange),
        )
    }

    private fun answerMix(controller: TrainingSessionController): TrainingUiState? {
        val state = _state.value
        val mix = channels ?: return null
        val faders = state.faders ?: return null
        val offsets = mix.currentOffsetsDb()
        // The worst channel counts. An average would let one that cannot be
        // heard hide behind the ones that are right.
        val result = controller.answerMatch(mix.worstErrorDb(offsets), responseTimeMs())

        listenerMix = offsets
        val outBy = mix.deviationsDb(offsets)
        val measuredAgainst = mix.anchorChannel.takeUnless { mix.anchorIsOut(offsets) }
        return state.copy(
            faders = faders.copy(
                verdict = FaderVerdict(
                    belongsAt = mix.referencePositions(loudnessDb = offsets[0] - outBy[0]),
                    outByDb = outBy,
                    measuredAgainst = measuredAgainst,
                    toleranceDb = mix.toleranceDb,
                ),
            ),
            feedback = Verdicts.balance(mix, offsets, result.answered.isCorrect),
            levelChange = result.levelChange?.let(Verdicts::levelChange),
        )
    }

    private fun responseTimeMs(): Long = System.currentTimeMillis() - questionShownAt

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
        val value = _state.value.sweep?.valueHz
            ?: question.options.getOrNull(_state.value.selectedIndex ?: return)?.value
            ?: return
        audition(value, Audition.YOURS)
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

        audioEngine.setEffect(
            if (exercise is FeedbackNotchExercise) {
                // The howl at the frequency itself. A notch that misses would
                // only teach that it missed.
                exercise.createRingAt(value, level)
            } else {
                activeController.auditionEffectFor(value, question, level, exercise)
            },
        )
        audioEngine.selectedPath = ComparisonPath.B
        audioEngine.isPaused = false
        _state.update { it.copy(isPlaying = true) }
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
        // A channel check is over now. A calibration waits for the listener as a question does.
        playingWhenLeft = (controller != null || _state.value.calibration != null) && audioEngine.isRunning
        onScreen.value = false
        // In this order: the end of a check brings back the sound of the question.
        stopCheck()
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

    /** Plays [check] instead of everything else, or stops it if it is the one that plays. */
    fun toggleCheck(check: ChannelCheck) {
        if (_state.value.activeCheck == check) return stopCheck()
        playTestSignal { ChannelCheckSignal.build(check, it) }
        _state.update { it.copy(activeCheck = check) }
    }

    /** Ends a channel check. A question that it interrupted goes on as it was. */
    fun stopCheck() {
        if (_state.value.activeCheck == null) return
        endTestSignal()
        _state.update { it.copy(activeCheck = null) }
    }

    /** Measures which tones the listener hears. [onMeasured] is handed [profile] with the result. */
    fun startCalibration(profile: ListeningProfile, onMeasured: (ListeningProfile) -> Unit) {
        stopCheck()
        this.profile = profile
        recordProfile = onMeasured
        calibrate(CalibrationState(profile.perEar))
    }

    fun confirmCalibrationLevel() = calibrate(_state.value.calibration?.levelIsSet())

    fun answerCalibration(heard: Boolean) = calibrate(_state.value.calibration?.answered(heard))

    /** Shows and plays [step]. After the last one the result is saved. */
    private fun calibrate(step: CalibrationState?) {
        if (step == null) return
        if (step.stage == CalibrationStage.DONE) {
            cancelCalibration()
            return recordProfile(step.addTo(profile, audioEngine.outputTrimDb))
        }
        playTestSignal { checkNotNull(step.signal(it)) }
        _state.update { it.copy(calibration = step) }
    }

    fun cancelCalibration() {
        endTestSignal()
        _state.update { it.copy(calibration = null) }
    }

    /** Plays a signal without any processing. An open question waits until [endTestSignal]. */
    private fun playTestSignal(build: (sampleRate: Int) -> LoopBuffer) {
        if (!audioEngine.isRunning || audioEngine.sampleRate < Calibration.MIN_SAMPLE_RATE) audioEngine.start(DEFAULT_SAMPLE_RATE)
        audioEngine.testSignal = build(audioEngine.sampleRate)
    }

    private fun endTestSignal() {
        audioEngine.testSignal = null
        when {
            controller == null -> audioEngine.stop()
            audioEngine.sampleRate != questionSampleRate -> audioEngine.start(questionSampleRate)
        }
    }

    /** Leaves the session. Ended early, it still counts as far as it went. */
    fun stop() {
        // A question that arrived after this would start playing on its own.
        loading?.cancel()
        countdown?.cancel()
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

        private val OUT_OF_TIME = Words("The time is up, so your last setting counts. ", "Die Zeit ist um, also zählt deine letzte Einstellung. ")

        /** The presentation called "1". */
        private const val FIRST = 0
    }
}

