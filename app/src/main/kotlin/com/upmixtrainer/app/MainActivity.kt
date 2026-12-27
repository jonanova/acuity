package com.upmixtrainer.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.upmixtrainer.app.ui.AppUiState
import com.upmixtrainer.app.ui.AppViewModel
import com.upmixtrainer.app.ui.Destination
import com.upmixtrainer.app.ui.components.AcuityBottomBar
import com.upmixtrainer.app.ui.components.AcuityTopBar
import com.upmixtrainer.app.ui.screens.ManualScreen
import com.upmixtrainer.app.ui.screens.PreferencesScreen
import com.upmixtrainer.app.ui.screens.ProgressScreen
import com.upmixtrainer.app.ui.screens.StartScreen
import com.upmixtrainer.app.ui.theme.AcuityColours
import com.upmixtrainer.training.FocusPlan
import com.upmixtrainer.training.MixedPlan
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.app.media.LocalFileProvider
import com.upmixtrainer.app.ui.screens.TrainingScreen
import com.upmixtrainer.app.ui.screens.TrainingViewModel
import com.upmixtrainer.app.ui.theme.UpmixTrainerTheme
import com.upmixtrainer.language.Language
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialReference
import kotlinx.coroutines.runBlocking

/**
 * Nobody reads it. A new value makes Compose draw everything below it again,
 * even the parts it would skip because nothing they were given has changed.
 */
private val LocalLanguage = staticCompositionLocalOf { Language.ENGLISH }

class MainActivity : ComponentActivity() {

    private lateinit var localFiles: LocalFileProvider
    private lateinit var catalog: MaterialCatalog

    /**
     * Owns the audio engine. It outlives this activity when the system recreates
     * it, so an engine kept here would not be the one that is playing.
     */
    private val trainingModel: TrainingViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                TrainingViewModel(AudioEngine(), catalog) as T
        }
    }

    private var availableTracks by mutableStateOf<List<MaterialReference>>(emptyList())

    private val pickAudio = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult

        // The picker returns either a single URI or a ClipData of several, and
        // building a pool is much easier if we accept both.
        val uris = buildList {
            data.data?.let(::add)
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) add(clip.getItemAt(i).uri)
            }
        }

        for (uri in uris) {
            // A persistable grant is what lets an imported track survive a restart.
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            localFiles.register(uri)
        }
        refreshTracks()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        localFiles = LocalFileProvider(applicationContext)
        // Streaming providers are deliberately not registered: they cannot
        // supply PCM, so they cannot back an A/B exercise. See the README.
        catalog = MaterialCatalog(listOf(BuiltInSignalProvider(), localFiles))
        refreshTracks()

        setContent {
            UpmixTrainerTheme {
                AppNavigation()
            }
        }
    }

    private fun refreshTracks() {
        availableTracks = runBlocking {
            BuiltInSignalProvider.SIGNALS + localFiles.list()
        }
    }

    private fun launchPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            putExtra(Intent.EXTRA_MIME_TYPES, LocalFileProvider.SUPPORTED_MIME_TYPES)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        pickAudio.launch(intent)
    }

    /**
     * The shell: a permanent bar, three destinations, and whatever the working
     * area is showing.
     *
     * Replaces the earlier three-step funnel of category, material, training,
     * which had no way back and no route to preferences or history at all.
     */
    @Composable
    private fun AppNavigation() {
        val appModel: AppViewModel = viewModel(
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AppViewModel(TrainerStore(filesDir)) as T
            },
        )

        val state by appModel.state.collectAsState()
        LaunchedEffect(LocalConfiguration.current) { appModel.followPhone(Language.ofComputer()) }

        CompositionLocalProvider(LocalLanguage provides state.language) { Shell(state, appModel) }
    }

    @Composable
    private fun Shell(state: AppUiState, appModel: AppViewModel) {
        // The picker writes into the activity; the shell reads from the view
        // model, so the two are kept in step here rather than duplicating the
        // list in both places.
        LaunchedEffect(availableTracks) { appModel.setTracks(availableTracks) }

        if (state.showPreferences) {
            PreferencesScreen(
                state = state,
                model = appModel,
                onAddMusic = ::launchPicker,
                onRemoveTrack = { reference ->
                    localFiles.forget(reference)
                    refreshTracks()
                },
                onClose = appModel::closePreferences,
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

                    Destination.MANUAL -> ManualScreen()

                    Destination.TRAIN -> if (state.inSession) {
                        TrainingScreen(
                            viewModel = trainingModel,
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
                                val pool = availableTracks.ifEmpty {
                                    BuiltInSignalProvider.SIGNALS
                                }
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

    override fun onStart() {
        super.onStart()
        trainingModel.returnToScreen()
    }

    override fun onStop() {
        super.onStop()
        trainingModel.leaveScreen()
    }
}



