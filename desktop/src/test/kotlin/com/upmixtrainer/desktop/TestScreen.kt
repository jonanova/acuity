package com.upmixtrainer.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import com.upmixtrainer.desktop.audio.DesktopAudioEngine
import com.upmixtrainer.desktop.ui.AcuityTheme
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import com.upmixtrainer.desktop.ui.DesktopUiState
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.language.Language
import com.upmixtrainer.training.TrainerStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File

/**
 * The real [TrainerApp], used with mouse and keys as a listener would.
 *
 * Call [SilentDevice.use] first.
 */
class TestScreen(
    width: Int,
    height: Int,
    store: TrainerStore,
    density: Float = 1f,
    /** Instead of the font of this computer. */
    letters: FontFamily? = null,
    /** What the computer speaks, so that no test depends on the one it runs on. */
    language: Language = Language.ENGLISH,
) : DrawnScreen(width, height, density) {

    private val engine = DesktopAudioEngine()
    val model = onUi { DesktopTrainerModel(scope, engine, store = store, computerLanguage = language) }
    val state: DesktopUiState get() = model.state.value

    /** The side that is really playing, whatever the screen says. */
    val audiblePath: ComparisonPath get() = engine.selectedPath

    /** Whether the sound device is open, silent or not. */
    val isPlaying: Boolean get() = engine.isRunning

    init {
        // The saved settings arrive a moment after the model.
        await { it.storeLocation.isNotEmpty() }
        show { AcuityTheme { WrittenIn(letters) { TrainerApp(model, {}, {}) } } }
    }

    override fun awaitIdle() = await { !it.busy }

    /** Presses a key as the window does it: what the screen does not use goes to the shortcuts. */
    @OptIn(InternalComposeUiApi::class)
    fun press(key: Key) {
        for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) {
            act {
                val event = KeyEvent(key, type)
                if (!send(event)) handleShortcut(event, model)
            }
        }
    }

    override fun close() {
        super.close()
        engine.stop()
    }

    private fun await(ready: (DesktopUiState) -> Boolean): Unit = runBlocking {
        withTimeout(30_000) { model.state.first(ready) }
    }
}

/** The letters of Windows need lines of 1.33 times their size, those of the Mac 1.18. Geneva stands in for them on a Mac. */
val TALL_LETTERS: FontFamily? =
    File("/System/Library/Fonts/Geneva.ttf").takeIf { it.exists() }?.let { FontFamily(Font(it)) }

@Composable
private fun WrittenIn(letters: FontFamily?, content: @Composable () -> Unit) {
    if (letters == null) return content()
    fun TextStyle.written() = copy(fontFamily = letters)
    MaterialTheme(
        typography = MaterialTheme.typography.run {
            Typography(
                displayLarge.written(), displayMedium.written(), displaySmall.written(),
                headlineLarge.written(), headlineMedium.written(), headlineSmall.written(),
                titleLarge.written(), titleMedium.written(), titleSmall.written(),
                bodyLarge.written(), bodyMedium.written(), bodySmall.written(),
                labelLarge.written(), labelMedium.written(), labelSmall.written(),
            )
        },
        content = content,
    )
}
