package com.upmixtrainer.app.ui

import androidx.lifecycle.ViewModel
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.training.CategoryRegistry
import com.upmixtrainer.training.ListeningProfile
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.RotationMode
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import com.upmixtrainer.training.TrainingStatistics
import com.upmixtrainer.training.WeakSpotAnalysis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Where the working area is pointing. */
enum class Destination(val label: Words) {
    TRAIN(Words("Train", "Training")),
    PROGRESS(Words("Progress", "Fortschritt")),
    MANUAL(Words("Manual", "Handbuch")),
}

/** Everything outside a running session. */
data class AppUiState(
    val destination: Destination = Destination.TRAIN,
    val showPreferences: Boolean = false,
    /** The page of the manual that is open, or null for its contents. */
    val manualPage: String? = null,
    /** Whether that page was opened as help with the question on the screen, where the way back leads. */
    val helpsWithQuestion: Boolean = false,
    val inSession: Boolean = false,
    val sessionMode: TrainingMode = TrainingMode.PRACTICE,
    val rotationMode: RotationMode = RotationMode.MIXED,
    val selectedCategories: Set<String> = emptySet(),
    val focusCategory: String = CategoryRegistry.playableIds.first(),
    val questionCount: Int = 20,
    val compensateLevel: Boolean = true,
    val statistics: TrainingStatistics = TrainingStatistics(),
    /** One for each category of the session just finished, recorded or not. */
    val lastSession: List<SessionSummary> = emptyList(),
    val profile: ListeningProfile = ListeningProfile.untested(),
    val tracks: List<MaterialReference> = emptyList(),
    /** What the app speaks. The texts of the screen follow [Language.current], which is the same. */
    val language: Language = Language.current,
) {
    /** Tracks the listener added; [tracks] always holds the built-in ones as well. */
    val ownTracks: List<MaterialReference>
        get() = tracks.filter { it.providerId != BuiltInSignalProvider.PROVIDER_ID }

    /** Whether there is enough recorded history to point at a weakness. */
    val hasWeakSpots: Boolean get() = WeakSpotAnalysis.hasWeakSpots(statistics)

    /** Categories this session will actually train. */
    val activeCategories: List<String>
        get() = if (rotationMode == RotationMode.FOCUS) {
            listOf(focusCategory)
        } else {
            selectedCategories.toList().ifEmpty { CategoryRegistry.playableIds }
        }
}

/**
 * State for the shell: what to show, what a session will contain, and what has
 * been recorded so far.
 *
 * Kept apart from [com.upmixtrainer.app.ui.screens.TrainingViewModel], which
 * owns a session in flight. The split matches how long the state lives: this
 * survives sessions, that one does not.
 */
class AppViewModel(
    private val store: TrainerStore,
    /** What to speak as long as the listener has not chosen a language. */
    phoneLanguage: Language = Language.ofComputer(),
) : ViewModel() {

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var settings: TrainerSettings = TrainerSettings()

    init {
        settings = store.loadSettings()
        speak(settings.languageOn(phoneLanguage))
        val statistics = store.loadStatistics()
        _state.update {
            it.copy(
                statistics = statistics,
                profile = settings.profile,
                questionCount = settings.questionCount,
                compensateLevel = settings.compensateLevel,
                // An unknown value in a saved file must not stop the app from
                // starting, so both modes fall back rather than throwing.
                sessionMode = runCatching { TrainingMode.valueOf(settings.sessionMode) }
                    .getOrDefault(TrainingMode.PRACTICE),
                rotationMode = runCatching { RotationMode.valueOf(settings.rotationMode) }
                    .getOrDefault(RotationMode.MIXED),
                selectedCategories = settings.mixedCategoryIds
                    .filter { id -> id in CategoryRegistry.playableIds }
                    .toSet()
                    .ifEmpty { CategoryRegistry.playableIds.toSet() },
                focusCategory = settings.categoryId.takeIf { id ->
                    id in CategoryRegistry.playableIds
                } ?: CategoryRegistry.playableIds.first(),
            )
        }
    }

    fun setLanguage(language: Language) {
        persist { it.copy(language = language.code) }
        speak(language)
    }

    /** The phone itself may have been switched to another language while the app was open. */
    fun followPhone(phoneLanguage: Language) = speak(settings.languageOn(phoneLanguage))

    private fun speak(language: Language) {
        Language.current = language
        _state.update { it.copy(language = language) }
    }

    fun navigateTo(destination: Destination) =
        _state.update { it.copy(destination = destination, showPreferences = false, manualPage = null, helpsWithQuestion = false) }

    fun openManualPage(id: String) = _state.update { it.copy(manualPage = id) }

    /** Opens the page about the exercise that is being asked. The session goes on behind it. */
    fun openHelp(categoryId: String) = _state.update {
        it.copy(destination = Destination.MANUAL, manualPage = Manual.forCategory(categoryId)?.id, helpsWithQuestion = true)
    }

    /** From a page to where it was opened: the question or the contents. */
    fun closeManualPage() = navigateTo(if (_state.value.helpsWithQuestion) Destination.TRAIN else Destination.MANUAL)

    fun openPreferences() = _state.update { it.copy(showPreferences = true) }

    fun closePreferences() = _state.update { it.copy(showPreferences = false) }

    fun setSessionMode(mode: TrainingMode) {
        persist { it.copy(sessionMode = mode.name) }
        _state.update { it.copy(sessionMode = mode) }
    }

    fun setRotationMode(mode: RotationMode) {
        persist { it.copy(rotationMode = mode.name) }
        _state.update { it.copy(rotationMode = mode) }
    }

    fun setQuestionCount(count: Int) {
        val clamped = count.coerceIn(MIN_TRIALS, MAX_TRIALS)
        persist { it.copy(questionCount = clamped) }
        _state.update { it.copy(questionCount = clamped) }
    }

    fun setCompensateLevel(value: Boolean) {
        persist { it.copy(compensateLevel = value) }
        _state.update { it.copy(compensateLevel = value) }
    }

    /**
     * Picks a category, meaning whatever the rotation mode makes it mean.
     *
     * One gesture, one entry point. The picker shows a radio in focus mode and
     * a checkbox in mixed; this is the other half of that.
     */
    fun chooseCategory(id: String) {
        if (_state.value.rotationMode == RotationMode.FOCUS) {
            persist { it.copy(categoryId = id) }
            _state.update { it.copy(focusCategory = id) }
            return
        }
        val current = _state.value.selectedCategories
        // The last category cannot be removed: a mixed session with nothing in
        // it has nothing to train.
        val updated = if (id in current) {
            if (current.size <= 1) current else current - id
        } else {
            current + id
        }
        persist { it.copy(mixedCategoryIds = updated.toList()) }
        _state.update { it.copy(selectedCategories = updated) }
    }

    fun selectAllCategories() {
        val all = CategoryRegistry.playableIds.toSet()
        persist { it.copy(mixedCategoryIds = all.toList()) }
        _state.update { it.copy(selectedCategories = all) }
    }

    fun clearCategorySelection() {
        val keep = setOfNotNull(CategoryRegistry.playableIds.firstOrNull())
        persist { it.copy(mixedCategoryIds = keep.toList()) }
        _state.update { it.copy(selectedCategories = keep) }
    }

    /**
     * Selects the categories the listener is measurably worst at.
     *
     * Reads recorded history only, so a practice run cannot talk anyone into
     * drilling something they are actually fine at.
     */
    fun selectWeakestCategories() {
        val weak = WeakSpotAnalysis.weakSpots(_state.value.statistics, limit = 4).map { it.categoryId }
        if (weak.isEmpty()) return
        if (_state.value.rotationMode == RotationMode.FOCUS) {
            persist { it.copy(categoryId = weak.first()) }
            _state.update { it.copy(focusCategory = weak.first()) }
            return
        }
        persist { it.copy(mixedCategoryIds = weak) }
        _state.update { it.copy(selectedCategories = weak.toSet()) }
    }

    /** Headphones are measured for [perEar], speakers for both together. */
    fun setPerEarCalibration(perEar: Boolean) = saveProfile(_state.value.profile.copy(perEar = perEar))

    fun clearCalibration() = saveProfile(_state.value.profile.cleared())

    /** Which tones the listener hears. The next session asks about no others. */
    fun saveProfile(profile: ListeningProfile) {
        persist { it.copy(profile = profile) }
        _state.update { it.copy(profile = profile) }
    }

    fun setTracks(tracks: List<MaterialReference>) = _state.update { it.copy(tracks = tracks) }

    fun sessionStarted() = _state.update { it.copy(inSession = true, destination = Destination.TRAIN, lastSession = emptyList()) }

    fun sessionEnded() = _state.update { it.copy(inSession = false) }

    /** Shows how the session went, and writes an assessment into the lifetime history. Practice is not written. */
    fun finishSession(summaries: List<SessionSummary>) {
        val updated = _state.value.statistics.recordAll(summaries.filter { it.mode.isRecorded })
        store.saveStatistics(updated)
        _state.update { it.copy(statistics = updated, lastSession = summaries) }
    }

    /** Keeps the level an exercise has reached, whatever becomes of the session. */
    fun saveLevel(categoryId: String, level: Int) {
        val updated = _state.value.statistics.recordLevel(categoryId, level)
        store.saveStatistics(updated)
        _state.update { it.copy(statistics = updated) }
    }

    fun clearStatistics() {
        val empty = TrainingStatistics()
        store.saveStatistics(empty)
        _state.update { it.copy(statistics = empty) }
    }

    private fun persist(transform: (TrainerSettings) -> TrainerSettings) {
        settings = transform(settings)
        store.saveSettings(settings)
    }

    companion object {
        const val MIN_TRIALS = 10
        const val MAX_TRIALS = 50
    }
}
