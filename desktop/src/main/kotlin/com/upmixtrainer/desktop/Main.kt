package com.upmixtrainer.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.upmixtrainer.desktop.media.DesktopFileProvider
import com.upmixtrainer.desktop.ui.AcuityTheme
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.swing.Swing
import java.awt.FileDialog
import java.io.File
import java.util.Locale
import javax.swing.JComponent
import javax.swing.JFileChooser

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
        onKeyEvent = { handleShortcut(it, model) },
    ) {
        LaunchedEffect(window) { keepPictureInPlace(window) }
        AcuityTheme {
            TrainerApp(
                model = model,
                onPickFolder = { pickFolder(model.lastFolder())?.let(model::addFolder) },
                onPickFiles = { model.addFiles(pickFiles(window, model.lastFolder())) },
            )
        }
    }
}

/**
 * Swing's directory chooser, which is the only one of the two that can select a
 * folder on Windows. It opens where the user last was.
 */
private fun pickFolder(startIn: File?): File? {
    // Swing would write its own buttons in the language of the computer.
    JComponent.setDefaultLocale(Locale.forLanguageTag(Language.current.code))
    val chooser = JFileChooser().apply {
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        dialogTitle = tr("Choose a folder with music", "Ordner mit Musik auswählen")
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
    val dialog = FileDialog(owner, tr("Choose music", "Musik auswählen"), FileDialog.LOAD).apply {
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

/** The logo on the window, from the icon files; see [com.upmixtrainer.training.AppLogo]. */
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

/** Enough for every category row, and for the 660 dp of the preferences, which open inside the window. */
internal val COMPACT_WIDTH = 1240.dp
internal val COMPACT_HEIGHT = 754.dp

/** What the training screen needs to show everything at once. */
internal val SESSION_HEIGHT = 900.dp
