package com.upmixtrainer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.upmixtrainer.app.ui.components.AcuityBottomBar
import com.upmixtrainer.app.ui.components.AcuityTopBar
import com.upmixtrainer.app.ui.screens.CalibrationScreen
import com.upmixtrainer.app.ui.screens.ManualScreen
import com.upmixtrainer.app.ui.screens.PreferencesScreen
import com.upmixtrainer.app.ui.screens.ProgressScreen
import com.upmixtrainer.app.ui.screens.StartScreen
import com.upmixtrainer.app.ui.screens.TrainingScreen
import com.upmixtrainer.app.ui.screens.TrainingViewModel
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.language.Language
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.training.FocusPlan
import com.upmixtrainer.training.MixedPlan

/**
 * Nobody reads it. A new value makes Compose draw everything below it again,
 * even the parts it would skip because nothing they were given has changed.
 */
private val LocalLanguage = staticCompositionLocalOf { Language.ENGLISH }

/**
 * The shell: a permanent bar, three destinations, and whatever the working
 * area is showing.
 *
 * Needs nothing of a phone itself, so that `PhoneTourTest` can draw it on a computer.
 */
@Composable
fun AcuityApp(
    appModel: AppViewModel,
    trainingModel: TrainingViewModel,
    onAddMusic: () -> Unit,
    onRemoveTrack: (MaterialReference) -> Unit,
) {
    val state by appModel.state.collectAsState()
    CompositionLocalProvider(LocalLanguage provides state.language) {
        Shell(state, appModel, trainingModel, onAddMusic, onRemoveTrack)
    }
}

@Composable
private fun Shell(
    state: AppUiState,
    appModel: AppViewModel,
    trainingModel: TrainingViewModel,
    onAddMusic: () -> Unit,
    onRemoveTrack: (MaterialReference) -> Unit,
) {
    if (state.showPreferences) {
        // A check that goes on after this would be the sound of the next question.
        DisposableEffect(Unit) { onDispose(trainingModel::stopCheck) }
        val training by trainingModel.state.collectAsState()
        // The calibration ends where it was started, and that is where its result is.
        val scroll = rememberLazyListState()
        val calibration = training.calibration
        if (calibration != null) CalibrationScreen(calibration, trainingModel) else PreferencesScreen(
            state = state,
            model = appModel,
            activeCheck = training.activeCheck,
            onCheck = trainingModel::toggleCheck,
            onCalibrate = { trainingModel.startCalibration(state.profile, onMeasured = appModel::saveProfile) },
            onAddMusic = onAddMusic,
            onRemoveTrack = onRemoveTrack,
            onClose = appModel::closePreferences,
            scroll = scroll,
            modifier = Modifier,
        )
        return
    }

    Column(Modifier.fillMaxSize().background(AcuityColours.Background)) {
        AcuityTopBar(
            mode = state.sessionMode,
            onModeChange = appModel::setSessionMode,
            // Changing what counts halfway through a run would make the
            // result meaningless.
            modeChangeEnabled = !state.inSession,
            onOpenPreferences = appModel::openPreferences,
        )

        Box(Modifier.weight(1f)) {
            when (state.destination) {
                Destination.PROGRESS -> ProgressScreen(
                    statistics = state.statistics,
                    onClearAll = appModel::clearStatistics,
                )

                Destination.MANUAL -> ManualScreen(
                    page = state.manualPage,
                    helpsWithQuestion = state.helpsWithQuestion,
                    onOpen = appModel::openManualPage,
                    onBack = appModel::closeManualPage,
                )

                Destination.TRAIN -> if (state.inSession) {
                    TrainingScreen(
                        viewModel = trainingModel,
                        onHelp = appModel::openHelp,
                        onFinished = {
                            trainingModel.stop()
                            appModel.sessionEnded()
                        },
                    )
                } else {
                    StartScreen(
                        state = state,
                        model = appModel,
                        onStart = {
                            val pool = state.tracks.ifEmpty { BuiltInSignalProvider.SIGNALS }
                            val categories = state.activeCategories
                            val plan = if (categories.size == 1) {
                                FocusPlan(categories.first())
                            } else {
                                MixedPlan(categories)
                            }
                            appModel.sessionStarted()
                            trainingModel.startSession(
                                plan = plan,
                                materials = pool,
                                mode = state.sessionMode,
                                questionCount = state.questionCount,
                                compensateLevel = state.compensateLevel,
                                statistics = state.statistics,
                                profile = state.profile,
                                onSessionRecorded = appModel::finishSession,
                                onLevelReached = appModel::saveLevel,
                            )
                        },
                    )
                }
            }
        }

        AcuityBottomBar(
            current = state.destination,
            onSelect = appModel::navigateTo,
        )
    }
}
