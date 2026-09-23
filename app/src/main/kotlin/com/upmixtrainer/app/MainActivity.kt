package com.upmixtrainer.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.app.media.LocalFileProvider
import com.upmixtrainer.app.ui.screens.CategoryListScreen
import com.upmixtrainer.app.ui.screens.MaterialScreen
import com.upmixtrainer.app.ui.screens.TrainingScreen
import com.upmixtrainer.app.ui.screens.TrainingViewModel
import com.upmixtrainer.app.ui.theme.UpmixTrainerTheme
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialReference
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    private lateinit var localFiles: LocalFileProvider
    private lateinit var catalog: MaterialCatalog
    private val audioEngine = AudioEngine()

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

    /** Minimal three-step flow: category, material pool, training. */
    @Composable
    private fun AppNavigation() {
        var selectedCategory by remember { mutableStateOf<String?>(null) }
        var selectedTracks by remember { mutableStateOf<Set<String>>(emptySet()) }
        var training by remember { mutableStateOf(false) }

        val viewModel: TrainingViewModel = viewModel(
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    TrainingViewModel(audioEngine, catalog) as T
            },
        )

        val category = selectedCategory

        when {
            category == null -> CategoryListScreen(
                onCategorySelected = { selectedCategory = it },
                levelFor = { 1 },
                modifier = Modifier,
            )

            !training -> {
                // Back from the material pool returns to the catalogue rather
                // than leaving the application.
                BackHandler { selectedCategory = null }
                MaterialScreen(
                tracks = availableTracks,
                selected = selectedTracks,
                onToggle = { reference ->
                    selectedTracks = if (reference.externalId in selectedTracks) {
                        selectedTracks - reference.externalId
                    } else {
                        selectedTracks + reference.externalId
                    }
                },
                onImportFile = ::launchPicker,
                onStart = {
                    val pool = availableTracks.filter { it.externalId in selectedTracks }
                    if (pool.isNotEmpty()) {
                        training = true
                        viewModel.startSession(category, pool)
                    }
                },
                )
            }

            else -> TrainingScreen(
                viewModel = viewModel,
                onFinished = {
                    viewModel.stop()
                    training = false
                    selectedCategory = null
                },
            )
        }
    }

    override fun onStop() {
        super.onStop()
        // Releasing the track on background keeps us from holding the audio
        // focus and the low-latency path while the listener is elsewhere.
        audioEngine.stop()
    }
}

