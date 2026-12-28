package com.upmixtrainer.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.LaunchedEffect
import com.upmixtrainer.app.ui.AcuityApp
import com.upmixtrainer.app.ui.AppViewModel
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.app.audio.DeviceAudioEngine
import com.upmixtrainer.app.media.LocalFileProvider
import com.upmixtrainer.app.ui.screens.TrainingViewModel
import com.upmixtrainer.app.ui.theme.UpmixTrainerTheme
import com.upmixtrainer.language.Language
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialReference
import kotlinx.coroutines.runBlocking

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
                TrainingViewModel(DeviceAudioEngine(), catalog) as T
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

    @Composable
    private fun AppNavigation() {
        val appModel: AppViewModel = viewModel(
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AppViewModel(TrainerStore(filesDir)) as T
            },
        )
        LaunchedEffect(LocalConfiguration.current) { appModel.followPhone(Language.ofComputer()) }
        // The picker writes into the activity; the app reads from its model.
        LaunchedEffect(availableTracks) { appModel.setTracks(availableTracks) }

        AcuityApp(
            appModel = appModel,
            trainingModel = trainingModel,
            onAddMusic = ::launchPicker,
            onRemoveTrack = { reference ->
                localFiles.forget(reference)
                refreshTracks()
            },
        )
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



