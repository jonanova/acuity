package com.upmixtrainer.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.scene.ComposeSceneContext
import androidx.compose.ui.scene.MultiLayerComposeScene
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.upmixtrainer.desktop.audio.DesktopAudioEngine
import com.upmixtrainer.desktop.ui.AcuityTheme
import com.upmixtrainer.desktop.ui.DesktopTrainerModel
import com.upmixtrainer.desktop.ui.DesktopUiState
import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.language.Language
import com.upmixtrainer.training.TrainerStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Surface
import java.io.File

/**
 * The real [TrainerApp], drawn into a picture instead of a window and used with
 * mouse and keys as a listener would.
 *
 * This is what `ImageComposeScene` does, built by hand because that class does
 * not tell which controls are on the screen. Call [SilentDevice.use] first.
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class TestScreen(
    val width: Int,
    val height: Int,
    store: TrainerStore,
    density: Float = 1f,
    /** Instead of the font of this computer. */
    letters: FontFamily? = null,
    /** What the computer speaks, so that no test depends on the one it runs on. */
    language: Language = Language.ENGLISH,
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val engine = DesktopAudioEngine()
    val model = onUi { DesktopTrainerModel(scope, engine, store = store, computerLanguage = language) }
    val state: DesktopUiState get() = model.state.value

    /** The side that is really playing, whatever the screen says. */
    val audiblePath: ComparisonPath get() = engine.selectedPath

    /** Whether the sound device is open, silent or not. */
    val isPlaying: Boolean get() = engine.isRunning

    private val owners = mutableListOf<SemanticsOwner>()
    private val surface = Surface.makeRasterN32Premul(width, height)
    private var frame = 0L
    private val scene = onUi {
        MultiLayerComposeScene(
            density = Density(density),
            size = IntSize(width, height),
            coroutineContext = Dispatchers.Main,
            composeSceneContext = object : ComposeSceneContext {
                override val platformContext = object : PlatformContext by PlatformContext.Empty {
                    override val semanticsOwnerListener = object : PlatformContext.SemanticsOwnerListener {
                        override fun onSemanticsOwnerAppended(semanticsOwner: SemanticsOwner) {
                            owners += semanticsOwner
                        }

                        override fun onSemanticsOwnerRemoved(semanticsOwner: SemanticsOwner) {
                            owners -= semanticsOwner
                        }

                        override fun onSemanticsChange(semanticsOwner: SemanticsOwner) = Unit
                        override fun onLayoutChange(semanticsOwner: SemanticsOwner, semanticsNodeId: Int) = Unit
                    }
                }
            },
        ).apply {
            setContent { AcuityTheme { WrittenIn(letters) { TrainerApp(model, {}, {}) } } }
            focusManager.requestFocus()
        }
    }

    init {
        // The saved settings arrive a moment after the model.
        await { it.storeLocation.isNotEmpty() }
        act {}
    }

    /** Runs [block] where the window would, and waits until its effects are on the screen. */
    fun act(block: () -> Unit) {
        onUi(block)
        await { !it.busy }
        // Each turn runs what the one before has started: a new state, its
        // composition, and the effects of that.
        repeat(3) { onUi(::draw) }
    }

    /** What is on the screen right after [block], before anything it started has run. */
    fun textsRightAfter(block: () -> Unit): List<String> = onUi {
        block()
        repeat(3) { draw() }
        allNodes().flatMap { it.texts }
    }

    /**
     * Presses and releases the mouse at [at].
     *
     * Both events come without a pause, as a tap on a trackpad sends them.
     */
    fun click(at: Offset) = act {
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at)
        scene.sendPointerEvent(PointerEventType.Release, at)
    }

    /** Presses the mouse on [from] and lets it go on [to]. */
    fun drag(from: Offset, to: Offset) {
        act {
            scene.sendPointerEvent(PointerEventType.Move, from)
            scene.sendPointerEvent(PointerEventType.Press, from)
        }
        act { scene.sendPointerEvent(PointerEventType.Move, to) }
        act { scene.sendPointerEvent(PointerEventType.Release, to) }
    }

    /** Turns the mouse wheel over [at]; negative [steps] go towards the top. */
    fun scroll(at: Offset, steps: Float) = act {
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = Offset(0f, steps))
    }

    /** Presses a key as the window does it: what the screen does not use goes to the shortcuts. */
    fun press(key: Key) {
        for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) {
            act {
                val event = KeyEvent(key, type)
                if (!scene.sendKeyEvent(event)) handleShortcut(event, model)
            }
        }
    }

    /** Everything on the screen that has a meaning, from back to front. */
    fun nodes(): List<SemanticsNode> = onUi(::allNodes)

    /** Every single text, also those that count as one with the button around them. */
    fun textNodes(): List<SemanticsNode> = onUi {
        fun below(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::below)
        owners.flatMap { below(it.unmergedRootSemanticsNode) }.filter { SemanticsProperties.Text in it.config }
    }

    private fun allNodes(): List<SemanticsNode> {
        fun below(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::below)
        return owners.flatMap { below(it.rootSemanticsNode) }
    }

    /** The colour of one pixel of the picture, as ARGB. */
    fun colourAt(x: Int, y: Int): Int = Bitmap().use { pixel ->
        pixel.allocN32Pixels(1, 1)
        surface.readPixels(pixel, x, y)
        pixel.getColor(0, 0)
    }

    fun savePicture(file: File) {
        // A click still glows for some frames.
        repeat(10) { onUi(::draw) }
        file.parentFile.mkdirs()
        file.writeBytes(surface.makeImageSnapshot().encodeToData()!!.bytes)
    }

    override fun close() {
        onUi {
            scene.close()
            scope.cancel()
        }
        engine.stop()
    }

    private fun draw() {
        scene.render(surface.canvas.asComposeCanvas(), frame)
        frame += FRAME_NANOS
    }

    private fun await(ready: (DesktopUiState) -> Boolean) = runBlocking {
        withTimeout(30_000) { model.state.first(ready) }
    }

    private fun <T> onUi(block: () -> T): T = runBlocking(Dispatchers.Main) { block() }

    private companion object {
        /** Long enough for every animation to be over after one frame. */
        const val FRAME_NANOS = 1_000_000_000L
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

/** What a control says, line by line; an icon has only its description. */
val SemanticsNode.texts: List<String>
    get() = config.getOrNull(SemanticsProperties.Text)?.map { it.text }
        ?: config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

val SemanticsNode.isButton: Boolean get() = SemanticsActions.OnClick in config
val SemanticsNode.isSlider: Boolean get() = SemanticsActions.SetProgress in config
val SemanticsNode.isFocused: Boolean get() = config.getOrNull(SemanticsProperties.Focused) == true
val SemanticsNode.isEnabled: Boolean get() = SemanticsProperties.Disabled !in config

/** Where a node is, including parts that are scrolled out of sight. */
val SemanticsNode.fullBounds: Rect
    get() = Rect(positionInRoot, Size(size.width.toFloat(), size.height.toFloat()))
