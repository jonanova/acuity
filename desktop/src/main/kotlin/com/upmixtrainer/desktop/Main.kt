package com.upmixtrainer.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.upmixtrainer.desktop.media.DesktopFileProvider
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.swing.Swing
import java.awt.FileDialog
import java.io.File
import javax.swing.JFileChooser

/**
 * Same dark palette as the Android app: critical listening happens in dim
 * rooms, and matching the two makes visual comparisons between platforms fair.
 */
private val DarkColours = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF00243A),
    secondary = Color(0xFF66BB6A),
    background = Color(0xFF121619),
    onBackground = Color(0xFFE3E6E9),
    surface = Color(0xFF1B2126),
    onSurface = Color(0xFFE3E6E9),
    surfaceVariant = Color(0xFF2A323A),
    onSurfaceVariant = Color(0xFFB4BDC6),
    error = Color(0xFFEF5350),
)

fun main() = application {
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Swing) }
    val model = remember { DesktopTrainerModel(scope) }
    val state by model.state.collectAsState()
    // Position is left to the platform. Centring explicitly centres on the
    // whole virtual desktop, which on a multi-monitor setup can put the title
    // bar off the top of the screen.
    val windowState = rememberWindowState(width = COMPACT_WIDTH, height = COMPACT_HEIGHT)

    // The two screens genuinely need different amounts of room: building a
    // session is a short fixed list, while training needs the plot, the
    // controls and the verdict all visible at once. Sizing to the larger of
    // the two would leave a band of empty space under the start button, which
    // is the dead space this layout set out to remove.
    //
    // Only the height moves, and only when it is still at whatever this code
    // last set it to. Touching a window the user has resized themselves would
    // be worse than the empty space.
    LaunchedEffect(state.inSession) {
        val wanted = if (state.inSession) SESSION_HEIGHT else COMPACT_HEIGHT
        val previous = if (state.inSession) COMPACT_HEIGHT else SESSION_HEIGHT
        if (windowState.size.height == previous) {
            windowState.size = windowState.size.copy(height = wanted)
        }
    }

    Window(
        onCloseRequest = {
            model.shutdown()
            exitApplication()
        },
        state = windowState,
        title = com.upmixtrainer.training.AppInfo.title,
        icon = trainerIcon(),
        onKeyEvent = { event ->
            // Switching A/B is done dozens of times per question, so it needs a
            // key as well as a button; reaching for the mouse each time breaks
            // concentration on what is being listened for.
            if (event.type != KeyEventType.KeyDown) return@Window false
            when (event.key) {
                Key.Spacebar -> {
                    model.toggleComparison()
                    true
                }

                Key.P -> {
                    model.togglePause()
                    true
                }

                Key.Enter, Key.NumPadEnter -> {
                    val state = model.state.value
                    if (state.revealAnswer) model.nextQuestion() else model.submit()
                    true
                }

                else -> {
                    val digit = DIGIT_KEYS.indexOf(event.key)
                    if (digit >= 0) {
                        model.select(digit)
                        true
                    } else {
                        false
                    }
                }
            }
        },
    ) {
        MaterialTheme(colorScheme = DarkColours) {
            TrainerApp(
                model = model,
                onPickFolder = { pickFolder(model.lastFolder())?.let(model::addFolder) },
                onPickFiles = { model.addFiles(pickFiles(window, model.lastFolder())) },
            )
        }
    }
}

/** 1 to 9 select the first nine answers. */
private val DIGIT_KEYS = listOf(
    Key.One, Key.Two, Key.Three, Key.Four, Key.Five,
    Key.Six, Key.Seven, Key.Eight, Key.Nine,
)

/**
 * Swing's directory chooser, which is the only one of the two that can select a
 * folder on Windows. It opens where the user last was.
 */
private fun pickFolder(startIn: File?): File? {
    val chooser = JFileChooser().apply {
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        dialogTitle = "Choose a folder of audio files"
        startIn?.let { currentDirectory = it }
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile
    } else {
        null
    }
}

/** AWT's dialog, which supports native multi-selection of files. */
private fun pickFiles(owner: java.awt.Frame, startIn: File?): List<File> {
    val dialog = FileDialog(owner, "Choose audio files", FileDialog.LOAD).apply {
        isMultipleMode = true
        startIn?.let { directory = it.absolutePath }
        setFilenameFilter { _, name ->
            name.substringAfterLast('.', "").lowercase() in
                DesktopFileProvider.SUPPORTED_EXTENSIONS
        }
        isVisible = true
    }
    return dialog.files?.toList().orEmpty()
}

/**
 * The application mark: a spectrum with one band picked out.
 *
 * It says what the tool is for in one glance - frequency, and singling one out
 * of many - and it survives being scaled to 16 pixels, which a waveform or an
 * ear silhouette does not.
 */
@Composable
private fun trainerIcon(): androidx.compose.ui.graphics.painter.Painter? =
    remember {
        runCatching {
            val stream = object {}.javaClass.getResourceAsStream("/icons/icon-128.png")
                ?: return@runCatching null
            androidx.compose.ui.graphics.painter.BitmapPainter(
                androidx.compose.ui.res.loadImageBitmap(stream),
            )
        }.getOrNull()
    }

/**
 * Enough for the session builder, with room to breathe.
 *
 * Sized so every category row is visible and the cards still clear the action
 * bar. Cards butted straight up against the bar read as clipped even when
 * nothing is missing.
 */
private val COMPACT_WIDTH = 1240.dp
private val COMPACT_HEIGHT = 754.dp

/** What the training screen needs to show everything at once. */
private val SESSION_HEIGHT = 900.dp





