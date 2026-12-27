package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.font.FontFamily
import com.upmixtrainer.language.Language
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingStatistics
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File

/** A test on the [TestScreen]: opens sessions, and finds what is on the screen. */
abstract class ScreenTest {

    @get:Rule
    val folder = TemporaryFolder()

    protected lateinit var screen: TestScreen
    protected val state get() = screen.state

    @Before
    fun useSilentDevice() = SilentDevice.use()

    @After
    fun closeScreen() {
        if (::screen.isInitialized) screen.close()
    }

    /** Starts a session of one exercise. Without [tracks] it plays the built-in ones. */
    protected fun start(
        id: String,
        level: Int = 1,
        width: Int = 1240,
        height: Int = 900,
        tracks: List<File> = emptyList(),
        compensateLevel: Boolean = true,
        letters: FontFamily? = null,
        language: Language = Language.ENGLISH,
    ) {
        open(id, level, width, height, tracks, compensateLevel, letters, language)
        screen.act { screen.model.startSession() }
    }

    protected fun open(
        id: String,
        level: Int = 1,
        width: Int = 1240,
        height: Int = 900,
        tracks: List<File> = emptyList(),
        compensateLevel: Boolean = true,
        letters: FontFamily? = null,
        language: Language = Language.ENGLISH,
    ) {
        closeScreen()
        val store = TrainerStore(folder.newFolder())
        store.saveSettings(
            TrainerSettings(
                trackPaths = tracks.map { it.path },
                rotationMode = "FOCUS",
                categoryId = id,
                questionCount = 50,
                compensateLevel = compensateLevel,
            ),
        )
        store.saveStatistics(TrainingStatistics().recordLevel(id, level))
        screen = TestScreen(width, height, store, letters = letters, language = language)
    }

    protected fun click(node: SemanticsNode) = screen.click(node.boundsInRoot.center)

    protected fun find(text: String): SemanticsNode? = screen.nodes().firstOrNull { text in it.texts }

    protected fun button(text: String): SemanticsNode =
        checkNotNull(screen.nodes().firstOrNull { it.isButton && text in it.texts }) { "no button \"$text\"" }

    protected fun answers(): List<SemanticsNode> = screen.nodes()
        .filter { it.isButton && it.parent?.config?.contains(SemanticsActions.ScrollToIndex) == true }

    /** The faders of Mix balance, without the output level below them. */
    protected fun faders(): List<SemanticsNode> =
        if (state.faderNames.isEmpty()) emptyList() else screen.nodes().filter { it.isSlider }.dropLast(1)

    protected fun assertWhole(where: String, node: SemanticsNode) {
        val window = Rect(0f, 0f, screen.width.toFloat(), screen.height.toFloat())
        val bounds = node.fullBounds
        assertEquals("$where: ${node.texts} is cut off", bounds, node.boundsInRoot)
        assertEquals("$where: ${node.texts} is outside the window", bounds, bounds.intersect(window))
    }

    protected companion object {
        const val DYNAMICS = "cat13-dynamics"
        const val MIX_BALANCE = "live-mix-balance"
        const val FEEDBACK_NOTCH = "live-feedback-notch"

        /** As large as the window becomes for a session, and about the smallest useful one. */
        val SIZES = listOf(1240 to 900, 1100 to 700)
    }
}
