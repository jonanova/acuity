package com.upmixtrainer.desktop.ui

import com.upmixtrainer.desktop.audio.AudioOutputUnavailableException
import com.upmixtrainer.desktop.audio.DesktopAudioEngine
import com.upmixtrainer.desktop.media.DesktopFileProvider
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.dsp.ChannelCheckSignal
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.FeedbackResonanceEffect
import com.upmixtrainer.dsp.NotchFilterEffect
import com.upmixtrainer.dsp.ResponseCurve
import com.upmixtrainer.dsp.ResponseGrid
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.ProgramMaterial
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.UnsupportedMaterialException
import com.upmixtrainer.training.AnswerResult
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.FocusPlan
import com.upmixtrainer.training.ListeningHint
import com.upmixtrainer.training.ListeningHints
import com.upmixtrainer.training.MixedPlan
import com.upmixtrainer.training.RotationMode
import com.upmixtrainer.training.SessionPlan
import com.upmixtrainer.training.Ear
import com.upmixtrainer.training.EarRange
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.TaskType
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.WeakSpot
import com.upmixtrainer.training.WeakSpotAnalysis
import com.upmixtrainer.training.LevelDefinition
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.training.Exercise
import com.upmixtrainer.training.FeedbackNotchExercise
import com.upmixtrainer.dsp.StemMixSource
import com.upmixtrainer.training.MixBalanceExercise
import com.upmixtrainer.training.MixCheckExercise
import com.upmixtrainer.training.MixCheckReport
import com.upmixtrainer.training.MixSetup
import com.upmixtrainer.training.PartScore
import com.upmixtrainer.training.SweepableSystem
import com.upmixtrainer.training.Question
import com.upmixtrainer.training.RenderedComparison
import com.upmixtrainer.training.SessionConfig
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TrainingSessionController
import com.upmixtrainer.training.TrainingStatistics
import com.upmixtrainer.training.distancePhrase
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Outcome of the question just answered, for the verdict banner. */
enum class Verdict { NONE, CORRECT, WRONG }

/** Stages of the calibration wizard, in the order they run. */
enum class CalibrationStage { SET_LEVEL, HIGH_END, LOW_END, DONE }

/**
 * Progress through the headphone calibration wizard.
 *
 * Calibration is per listening setup rather than per person: a tone you cannot
 * hear might be your ears or might be your headphones, and for choosing which
 * options to offer the distinction does not matter. What does matter is that
 * the answer changes completely when you change headphones.
 *
 * The level step comes first and is not optional. A frequency range measured
 * at whatever volume happened to be set is not a measurement of the setup, it
 * is a measurement of the volume knob, and every result after it would inherit
 * that error.
 */
data class CalibrationState(
    val stage: CalibrationStage,
    val ear: Ear,
    val index: Int = 0,
    val frequencyHz: Double = 0.0,
    val trimDb: Double = -12.0,
    val leftHigh: Double? = null,
    val leftLow: Double? = null,
    val rightHigh: Double? = null,
    val rightLow: Double? = null,
) {
    val prompt: String
        get() = when (stage) {
            CalibrationStage.SET_LEVEL ->
                "Set a comfortable listening level"

            CalibrationStage.HIGH_END ->
                "${ear.label} ear: can you hear this tone?"

            CalibrationStage.LOW_END ->
                "${ear.label} ear: can you hear this tone?"

            CalibrationStage.DONE -> "Done"
        }

    val explanation: String
        get() = when (stage) {
            CalibrationStage.SET_LEVEL ->
                "Raise the volume until this noise is clearly audible but still comfortable, " +
                    "as if you were about to work for an hour. Everything measured after this " +
                    "is relative to the level you set here, so a level that is too low would " +
                    "make the whole calibration meaningless."

            CalibrationStage.HIGH_END ->
                "Working down from the top. Answer honestly: claiming to hear something you " +
                    "cannot means the trainer will keep asking you to identify it."

            CalibrationStage.LOW_END ->
                "Working up from the bottom. Small headphones often roll off well above " +
                    "what you would expect."

            CalibrationStage.DONE -> ""
        }
}

/** Which processed version is being auditioned after the answer is revealed. */
enum class AuditionTarget { NONE, CORRECT, CHOSEN }

data class DesktopUiState(
   /** Which rail destination the working area is showing. */
    val destination: Destination = Destination.TRAIN,
    /** Whether the Preferences modal is open. */
    val showPreferences: Boolean = false,
    val inSession: Boolean = false,
    val tracks: List<MaterialReference> = emptyList(),
    /** True when training will fall back to the built-in set. */
    val usingFallbackMaterial: Boolean = false,
    val missingTrackCount: Int = 0,
    val categoryId: String = "cat03-band-id",
    val rotationMode: RotationMode = RotationMode.MIXED,
    val sessionMode: TrainingMode = TrainingMode.PRACTICE,
    val mixedCategoryIds: Set<String> = emptySet(),
    val questionCount: Int = 20,
    val compensateLevel: Boolean = true,
    val categoryTitle: String = "",
    val instruction: String = "",
    val referenceLabel: String = "A",
    val processedLabel: String = "B",
    /**
     * Whether there is a second version to switch to yet.
     *
     * Mix balance has nothing to compare against until the answer is
     * committed, because the reference balance is the answer. Mix check hides
     * its balanced mix until then on the last levels.
     */
    val comparisonAvailable: Boolean = true,
    val level: Int = 1,
    val levelName: String = "",
    val trial: Int = 0,
    val totalTrials: Int = 20,
    val scorePercent: Double = 0.0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val correctStreak: Int = 0,
    val correctToAdvance: Int = 3,
    val wrongToRegress: Int = 2,
    val atTopLevel: Boolean = false,
    val curves: List<ResponseCurve> = emptyList(),
    val optionLabels: List<String> = emptyList(),
    val optionBadges: List<String> = emptyList(),
    val selectedIndex: Int? = null,
    val correctIndex: Int? = null,
    val revealAnswer: Boolean = false,
    val verdict: Verdict = Verdict.NONE,
    val feedback: String? = null,
    val hint: ListeningHint? = null,
    val levelChangeMessage: String? = null,
    val categoryChanged: Boolean = false,
    val trialOutcomes: List<Boolean> = emptyList(),
    val activePath: ComparisonPath = ComparisonPath.A,
    val audition: AuditionTarget = AuditionTarget.NONE,
    val isPaused: Boolean = false,
    val activeCheck: ChannelCheck? = null,
    val profile: ListeningProfile = ListeningProfile.untested(),
    val calibration: CalibrationState? = null,
    val weakSpots: List<WeakSpot> = emptyList(),
    val isDiscrimination: Boolean = false,
    val isMatch: Boolean = false,
    val matchValueHz: Double = 1000.0,
    val matchRange: ClosedFloatingPointRange<Double> = 100.0..10_000.0,
    val matchTargetHz: Double? = null,
    /** Mix balance: one fader per channel, offsets in dB. */
    val faderNames: List<String> = emptyList(),
    /** Fader positions on an arbitrary 0 to 100 scale, as a console shows them. */
    val faderPositions: List<Double> = emptyList(),
    /** Where each fader belongs, revealed after committing. */
    val faderReferencePositions: List<Double>? = null,
    /**
     * How far each fader ended from the reference balance, in dB.
     *
     * Relative to the anchor channel, so a mix that is correctly balanced but
     * globally louder shows zeros rather than a uniform offset.
     */
    val faderDeviationsDb: List<Double>? = null,
    /** The channel the deviations are measured against, or null if that is the one that is out. */
    val anchorChannel: Int? = null,
    /** What they are measured against, in words. */
    val anchorName: String = "",
    /** How close each fader has to be to count, in dB. */
    val matchTolerance: Double = 0.0,
    val timeLimitSeconds: Int? = null,
    val secondsRemaining: Int? = null,
    val timedOut: Boolean = false,
    val correctAnswerLabel: String? = null,
    /** What the listener answered; null if that is the correct answer itself. */
    val chosenAnswerLabel: String? = null,
    val nowPlaying: String = "",
    /**
     * How many times different material was asked for this session.
     *
     * Shown rather than hidden: swapping unsuitable material is legitimate,
     * but a run with twenty swaps in it is a different kind of run from one
     * with none, and the listener should be able to see that.
     */
    val takeChanges: Int = 0,
    /** Whether the question plays a mix built for it, not a track from the library. */
    val generatedMix: Boolean = false,
    val outputDescription: String = "",
    val outputTrimDb: Double = -6.0,
    val message: String? = null,
    val summary: SessionSummary? = null,
    /** Score per part from the session just finished; empty without mix check questions. */
    val mixCheckScores: List<PartScore> = emptyList(),
    val statistics: TrainingStatistics = TrainingStatistics(),
    val storeLocation: String = "",
    /** Manual section to open when the manual is shown. */
    val helpSectionId: String? = null,
    val busy: Boolean = false,
    /** True when the last question asked for could not be loaded; [message] says why. */
    val loadFailed: Boolean = false,
) {
    /** Always startable: with no files the built-in set is used. */
    val canStart: Boolean get() = !busy

    /** Nothing left to answer on the screen: the next step is a question, new or tried again. */
    val canContinue: Boolean get() = revealAnswer || loadFailed

    /**
     * Whether a different take can be asked for.
     *
     * Mix balance and mix check mix a band themselves and never use the
     * library, so there is nothing to swap there.
     */
    val canChangeTake: Boolean
        get() = inSession && !canContinue && !busy && faderNames.isEmpty() && !generatedMix

    /** Whether there is enough recorded history to point at a weakness. */
    val hasWeakSpots: Boolean
        get() = com.upmixtrainer.training.WeakSpotAnalysis.hasWeakSpots(statistics)
    val answeredCount: Int get() = correctCount + wrongCount
}

/**
 * Application state for the desktop harness.
 *
 * Settings and statistics are written to disk on every change, so closing the
 * app is never a way to lose training history.
 */
class DesktopTrainerModel(
    private val scope: CoroutineScope,
    private val engine: DesktopAudioEngine = DesktopAudioEngine(),
    private val provider: DesktopFileProvider = DesktopFileProvider(),
    private val builtIn: BuiltInSignalProvider = BuiltInSignalProvider(),
    private val store: TrainerStore = TrainerStore(desktopDataDirectory()),
) {

    private val _state = MutableStateFlow(DesktopUiState())
    val state: StateFlow<DesktopUiState> = _state.asStateFlow()

    private var settings: TrainerSettings = TrainerSettings()
    private var statistics: TrainingStatistics = TrainingStatistics()

    private var controller: TrainingSessionController? = null
    private var currentQuestion: Question? = null
    private var currentLevel: LevelDefinition? = null

    /** Category of the question on the screen. The controller's own may be one question ahead. */
    private var currentExercise: Exercise? = null

    /** The next question being prepared; rendering a mix check takes about a second. */
    private var loading: Job? = null
    private var questionShownAt = 0L
    private var countdown: Job? = null
    private var countdownStarted = false

    /** The live notch, held so a sweep can retune it without rebuilding. */
    private var sweepable: SweepableSystem? = null
    private var profile: ListeningProfile = ListeningProfile.untested()

    /** For mix questions: which channel was actually pulled down. */
    private var mixSetup: MixSetup? = null

    /** For questions that render their own versions: the reference and those versions. */
    private var comparison: RenderedComparison? = null

    /** The listener's own fader positions, kept so A/B can return to them. */
    private var listenerMixOffsets: List<Double> = emptyList()

    init {
        restore()
    }

    /** Reloads settings and statistics saved by a previous run. */
    private fun restore() {
        settings = store.loadSettings()
        statistics = store.loadStatistics()

        // Files can be moved or deleted between runs, so each remembered path
        // is checked rather than assumed.
        var missing = 0
        for (path in settings.trackPaths) {
            val file = File(path)
            if (file.isFile) provider.add(file) else missing += 1
        }

        engine.outputTrimDb = settings.outputTrimDb
        profile = settings.profile

        scope.launch {
            val tracks = provider.list()
            _state.update {
                it.copy(
                    tracks = tracks,
                    missingTrackCount = missing,
                    categoryId = settings.categoryId,
                    rotationMode = runCatching { RotationMode.valueOf(settings.rotationMode) }
                        .getOrDefault(RotationMode.MIXED),
                    sessionMode = runCatching { TrainingMode.valueOf(settings.sessionMode) }
                        .getOrDefault(TrainingMode.PRACTICE),
                    mixedCategoryIds = settings.mixedCategoryIds.toSet()
                        .ifEmpty { CategoryRegistry.availableExercises.map { e -> e.id }.toSet() },
                    questionCount = settings.questionCount,
                    compensateLevel = settings.compensateLevel,
                    outputTrimDb = settings.outputTrimDb,
                    statistics = statistics,
                    profile = profile,
                    weakSpots = WeakSpotAnalysis.weakSpots(statistics),
                    storeLocation = store.location.absolutePath,
                    message = restoreMessage(tracks.size, missing),
                )
            }
        }
    }

    private fun restoreMessage(loaded: Int, missing: Int): String? = when {
        missing > 0 -> "$loaded track(s) restored. $missing could not be found and were removed."
        loaded > 0 -> null
        else -> null
    }

    private fun persistSettings(transform: (TrainerSettings) -> TrainerSettings) {
        settings = transform(settings)
        store.saveSettings(settings)
    }

    private fun persistStatistics(updated: TrainingStatistics) {
        statistics = updated
        store.saveStatistics(updated)
        _state.update {
            it.copy(statistics = updated, weakSpots = WeakSpotAnalysis.weakSpots(updated))
        }
    }

   /**
     * Moves the working area to a rail destination.
     *
     * Leaving the manual or the statistics returns to whatever Train means at
     * that moment, which is the session if one is running and the start screen
     * otherwise. The listener never has to know which of those two it is.
     */
    fun navigateTo(destination: Destination) {
        _state.update { it.copy(destination = destination) }
    }

    fun openPreferences() = _state.update { it.copy(showPreferences = true) }

    fun closePreferences() {
        // A check signal left running would be the source for the first
        // question of the next session.
        if (_state.value.activeCheck != null) stopCheck()
        _state.update { it.copy(showPreferences = false) }
    }

    /**
     * Opens the manual at the page for the category being trained.
     *
     * Context matters here: someone stuck mid-session wants the guidance for
     * the thing in front of them, not a contents page.
     */
    fun openHelpForCurrentCategory() {
        val sectionId = currentExercise?.let { Manual.forCategory(it.id)?.id }
        openHelp(sectionId)
    }

    /**
     * Opens the manual, optionally at a section.
     *
     * Moves the rail as well as the content. The working area renders from
     * [DesktopUiState.destination], so setting anything else leaves the help
     * button looking broken.
     */
    fun openHelp(sectionId: String? = null) {
        _state.update {
            it.copy(
                destination = Destination.MANUAL,
                showPreferences = false,
                helpSectionId = sectionId,
            )
        }
    }

    fun addFiles(files: List<File>) {
        files.forEach { file ->
            if (file.isDirectory) provider.addFolder(file) else provider.add(file)
        }
        files.firstOrNull()?.let { first ->
            val folder = if (first.isDirectory) first else first.parentFile
            persistSettings { it.copy(lastFolder = folder?.absolutePath) }
        }
        refreshTracks()
    }

    fun addFolder(folder: File) {
        provider.addFolder(folder)
        persistSettings { it.copy(lastFolder = folder.absolutePath) }
        refreshTracks()
    }

    fun removeTrack(reference: MaterialReference) {
        provider.remove(reference)
        refreshTracks()
    }

    fun clearTracks() {
        provider.clear()
        refreshTracks()
    }

    /** The folder last used, so the picker opens where the user left off. */
    fun lastFolder(): File? = settings.lastFolder?.let(::File)?.takeIf { it.isDirectory }

    private fun refreshTracks() {
        scope.launch {
            val tracks = provider.list()
            persistSettings { it.copy(trackPaths = tracks.map { track -> track.externalId }) }
            _state.update {
                it.copy(
                    tracks = tracks,
                    missingTrackCount = 0,
                    message = poolAdvice(tracks.size),
                )
            }
        }
    }

    /**
     * Nudges the user toward the pool size the training design assumes, without
     * blocking them from trying a smaller one.
     */
    private fun poolAdvice(count: Int): String? = when {
        count == 0 -> null
        count < MaterialPool.MIN_RECOMMENDED ->
            "$count track(s) loaded. ${MaterialPool.MIN_RECOMMENDED} to " +
                "${MaterialPool.MAX_RECOMMENDED} works best: with fewer, you start " +
                "recognising the passage instead of the processing."

        count > MaterialPool.MAX_RECOMMENDED ->
            "$count tracks loaded. Only the first ${MaterialPool.MAX_RECOMMENDED} are " +
                "kept in memory at once, so some will be re-decoded during a session."

        else -> "$count tracks loaded."
    }

    fun setCategory(id: String) {
        persistSettings { it.copy(categoryId = id) }
        _state.update { it.copy(categoryId = id) }
    }

    fun setRotationMode(mode: RotationMode) {
        persistSettings { it.copy(rotationMode = mode.name) }
        _state.update { it.copy(rotationMode = mode) }
    }

    /**
     * Chooses between practice and assessment.
     *
     * Practice keeps every on-screen score and the adaptive ladder, but writes
     * nothing to the lifetime history, so trying a new category cannot dent a
     * measured result.
     */
    fun setSessionMode(mode: TrainingMode) {
        persistSettings { it.copy(sessionMode = mode.name) }
        _state.update { it.copy(sessionMode = mode) }
    }

    /**
     * Adds or removes a category from the mixed rotation. The last remaining
     * category cannot be removed, because a mixed session with nothing in it
     * has nothing to train.
     */
    fun toggleMixedCategory(id: String) {
        val current = _state.value.mixedCategoryIds
        val updated = if (id in current) {
            if (current.size <= 1) current else current - id
        } else {
            current + id
        }
        persistSettings { it.copy(mixedCategoryIds = updated.toList()) }
        _state.update { it.copy(mixedCategoryIds = updated) }
    }

    /**
     * Picks a category, doing whatever the current rotation mode means.
     *
     * One entry point for one gesture. The picker shows a radio in focus mode
     * and a checkbox in mixed, and this is the other half of that: the same
     * click either moves the single focus or toggles membership.
     */
    fun chooseCategory(id: String) {
        if (_state.value.rotationMode == RotationMode.FOCUS) {
            setCategory(id)
        } else {
            toggleMixedCategory(id)
        }
    }

    /** Puts every playable category into the rotation. */
    fun selectAllCategories() {
        val all = CategoryRegistry.playableIds.toSet()
        persistSettings { it.copy(mixedCategoryIds = all.toList()) }
        _state.update { it.copy(mixedCategoryIds = all) }
    }

    /**
     * Empties the rotation down to a single category.
     *
     * Not to nothing: a mixed session with no categories cannot run, and
     * leaving the listener holding an unstartable session is worse than
     * keeping one thing selected for them.
     */
    fun clearCategorySelection() {
        val keep = setOfNotNull(CategoryRegistry.playableIds.firstOrNull())
        persistSettings { it.copy(mixedCategoryIds = keep.toList()) }
        _state.update { it.copy(mixedCategoryIds = keep) }
    }

    /**
     * Selects the categories the listener is measurably worst at.
     *
     * Reads recorded statistics only, so practice runs cannot talk you into
     * drilling something you are actually fine at. Categories never assessed
     * are excluded by the analysis: unknown is not the same as weak.
     */
    fun selectWeakestCategories() {
        val weak = WeakSpotAnalysis.weakSpots(statistics, limit = 4).map { it.categoryId }
        if (weak.isEmpty()) return
        if (_state.value.rotationMode == RotationMode.FOCUS) {
            setCategory(weak.first())
            return
        }
        persistSettings { it.copy(mixedCategoryIds = weak) }
        _state.update { it.copy(mixedCategoryIds = weak.toSet()) }
    }

    fun setQuestionCount(count: Int) {
        persistSettings { it.copy(questionCount = count) }
        _state.update { it.copy(questionCount = count) }
    }

    fun setCompensateLevel(value: Boolean) {
        persistSettings { it.copy(compensateLevel = value) }
        _state.update { it.copy(compensateLevel = value) }
    }

    fun setOutputTrimDb(value: Double) {
        engine.outputTrimDb = value
        persistSettings { it.copy(outputTrimDb = value) }
        _state.update { it.copy(outputTrimDb = value) }
    }

    fun startSession() {
        val current = _state.value

        // With no files loaded, train on the built-in set rather than
        // refusing to start. It is a worse diet than real music, but a trainer
        // that does nothing until you find files is worse still.
        val pool = current.tracks.ifEmpty { BuiltInSignalProvider.SIGNALS }
        _state.update { it.copy(usingFallbackMaterial = current.tracks.isEmpty()) }

        // A check signal left running would be the source for the first
        // question, so it is always stopped before training starts.
        if (current.activeCheck != null) stopCheck()
        val plan: SessionPlan = if (current.rotationMode == RotationMode.FOCUS) {
            FocusPlan(current.categoryId)
        } else {
            val chosen = current.mixedCategoryIds
                .filter { id -> CategoryRegistry.entry(id).exercise != null }
                .ifEmpty { CategoryRegistry.availableExercises.map { it.id } }
            MixedPlan(chosen)
        }

        // Every category resumes at the level it was last left at, so mixing
        // does not throw away progress made while focusing.
        val startLevels = plan.categoryIds.associateWith { statistics.resumeLevel(it) }

        controller = TrainingSessionController(
            plan = plan,
            pool = MaterialPool(pool),
            config = SessionConfig(
                questionCount = current.questionCount,
                mode = current.sessionMode,
                compensateLevel = current.compensateLevel,
            ),
            startLevels = startLevels,
            profile = profile,
        )

        // The last session may have ended on an open question. Until the first
        // new one arrives there is nothing to show, choose or answer.
        currentQuestion = null
        currentExercise = null
        _state.update {
            it.copy(
                revealAnswer = false,
                selectedIndex = null,
                categoryTitle = "",
                instruction = "",
                optionLabels = emptyList(),
                optionBadges = emptyList(),
                curves = emptyList(),
                faderNames = emptyList(),
                isMatch = false,
                isDiscrimination = false,
                timeLimitSeconds = null,
                timedOut = false,
                destination = Destination.TRAIN,
                showPreferences = false,
                inSession = true,
                totalTrials = current.questionCount,
                scorePercent = 0.0,
                correctCount = 0,
                wrongCount = 0,
                trialOutcomes = emptyList(),
                summary = null,
                mixCheckScores = emptyList(),
                message = null,
                verdict = Verdict.NONE,
                hint = null,
                activeCheck = null,
                levelChangeMessage = null,
            )
        }

        nextQuestion()
    }

    /**
     * Makes sure the output runs at [sampleRate].
     *
     * Changing the rate closes the output first. If it cannot be opened at the
     * new one it goes back to the old, so the question on the screen can still
     * be heard.
     */
    private fun openOutput(sampleRate: Int) {
        if (engine.isRunning && engine.sampleRate == sampleRate) return
        val previous = engine.sampleRate.takeIf { engine.isRunning }
        try {
            engine.start(sampleRate)
        } catch (e: Exception) {
            if (previous != null) runCatching { engine.start(previous) }
            throw e
        }
        engine.outputTrimDb = _state.value.outputTrimDb
    }

    /**
     * Points the engine at [material] and applies [effect].
     *
     * Files keep their own sample rate — the provider deliberately does not
     * resample, so the render core follows the material instead. That makes
     * restarting the engine on a rate change mandatory rather than an
     * optimisation: feeding 44.1 kHz samples to a stream still running at
     * 48 kHz plays them about nine per cent fast, which is a semitone and a
     * half sharp.
     *
     * Both the new-question path and the change-of-track path go through here,
     * because having two copies of this rule is what allowed them to disagree.
     */
    private fun retargetEngine(material: ProgramMaterial, effect: StereoEffect) {
        openOutput(material.metadata.sampleRate)
        engine.setSource(material.loop)
        // Effects hold coefficients designed for one rate, so this has to
        // happen after any restart, not before.
        engine.setEffect(effect)
    }

    /**
     * Plays the same question on different programme material.
     *
     * Only the carrier changes — the answer, the level and the clock are all
     * left alone — so this cannot be used to hunt for an easier question. It
     * exists because some passages simply cannot express what is being asked,
     * and a trial decided by material rather than by listening measures
     * nothing.
     */
    fun useDifferentTake() {
        val activeController = controller ?: return
        val question = currentQuestion ?: return
        val level = currentLevel ?: return
        val exercise = currentExercise ?: return
        if (_state.value.revealAnswer || _state.value.busy) return
        // Mix balance and mix check build what they play and never use the
        // library, so there is nothing to swap.
        if (mixSetup != null || comparison != null) return

        _state.update { it.copy(busy = true) }
        scope.launch {
            try {
                val material = activeController.differentTake(::load)
                // A long file can still be decoding when the next question
                // arrives or the session ends, and must not play over either.
                if (controller !== activeController || currentQuestion !== question) return@launch
                if (material == null) {
                    _state.update { it.copy(busy = false) }
                    return@launch
                }

                // The ring-out chain carries live state, so its own chain goes
                // back in. Any other effect is built anew: the audio thread is
                // using the one of the question, and some empty their filters
                // when they are prepared again, which could end that thread.
                val effect = sweepable?.chain
                    ?: activeController.auditionEffectFor(question.correctOption.value, question, level, exercise)
                retargetEngine(material, effect)
                engine.selectedPath = ComparisonPath.A
                engine.isPaused = false

                _state.update {
                    it.copy(
                        busy = false,
                        activePath = ComparisonPath.A,
                        // The answer can come while the track loads, and light "Correct".
                        audition = AuditionTarget.NONE,
                        isPaused = false,
                        nowPlaying = material.metadata.title,
                        takeChanges = activeController.takeChanges,
                    )
                }
            } catch (e: Exception) {
                if (controller !== activeController || currentQuestion !== question) return@launch
                _state.update { it.copy(busy = false, message = e.message) }
            }
        }
    }

    fun nextQuestion() {
        val activeController = controller ?: return
        // Two questions prepared at once would show one and score the other.
        if (loading?.isActive == true) return
        _state.update { it.copy(busy = true, loadFailed = false, message = null) }

        loading = scope.launch {
            try {
                val presentation = activeController.nextQuestion(::load)

                if (presentation == null) {
                    engine.stop()
                    val summaries = activeController.summaries()
                    persistStatistics(statistics.recordAll(summaries))
                    val summary = activeController.summary()
                    // Recorded and over: a late track must not start playing,
                    // and another Enter must not record the session again.
                    controller = null
                    _state.update {
                        it.copy(
                            inSession = false,
                            summary = summary,
                            mixCheckScores = summaries
                                .firstOrNull { s -> s.exerciseId == MixCheckExercise.ID }
                                ?.let(MixCheckReport::of)
                                .orEmpty(),
                            busy = false,
                            destination = Destination.PROGRESS,
                        )
                    }
                    return@launch
                }

                val material = presentation.material
                val exerciseForAudio = presentation.exercise
                val question = presentation.question

                // Whatever can wait or fail comes first. Until the new question
                // is certain to play, the old one stays, replays included.
                //
                // The channels are mixed live, so moving a fader is heard
                // immediately. Reading them all is too much for the UI thread.
                val setup = if (exerciseForAudio is MixBalanceExercise) {
                    withContext(Dispatchers.Default) {
                        exerciseForAudio.buildSetup(
                            presentation.level,
                            kotlin.random.Random.Default,
                            material.metadata.sampleRate,
                        )
                    }
                } else {
                    null
                }
                openOutput(material.metadata.sampleRate)

                currentQuestion = question
                currentLevel = presentation.level
                currentExercise = exerciseForAudio
                questionShownAt = System.currentTimeMillis()
                stopCountdown()

                sweepable = null
                mixSetup = setup
                val rendered = presentation.comparison
                comparison = rendered
                val withheld = rendered?.referenceWithheld == true
                val startPath = if (withheld) ComparisonPath.B else ComparisonPath.A
                if (setup != null) {
                    setup.source.seekRandom()
                    engine.renderCore.setSource(setup.source)
                    engine.setEffect(com.upmixtrainer.dsp.BypassEffect)
                } else if (exerciseForAudio is FeedbackNotchExercise && question.isMatch) {
                    // One chain for the whole question; the slider turns the
                    // notch inside it rather than replacing it.
                    val system = exerciseForAudio.createSweepableSystem(presentation.level, question)
                    sweepable = system
                    retargetEngine(material, system.chain)
                } else if (rendered != null) {
                    // The path comes first: a hidden reference must not be
                    // selected at the moment it is loaded. Both versions come
                    // together, because the reference alone would be on B too.
                    engine.selectedPath = startPath
                    // The controller has already rendered this version, so
                    // nothing heavy runs here on the UI thread.
                    engine.renderCore.setSourcePair(
                        rendered.reference.loop,
                        rendered.version(question.correctOption.value),
                    )
                } else {
                    retargetEngine(material, question.effect)
                }
                engine.selectedPath = startPath
                // A new question always starts playing; staying paused across
                // the transition would look like the app had frozen.
                engine.isPaused = false

                val exercise = presentation.exercise
                val progress = presentation.progress
                // Start in the middle of the range, so the listener sweeps
                // toward the answer rather than being handed a starting point
                // that hints at it. The range of a mix is in dB, not a sweep.
                val sweepStart = question.matchRange?.takeIf { setup == null }
                    ?.let { r -> kotlin.math.sqrt(r.start * r.endInclusive) }
                _state.update {
                    it.copy(
                        categoryTitle = presentation.categoryTitle,
                        instruction = instructionFor(exercise.instructionKey) +
                            if (withheld) " The balanced mix stays hidden until you answer." else "",
                        referenceLabel = exercise.referenceLabel,
                        processedLabel = exercise.processedLabel,
                        categoryChanged = presentation.categoryChanged,
                        level = presentation.question.level,
                        levelName = presentation.level.name,
                        trial = presentation.trial,
                        totalTrials = presentation.totalTrials,
                        correctStreak = progress.correctStreak,
                        correctToAdvance = progress.correctToAdvance,
                        wrongToRegress = progress.wrongToRegress,
                        atTopLevel = progress.atTopLevel,
                        curves = when {
                            setup != null -> emptyList()
                            sweepStart != null -> sweepCurves(sweepStart, SWEEP_PLOT_Q, null)
                            else -> runCatching { exercise.responseCurves(presentation.level) }
                                .getOrDefault(emptyList())
                        },
                        optionLabels = presentation.question.options.map { o -> o.label },
                        optionBadges = presentation.question.options.map { o -> o.badge },
                        selectedIndex = null,
                        correctIndex = null,
                        revealAnswer = false,
                        verdict = Verdict.NONE,
                        feedback = null,
                        hint = null,
                        levelChangeMessage = null,
                        isDiscrimination = presentation.question.isDiscrimination,
                        isMatch = presentation.question.isMatch,
                        matchRange = presentation.question.matchRange ?: (100.0..10_000.0),
                        matchValueHz = sweepStart ?: 1000.0,
                        matchTargetHz = null,
                        faderNames = mixSetup?.channelNames ?: emptyList(),
                        faderPositions = mixSetup?.positions() ?: emptyList(),
                        faderReferencePositions = null,
                        faderDeviationsDb = null,
                        anchorChannel = mixSetup?.anchorChannel,
                        anchorName = mixSetup?.anchorName ?: "",
                        matchTolerance = mixSetup?.toleranceDb ?: 0.0,
                        comparisonAvailable = mixSetup == null && !withheld,
                        generatedMix = rendered != null,
                        timeLimitSeconds = presentation.timeLimitSeconds,
                        secondsRemaining = presentation.timeLimitSeconds,
                        timedOut = false,
                        activePath = startPath,
                        audition = AuditionTarget.NONE,
                        isPaused = false,
                        correctAnswerLabel = null,
                        chosenAnswerLabel = null,
                        nowPlaying = mixSetup?.title ?: material.metadata.title,
                        outputDescription = engine.outputDescription,
                        busy = false,
                    )
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A track that fails after its session has ended is not news.
                if (controller !== activeController) return@launch
                // Whatever went wrong, the screen must not go on waiting for it.
                val reason = when (e) {
                    is UnsupportedMaterialException -> e.userFacingMessage
                    is AudioOutputUnavailableException -> e.message
                    else -> "The question could not be loaded."
                }
                _state.update { it.copy(message = reason, busy = false, loadFailed = true) }
            }
        }
    }

    /**
     * Decodes a track. A locked or damaged file can fail in many ways, and to
     * the listener they all mean the same: this one is no use, try the next.
     */
    private suspend fun load(reference: MaterialReference): ProgramMaterial = try {
        if (reference.providerId == BuiltInSignalProvider.PROVIDER_ID) {
            builtIn.load(reference, SAMPLE_RATE)
        } else {
            provider.load(reference, SAMPLE_RATE)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: UnsupportedMaterialException) {
        throw e
    } catch (e: Exception) {
        throw UnsupportedMaterialException("\"${reference.title}\" could not be read.", e)
    }

    /** Enter and the main button: answers the question, or moves on when there is none to answer. */
    fun confirmOrContinue() {
        if (_state.value.canContinue) nextQuestion() else submit()
    }

    /**
     * Runs the per-question clock.
     *
     * Where speed is part of the skill, running out of time has to count as a
     * miss. Letting it pass silently would make the limit decorative, and the
     * listener would learn to ignore it.
     */
    /**
     * Starts the clock the first time the listener hears the processed version.
     *
     * The limit is there to train reaction time under pressure, not to punish
     * someone for taking a moment to settle into the reference. Nothing is at
     * stake until they have actually heard the fault, so that is when the
     * clock starts.
     */
    private fun startCountdownIfNeeded() {
        if (countdownStarted) return
        val limit = _state.value.timeLimitSeconds ?: return
        if (_state.value.revealAnswer) return
        countdownStarted = true
        startCountdown(limit)
    }

    private fun startCountdown(limitSeconds: Int?) {
        countdown?.cancel()
        if (limitSeconds == null) return

        countdown = scope.launch {
            var remaining = limitSeconds
            while (remaining > 0 && isActive) {
                delay(1000)
                if (_state.value.revealAnswer) return@launch
                remaining -= 1
                _state.update { it.copy(secondsRemaining = remaining) }
            }
            if (isActive && !_state.value.revealAnswer) {
                submitTimedOut()
            }
        }
    }

    private fun stopCountdown() {
        countdown?.cancel()
        countdown = null
        countdownStarted = false
    }

    /** Time ran out: scored as a miss, with the answer revealed as usual. */
    private fun submitTimedOut() {
        val question = currentQuestion ?: return
        if (question.isMatch) {
            // Leave the notch wherever it was: a half-finished sweep is what
            // running out of time on a console actually looks like.
            _state.update { it.copy(timedOut = true) }
            submit()
            return
        }
        val selected = _state.value.selectedIndex
        // If nothing was picked, count the first wrong option so the answer is
        // still recorded rather than the question being skipped.
        val fallback = (question.correctIndex + 1) % question.options.size
        _state.update { it.copy(selectedIndex = selected ?: fallback, timedOut = true) }
        submit()
    }

    /**
     * Selects a presentation in a two-interval question.
     *
     * The processed audio is on path B, but which *slot* that is was randomised
     * when the question was made, so the mapping has to be undone here rather
     * than the listener being able to learn that B is always the odd one out.
     */
    fun selectPresentation(slot: Int) {
        // Either presentation may carry the change, so hearing either one is
        // the moment the question really begins.
        startCountdownIfNeeded()
        val swapped = currentQuestion?.presentationSwapped == true
        val path = if ((slot == 0) != swapped) ComparisonPath.A else ComparisonPath.B
        engine.selectedPath = path
        _state.update { it.copy(activePath = path, audition = AuditionTarget.NONE) }
    }

    /** Which presentation slot is currently audible, for the UI. */
    fun activeSlot(): Int {
        val swapped = currentQuestion?.presentationSwapped == true
        val onA = _state.value.activePath == ComparisonPath.A
        return if (onA != swapped) 0 else 1
    }

    /**
     * Moves one channel''s fader.
     *
     * Applied straight to the live mix. Hearing the change while the music
     * plays is the entire exercise: balancing is a loop between ear and hand,
     * not a value to be calculated.
     */
    /**
     * The plot for a sweep question: the listener's own filter.
     *
     * Showing every candidate resonance, as the multiple-choice categories do,
     * is meaningless here. There are no options to choose between, and
     * highlighting one would hand over the answer. What a console shows is the
     * curve you are currently applying, so that is what this shows: a dip that
     * moves as the slider moves. Once the answer is committed the resonance
     * that was actually ringing is drawn alongside it, so a miss is visible as
     * well as audible.
     */
    private fun sweepCurves(
        notchHz: Double,
        q: Double,
        revealedTargetHz: Double?,
    ): List<ResponseCurve> {
        val grid = ResponseGrid(points = 320)
        val curves = mutableListOf<ResponseCurve>()

        val notch = NotchFilterEffect(notchHz, depthDb = 15.0, q = q)
        notch.prepare(SAMPLE_RATE)
        curves += ResponseCurve.sample(notch, "Notch", grid, floorDb = -18.0)

        if (revealedTargetHz != null) {
            val ring = FeedbackResonanceEffect(revealedTargetHz, ringMixDb = 0.0, q = q)
            ring.prepare(SAMPLE_RATE)
            curves += ResponseCurve.sample(ring, "Ring", grid, floorDb = -18.0)
        }
        return curves
    }

    /**
     * Moves one channel's fader.
     *
     * The position is unitless, not decibels. Showing each channel's error in
     * dB put the answer on the screen: every fader read zero when the mix was
     * right, so dragging them all to zero passed without listening to
     * anything.
     */
    fun setFader(index: Int, position: Double) {
        val setup = mixSetup ?: return
        if (_state.value.revealAnswer) return

        startCountdownIfNeeded()
        setup.setPosition(index, position)
        _state.update {
            it.copy(
                faderPositions = it.faderPositions.toMutableList().also { list ->
                    if (index in list.indices) list[index] = position
                },
            )
        }
    }

    /**
     * Moves the match control and applies it immediately.
     *
     * Hearing the notch take effect while sweeping is the entire exercise: it
     * is the loop between ear, hand and result that a console gives you and a
     * multiple-choice question does not.
     */
    fun setMatchValue(valueHz: Double) {
        val activeController = controller ?: return
        val question = currentQuestion ?: return
        val level = currentLevel ?: return
        if (_state.value.revealAnswer) return

        val range = question.matchRange ?: return
        val clamped = valueHz.coerceIn(range.start, range.endInclusive)

        startCountdownIfNeeded()

        // Turn the existing notch rather than rebuilding the chain. Rebuilding
        // reset the feedback loop and made the render core duck the output on
        // every movement, which is what produced the artefacts.
        val system = sweepable
        if (system != null) {
            system.notchFrequencyHz = clamped
        } else {
            engine.setEffect(activeController.matchEffectFor(clamped, level, question))
        }

        engine.selectedPath = ComparisonPath.B
        _state.update {
            it.copy(
                matchValueHz = clamped,
                activePath = ComparisonPath.B,
                curves = sweepCurves(clamped, SWEEP_PLOT_Q, it.matchTargetHz),
            )
        }
    }

    fun select(index: Int) {
        if (_state.value.revealAnswer) return
        // The number keys reach up to nine, whatever the question offers.
        if (index !in _state.value.optionLabels.indices) return
        _state.update { it.copy(selectedIndex = index) }
    }

    /** Signed dB, because direction is the point when reading a fader error. */
    private fun formatOffset(valueDb: Double): String =
        "${if (valueDb > 0) "+" else ""}${"%.1f".format(Locale.ROOT, valueDb)} dB"

    fun switchTo(path: ComparisonPath) {
        // A hidden reference stays hidden until the answer is in, whether it
        // is asked for with the A button or the space bar.
        if (comparison?.canHear(path, _state.value.revealAnswer) == false) return

        // Mix balance compares two fader settings on the same channels rather
        // than two rendered versions, so the switch moves the faders instead of
        // moving the render core. Before the answer is committed there is
        // nothing on the other side.
        val setup = mixSetup
        if (setup != null) {
            if (!_state.value.revealAnswer) return
            if (path == ComparisonPath.B) {
                setup.applyReference()
            } else {
                setup.applyListenerMix(listenerMixOffsets)
            }
            _state.update { it.copy(activePath = path, audition = AuditionTarget.NONE) }
            return
        }

        if (path == ComparisonPath.B) startCountdownIfNeeded()
        engine.selectedPath = path
        // The howl is stopped on commit, so asking for a side after that is a
        // request for sound, as it is for the answers.
        if (sweepable != null && _state.value.revealAnswer) engine.isPaused = false
        _state.update {
            it.copy(
                activePath = path,
                isPaused = engine.isPaused,
                // Returning to the reference ends whichever audition was playing,
                // so the indicator never claims to be playing two things at once.
                audition = if (path == ComparisonPath.A) AuditionTarget.NONE else it.audition,
            )
        }
    }

    fun toggleComparison() {
        val state = _state.value
        // The mix comparison is its own thing: your balance against the
        // reference, both built from the same channels.
        if (mixSetup != null) {
            if (!state.revealAnswer) return
            switchTo(if (state.activePath == ComparisonPath.B) ComparisonPath.A else ComparisonPath.B)
            return
        }
        if (state.activePath == ComparisonPath.B) {
            switchTo(ComparisonPath.A)
            return
        }
        // Coming back to B after the answer is revealed resumes whichever
        // version was last auditioned, rather than silently reverting. The two
        // presentations of a two-interval question stay what they were.
        if (!state.revealAnswer || state.isDiscrimination) {
            switchTo(ComparisonPath.B)
        } else if (state.audition == AuditionTarget.CHOSEN) {
            auditionChosen()
        } else {
            auditionCorrect()
        }
    }

    fun submit() {
        val activeController = controller ?: return
        val question = currentQuestion ?: return
        if (_state.value.revealAnswer) return
        // The controller moves on before the screen does, so an answer given
        // now would be scored against a question nobody has seen.
        if (loading?.isActive == true) return

        stopCountdown()
        val exercise = activeController.currentExercise ?: return

        // Match questions are answered with a control, not a selection, so the
        // check has to come before anything that requires a chosen option.
        val setup = mixSetup
        if (setup != null) {
            submitMix(activeController, exercise, setup)
            return
        }

        if (question.isMatch) {
            submitMatch(activeController, exercise, question)
            return
        }

        val selected = _state.value.selectedIndex ?: return

        val result = activeController.answer(
            chosenIndex = selected,
            responseTimeMs = System.currentTimeMillis() - questionShownAt,
        )
        val progress = activeController.progress()
        val wasCorrect = result.answered.isCorrect

        // Persist the level the moment it changes rather than at the end of the
        // session. Closing the window part way through a session must not throw
        // away promotions the listener has earned.
        // Only an assessment moves the saved level. Practice adapts on screen
        // so the difficulty suits the listener, but leaves their record alone.
        if (_state.value.sessionMode.isRecorded) {
            result.levelChange?.let { change ->
                activeController.currentCategoryId?.let { categoryId ->
                    persistStatistics(statistics.recordLevel(categoryId, change.to))
                }
            }
        }

        // Coaching is only offered when it is needed. Showing it after a
        // correct answer would train the listener to read rather than listen.
        val hint = if (wasCorrect) {
            null
        } else if (question.isDiscrimination) {
            ListeningHints.forDiscrimination(exercise)
        } else {
            ListeningHints.forAnswer(
                exercise = exercise,
                correctValue = result.answered.question.correctOption.value,
                chosenValue = result.answered.chosenOption.value,
            )
        }

        _state.update {
            it.copy(
                correctIndex = question.correctIndex,
                revealAnswer = true,
                comparisonAvailable = true,
                verdict = if (wasCorrect) Verdict.CORRECT else Verdict.WRONG,
                feedback = describe(result),
                hint = hint,
                levelChangeMessage = result.levelChange?.let { change ->
                    if (change.isPromotion) {
                        "Level up: ${change.from} to ${change.to}"
                    } else {
                        "Level down: ${change.from} to ${change.to}"
                    }
                },
                trialOutcomes = it.trialOutcomes + wasCorrect,
                correctAnswerLabel = result.answered.question.correctOption.label,
                // A right answer is the correct one. A second button for it
                // would switch between two versions that sound the same.
                chosenAnswerLabel = result.answered.chosenOption.label.takeUnless { wasCorrect },
                // B becomes "Correct" at this moment. If it is playing, that
                // button has to show it, or nothing seems to play at all.
                audition = if (it.activePath == ComparisonPath.B && !it.isDiscrimination) {
                    AuditionTarget.CORRECT
                } else {
                    AuditionTarget.NONE
                },
                correctCount = progress.correct,
                wrongCount = progress.answered - progress.correct,
                correctStreak = progress.correctStreak,
                atTopLevel = progress.atTopLevel,
                level = progress.currentLevel,
                scorePercent = if (progress.answered == 0) 0.0
                else progress.correct * 100.0 / progress.answered,
            )
        }
    }

    /**
     * Commits a mix balance answer.
     *
     * Scored on how far the whole mix finished from balanced, averaged across
     * every channel, because the task is a balance and not a hunt. Pushing the
     * one quiet channel back up but leaving another 6 dB high is not a mix.
     */
    private fun submitMix(
        activeController: TrainingSessionController,
        exercise: Exercise,
        setup: MixSetup,
    ) {
        val applied = setup.currentOffsetsDb()
        val worstError = setup.worstErrorDb(applied)
        val deviations = setup.deviationsDb(applied)
        val anchorIsOut = setup.anchorIsOut(applied)
        val measuredAgainst = if (anchorIsOut) "the others" else setup.anchorName

        // Scored on the worst channel, not the average: the point of the
        // exercise is that nothing is left inaudible, and an average lets one
        // buried instrument hide behind several well-placed ones.
        val result = activeController.answerMatch(
            value = worstError,
            responseTimeMs = System.currentTimeMillis() - questionShownAt,
        )
        val progress = activeController.progress()
        val wasCorrect = result.answered.isCorrect
        val worst = setup.worstChannel(applied)
        val worstDeviation = deviations.getOrElse(worst) { 0.0 }
        val worstName = setup.channelNames.getOrElse(worst) { "a channel" }

        // The listener's own mix stays audible on A; the reference goes on B,
        // so the existing A/B control becomes a direct comparison between what
        // they did and what it should have been.
        listenerMixOffsets = applied.toList()
        setup.applyListenerMix(applied)
        engine.selectedPath = ComparisonPath.A

        _state.update {
            it.copy(
                revealAnswer = true,
                faderDeviationsDb = deviations,
                faderReferencePositions = setup.referencePositions(),
                anchorChannel = setup.anchorChannel.takeUnless { anchorIsOut },
                anchorName = measuredAgainst,
                comparisonAvailable = true,
                verdict = if (wasCorrect) Verdict.CORRECT else Verdict.WRONG,
                feedback = if (wasCorrect) {
                    "Balanced. Every channel is within " +
                        "${"%.1f".format(Locale.ROOT, setup.toleranceDb)} dB of the reference, measured " +
                        "against ${setup.anchorName}. Switch to Reference to hear how close."
                } else {
                    "$worstName is your furthest out at ${formatOffset(worstDeviation)} against " +
                        "$measuredAgainst. Switch to Reference and listen for it."
                },
                hint = null,
                levelChangeMessage = result.levelChange?.let { change ->
                    if (change.isPromotion) "Level up: ${change.from} to ${change.to}"
                    else "Level down: ${change.from} to ${change.to}"
                },
                trialOutcomes = it.trialOutcomes + wasCorrect,
                activePath = ComparisonPath.A,
                correctCount = progress.correct,
                wrongCount = progress.answered - progress.correct,
                correctStreak = progress.correctStreak,
                atTopLevel = progress.atTopLevel,
                level = progress.currentLevel,
                scorePercent = if (progress.answered == 0) 0.0
                else progress.correct * 100.0 / progress.answered,
            )
        }
    }

    /** Commits a match answer and reveals how close the notch landed. */
    private fun submitMatch(
        activeController: TrainingSessionController,
        exercise: Exercise,
        question: Question,
    ) {
        val result = activeController.answerMatch(
            value = _state.value.matchValueHz,
            responseTimeMs = System.currentTimeMillis() - questionShownAt,
        )
        val progress = activeController.progress()
        val wasCorrect = result.answered.isCorrect
        val target = question.matchTarget

        // A howl you have already answered is just noise. Stop it on commit and
        // let the listener restart it if they want to hear the difference the
        // correct notch makes.
        if (sweepable != null) {
            engine.isPaused = true
        }
        val hint = if (wasCorrect || target == null) {
            null
        } else {
            ListeningHints.forAnswer(exercise, target, _state.value.matchValueHz)
        }

        _state.update {
            it.copy(
                revealAnswer = true,
                isPaused = if (sweepable != null) true else it.isPaused,
                matchTargetHz = target,
                curves = if (target != null) {
                    sweepCurves(it.matchValueHz, SWEEP_PLOT_Q, target)
                } else {
                    it.curves
                },
                verdict = if (wasCorrect) Verdict.CORRECT else Verdict.WRONG,
                feedback = if (wasCorrect) {
                    "Correct: the system was ringing at ${exercise.formatValue(target ?: 0.0)}."
                } else {
                    "It was ringing at ${exercise.formatValue(target ?: 0.0)}. You notched " +
                        "${exercise.formatValue(it.matchValueHz)}, out by " +
                        String.format(Locale.ROOT, "%.1f", result.errorInUnit) + " ${result.errorUnit}."
                },
                hint = hint,
                levelChangeMessage = result.levelChange?.let { change ->
                    if (change.isPromotion) {
                        "Level up: ${change.from} to ${change.to}"
                    } else {
                        "Level down: ${change.from} to ${change.to}"
                    }
                },
                trialOutcomes = it.trialOutcomes + wasCorrect,
                correctAnswerLabel = exercise.formatValue(target ?: 0.0),
                chosenAnswerLabel = exercise.formatValue(it.matchValueHz),
                correctCount = progress.correct,
                wrongCount = progress.answered - progress.correct,
                correctStreak = progress.correctStreak,
                atTopLevel = progress.atTopLevel,
                level = progress.currentLevel,
                scorePercent = if (progress.answered == 0) 0.0
                else progress.correct * 100.0 / progress.answered,
            )
        }
    }

    private fun describe(result: AnswerResult): String {
        val correct = result.answered.question.correctOption.label
        if (result.answered.isCorrect) return "Correct answer: $correct"
        val chosen = result.answered.chosenOption.label
        return "The answer was $correct. You chose $chosen${result.distancePhrase}."
    }

    fun auditionCorrect() {
        val question = currentQuestion ?: return
        val value = question.correctValue ?: return
        audition(value, AuditionTarget.CORRECT)
    }

    fun auditionChosen() {
        val question = currentQuestion ?: return
        // A match answer is a control position, not a chosen option, so there
        // is no index to look up.
        if (question.isMatch) {
            audition(_state.value.matchValueHz, AuditionTarget.CHOSEN)
            return
        }
        val selected = _state.value.selectedIndex ?: return
        audition(question.options[selected].value, AuditionTarget.CHOSEN)
    }

    /**
     * Plays a particular answer so it can be heard rather than read.
     *
     * For a match question this turns the control the listener was already
     * using — the notch moves to the frequency in question and the ring either
     * stops or does not. Replacing the chain instead would rebuild the feedback
     * loop and lose the very thing being demonstrated.
     */
    private fun audition(value: Double, target: AuditionTarget) {
        val activeController = controller ?: return
        val level = currentLevel ?: return
        val exercise = currentExercise ?: return
        val question = currentQuestion ?: return

        // Mix balance compares two fader settings on one set of channels, so
        // "hear the correct answer" means the reference balance rather than a
        // different piece of processing.
        val setup = mixSetup
        if (setup != null) {
            if (target == AuditionTarget.CORRECT) setup.applyReference()
            else setup.applyListenerMix(listenerMixOffsets)
            _state.update {
                it.copy(
                    activePath = if (target == AuditionTarget.CORRECT) {
                        ComparisonPath.B
                    } else {
                        ComparisonPath.A
                    },
                    audition = target,
                )
            }
            return
        }

        // Mix check renders each answer as its own mix. The state moves first,
        // because rendering takes a moment and the last click has to win.
        val rendered = comparison
        if (rendered != null) {
            _state.update { it.copy(activePath = ComparisonPath.B, audition = target) }
            scope.launch {
                val version = withContext(Dispatchers.Default) { rendered.version(value) }
                // Back on the thread that loads questions, and nothing below
                // suspends, so a version cannot land in a later question.
                if (comparison !== rendered || _state.value.audition != target) return@launch
                engine.renderCore.setProcessedSource(version)
                engine.selectedPath = ComparisonPath.B
            }
            return
        }

        // Ring-out auditions the frequency itself rather than the notch. The
        // listener hears the howl at the pitch they named, then the one that
        // was really there, and the difference between the two is the lesson.
        // Notching their guess while the system rings somewhere else only
        // demonstrates that the notch missed, which the score already said.
        if (exercise is FeedbackNotchExercise && question.isMatch) {
            engine.setEffect(exercise.createRingAt(value, level))
            // The howl is stopped on commit, so asking to hear one is a
            // request for sound.
            engine.isPaused = false
            engine.selectedPath = ComparisonPath.B
            _state.update {
                it.copy(
                    activePath = ComparisonPath.B,
                    audition = target,
                    isPaused = false,
                )
            }
            return
        }

        engine.setEffect(activeController.auditionEffectFor(value, question, level, exercise))
        engine.selectedPath = ComparisonPath.B
        _state.update { it.copy(activePath = ComparisonPath.B, audition = target) }
    }

    /** Ends early, still recording what was answered so far. */
    fun endSession() {
        stopCountdown()
        // A question that arrived after this would start playing on its own.
        loading?.cancel()
        val activeController = controller
        if (activeController != null) {
            persistStatistics(statistics.recordAll(activeController.summaries()))
        }
        engine.stop()
        controller = null
        _state.update {
            it.copy(
                inSession = false,
                busy = false,
                destination = Destination.TRAIN,
                verdict = Verdict.NONE,
                feedback = null,
            )
        }
    }

    fun clearStatistics() = persistStatistics(statistics.clearAll())

    fun clearCategoryStatistics(categoryId: String) =
        persistStatistics(statistics.clearCategory(categoryId))

    /**
     * Plays a channel-identification signal so the listener can verify the
     * output path is genuinely stereo.
     *
     * This runs outside a session and deliberately bypasses all processing:
     * the point is to test the chain, not the exercise.
     */
    fun playCheck(check: ChannelCheck) {
        if (_state.value.activeCheck == check) {
            stopCheck()
            return
        }
        try {
            playTestSignal { ChannelCheckSignal.build(check, it) }
            engine.outputTrimDb = _state.value.outputTrimDb
            _state.update {
                it.copy(
                    activeCheck = check,
                    outputDescription = engine.outputDescription,
                    message = check.expectation,
                )
            }
        } catch (e: AudioOutputUnavailableException) {
            _state.update { it.copy(message = e.message) }
        }
    }

    fun stopCheck() {
        endTestSignal()
        _state.update { it.copy(activeCheck = null, message = null) }
    }

    /** Plays a signal without any processing. An open question waits until [endTestSignal]. */
    private fun playTestSignal(build: (sampleRate: Int) -> LoopBuffer) {
        if (!engine.isRunning) engine.start(SAMPLE_RATE)
        engine.testSignal = build(engine.sampleRate)
        _state.update { it.copy(isPaused = false) }
    }

    /** Ends a channel check or a calibration. The question it interrupted goes on as it was. */
    private fun endTestSignal() {
        if (_state.value.inSession && currentQuestion != null) {
            engine.testSignal = null
            _state.update { it.copy(isPaused = engine.isPaused) }
        } else {
            engine.stop()
        }
    }

    /**
     * Starts a session aimed at the listener's weakest categories.
     *
     * Only categories with enough assessed trials behind them are eligible, so
     * a single bad run cannot send someone off to drill something they are
     * actually fine at.
     */
    fun startWeakSpotSession() {
        val weak = WeakSpotAnalysis.weakSpots(statistics)
        if (weak.isEmpty()) return
        _state.update {
            it.copy(
                rotationMode = RotationMode.MIXED,
                mixedCategoryIds = weak.map { spot -> spot.categoryId }.toSet(),
            )
        }
        startSession()
    }

    // --- Calibration ------------------------------------------------------

    /**
     * Begins calibration with the level step.
     *
     * Nothing is measured until the listener has set a sensible level, because
     * a range measured too quietly describes the volume setting rather than the
     * setup.
     */
    fun startCalibration() {
        _state.update {
            it.copy(
                // Preferences steps aside: calibration is a wizard that wants
                // the whole window, and leaving the modal open behind it means
                // cancelling drops you back onto a stale dialog.
                showPreferences = false,
                calibration = CalibrationState(
                    stage = CalibrationStage.SET_LEVEL,
                    ear = Ear.BOTH,
                    trimDb = it.outputTrimDb,
                ),
            )
        }
        playReferenceNoise()
    }

    private fun playReferenceNoise() {
        try {
            playTestSignal {
                ChannelCheckSignal.referenceNoise(it, targetDbfsRms = ListeningProfile.REFERENCE_LEVEL_DBFS)
            }
        } catch (e: AudioOutputUnavailableException) {
            _state.update { it.copy(message = e.message, calibration = null) }
        }
    }

    private fun playCalibrationTone(frequencyHz: Double, ear: Ear) {
        try {
            playTestSignal {
                ChannelCheckSignal.tone(
                    frequencyHz = frequencyHz,
                    sampleRate = it,
                    amplitude = decibelsToAmplitude(ListeningProfile.REFERENCE_LEVEL_DBFS),
                    leftEnabled = ear != Ear.RIGHT,
                    rightEnabled = ear != Ear.LEFT,
                )
            }
        } catch (e: AudioOutputUnavailableException) {
            _state.update { it.copy(message = e.message, calibration = null) }
        }
    }

    /** Tones are generated at the same reference level as the noise. */
    private fun decibelsToAmplitude(dbfs: Double): Double = Math.pow(10.0, dbfs / 20.0)

    /** Level step: the listener has set a level they are happy to work at. */
    fun confirmCalibrationLevel() {
        val state = _state.value.calibration ?: return
        if (state.stage != CalibrationStage.SET_LEVEL) return

        val firstEar = if (_state.value.profile.perEar) Ear.LEFT else Ear.BOTH
        val frequency = ListeningProfile.HIGH_TEST_FREQUENCIES.first()
        _state.update {
            it.copy(
                calibration = state.copy(
                    stage = CalibrationStage.HIGH_END,
                    ear = firstEar,
                    index = 0,
                    frequencyHz = frequency,
                    trimDb = it.outputTrimDb,
                ),
            )
        }
        playCalibrationTone(frequency, firstEar)
    }

    /** Records whether the current calibration tone was audible. */
    fun answerCalibration(heard: Boolean) {
        val state = _state.value.calibration ?: return
        if (state.stage == CalibrationStage.SET_LEVEL) return

        val sweep = if (state.stage == CalibrationStage.HIGH_END) {
            ListeningProfile.HIGH_TEST_FREQUENCIES
        } else {
            ListeningProfile.LOW_TEST_FREQUENCIES
        }

        // The first audible tone in the sweep is the edge of the range.
        if (heard) {
            advance(state, state.frequencyHz)
            return
        }

        val next = state.index + 1
        if (next >= sweep.size) {
            // Nothing in the sweep was audible: take the last value tried, so
            // the range is narrow rather than unknown.
            advance(state, sweep.last())
            return
        }

        val frequency = sweep[next]
        _state.update {
            it.copy(calibration = state.copy(index = next, frequencyHz = frequency))
        }
        playCalibrationTone(frequency, state.ear)
    }

    /** Stores the edge just found and moves to the next stage or ear. */
    private fun advance(state: CalibrationState, edgeHz: Double) {
        val perEar = _state.value.profile.perEar

        val updated = when {
            state.stage == CalibrationStage.HIGH_END && state.ear != Ear.RIGHT ->
                state.copy(leftHigh = edgeHz)

            state.stage == CalibrationStage.HIGH_END ->
                state.copy(rightHigh = edgeHz)

            state.ear != Ear.RIGHT -> state.copy(leftLow = edgeHz)

            else -> state.copy(rightLow = edgeHz)
        }

        // Order: left high, left low, right high, right low.
        val next = when {
            updated.stage == CalibrationStage.HIGH_END ->
                updated.copy(
                    stage = CalibrationStage.LOW_END,
                    index = 0,
                    frequencyHz = ListeningProfile.LOW_TEST_FREQUENCIES.first(),
                )

            perEar && updated.ear == Ear.LEFT ->
                updated.copy(
                    stage = CalibrationStage.HIGH_END,
                    ear = Ear.RIGHT,
                    index = 0,
                    frequencyHz = ListeningProfile.HIGH_TEST_FREQUENCIES.first(),
                )

            else -> updated.copy(stage = CalibrationStage.DONE)
        }

        if (next.stage == CalibrationStage.DONE) {
            finishCalibration(next)
            return
        }

        _state.update { it.copy(calibration = next) }
        playCalibrationTone(next.frequencyHz, next.ear)
    }

    private fun finishCalibration(state: CalibrationState) {
        endTestSignal()

        val leftRange = EarRange(
            lowestHz = state.leftLow ?: ListeningProfile.DEFAULT_LOW_HZ,
            highestHz = state.leftHigh ?: ListeningProfile.DEFAULT_HIGH_HZ,
        )
        // In speaker mode only one measurement is taken and both ears share it.
        val rightRange = if (_state.value.profile.perEar) {
            EarRange(
                lowestHz = state.rightLow ?: leftRange.lowestHz,
                highestHz = state.rightHigh ?: leftRange.highestHz,
            )
        } else {
            leftRange
        }

        val updated = profile.copy(
            left = leftRange,
            right = rightRange,
            referenceTrimDb = _state.value.outputTrimDb,
            calibratedEpochMs = System.currentTimeMillis(),
        )
        profile = updated
        persistSettings { it.copy(profile = updated) }

        val note = if (updated.hasNotableAsymmetry) {
            " Your ears differ by about ${"%.1f".format(Locale.ROOT, updated.highEndAsymmetryOctaves)} " +
                "octaves at the top, which will make the spatial categories harder for " +
                "reasons that are nothing to do with skill."
        } else {
            ""
        }

        _state.update {
            it.copy(
                calibration = null,
                profile = updated,
                message = "Calibrated ${updated.name}: ${updated.describe()}.$note",
            )
        }
    }

    fun cancelCalibration() {
        endTestSignal()
        _state.update { it.copy(calibration = null) }
    }

    fun setPerEarCalibration(perEar: Boolean) {
        val updated = profile.copy(perEar = perEar)
        profile = updated
        persistSettings { it.copy(profile = updated) }
        _state.update { it.copy(profile = updated) }
    }

    fun renameProfile(name: String) {
        val updated = profile.copy(name = name)
        profile = updated
        persistSettings { it.copy(profile = updated) }
        _state.update { it.copy(profile = updated) }
    }

    fun clearCalibration() {
        val updated = ListeningProfile.untested(profile.name, profile.perEar)
        profile = updated
        persistSettings { it.copy(profile = updated) }
        _state.update { it.copy(profile = updated) }
    }

    /** Pauses or resumes without losing the current passage or question. */
    fun togglePause() {
        val paused = !_state.value.isPaused
        engine.isPaused = paused
        _state.update { it.copy(isPaused = paused) }
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    fun shutdown() {
        stopCountdown()
        engine.stop()
        store.saveSettings(settings)
        store.saveStatistics(statistics)
    }

    private fun instructionFor(key: String): String =
        INSTRUCTIONS[key] ?: INSTRUCTIONS.getValue("instruction_generic")

    companion object {
        const val SAMPLE_RATE = 48_000

        /**
         * Q used for the sweep plot.
         *
         * Wider than the resonance actually is, because a Q of 60 draws as a
         * single-pixel spike that tells the eye nothing. The plot is there to
         * show where the filter is pointing, not to be a measurement.
         */
        const val SWEEP_PLOT_Q = 8.0

        private val INSTRUCTIONS = mapOf(
            "instruction_generic" to "Compare the two versions and choose which setting is applied.",
            "instruction_lowpass" to "Listen to both versions and choose the cutoff frequency of the low-pass filter being applied.",
            "instruction_highpass" to "Listen to both versions and choose the cutoff frequency of the high-pass filter being applied.",
            "instruction_band_id" to "Listen to both \"Flat\" and \"EQ\" and select which band represents the equalisation being applied.",
            "instruction_interchannel_level" to "Listen to both versions and choose how far the image has moved left or right.",
            "instruction_interchannel_delay" to "Listen to both versions and choose the delay between left and right.",
            "instruction_width" to "Listen to both versions and choose how wide the processed version is.",
            "instruction_dynamics" to "Listen to both versions and choose the compression ratio being applied.",
            "instruction_bright_dull" to "Is the altered version brighter or duller than the reference?",
            "instruction_full_thin" to "Is the altered version fuller or thinner than the reference?",
            "instruction_coloured" to "How much resonant colouration has been added? Larger means more coloured.",
            "instruction_reverberant" to "How reverberant is it? The value is the wet/dry mix, so larger means more reverberant.",
            "instruction_noisy" to "How far below the programme does the noise sit? Larger means cleaner.",
            "instruction_hum" to "How far below the programme does the hum sit? Larger means cleaner.",
            "instruction_feedback" to "The system is ringing. Which frequency is feeding back?",
            "instruction_room_modes" to "One low note is ringing longer and louder than the rest. " +
            "Which frequency is the room resonating at?",
        "instruction_stage_wash" to "Several microphones are open on the same source. " +
            "How many?",
        "instruction_distortion" to "The system is being driven into clipping. How far in? " +
            "Levels are matched, so loudness is not the cue.",
        "instruction_level_match" to "How much louder or quieter is B than A?",
        "instruction_mix_balance" to "Several channels are out of balance. Set them so " +
            "every instrument is clearly audible and sits with the rest, then commit and " +
            "compare against the reference.",
        "instruction_mix_check" to "One part of this mix is at the wrong level. Which one? The answers " +
            "say whether it is too loud or too quiet. Loudness is matched, so it is not a clue.",
        )
    }
}








































