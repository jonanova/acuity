package com.upmixtrainer.desktop

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingStatistics
import org.junit.After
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
    ) {
        open(id, level, width, height, tracks)
        screen.act { screen.model.startSession() }
    }

    protected fun open(
        id: String,
        level: Int = 1,
        width: Int = 1240,
        height: Int = 900,
        tracks: List<File> = emptyList(),
    ) {
        closeScreen()
        val store = TrainerStore(folder.newFolder())
        store.saveSettings(
            TrainerSettings(
                trackPaths = tracks.map { it.path },
                rotationMode = "FOCUS",
                categoryId = id,
                questionCount = 50,
            ),
        )
        store.saveStatistics(TrainingStatistics().recordLevel(id, level))
        screen = TestScreen(width, height, store)
    }

    protected fun click(node: SemanticsNode) = screen.click(node.boundsInRoot.center)

    protected fun find(text: String): SemanticsNode? = screen.nodes().firstOrNull { text in it.texts }

    protected fun button(text: String): SemanticsNode =
        checkNotNull(screen.nodes().firstOrNull { it.isButton && text in it.texts }) { "no button \"$text\"" }

    protected fun answers(): List<SemanticsNode> = screen.nodes()
        .filter { it.isButton && it.parent?.config?.contains(SemanticsActions.ScrollToIndex) == true }

    protected companion object {
        const val DYNAMICS = "cat13-dynamics"
        const val MIX_BALANCE = "live-mix-balance"
        const val FEEDBACK_NOTCH = "live-feedback-notch"

        /** As large as the window becomes for a session, and about the smallest useful one. */
        val SIZES = listOf(1240 to 900, 1100 to 700)
    }
}
