package com.upmixtrainer.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import com.upmixtrainer.desktop.ui.Destination
import com.upmixtrainer.desktop.ui.PreferencePage
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.tr
import com.upmixtrainer.training.Manual
import com.upmixtrainer.training.TrainerSettings
import com.upmixtrainer.training.TrainerStore
import com.upmixtrainer.training.TrainingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The language setting, used as the listener does. `ScreenTourTest` looks at every text of every screen. */
class LanguageTest : ScreenTest() {

    @Test
    fun `the app follows the computer until a language is chosen, and keeps the choice`() {
        val store = TrainerStore(folder.newFolder())
        openOn(store, Language.GERMAN)
        assertNotNull(find("HANDBUCH"))
        closeScreen()
        openOn(store, Language.ENGLISH)
        assertNotNull(find("MANUAL"))

        click(button("Preferences"))
        click(button(PreferencePage.LANGUAGE.title.text))
        click(button("Deutsch"))
        assertNotNull(find("HANDBUCH"))
        assertNotNull(find("Die ganze App spricht die Sprache, die du hier wählst."))

        closeScreen()
        openOn(store, Language.ENGLISH)
        assertNotNull(find("HANDBUCH"))
        click(button("Einstellungen"))
        click(button(PreferencePage.LANGUAGE.title.text))
        click(button("English"))
        closeScreen()
        openOn(store, Language.GERMAN)
        assertNotNull(find("MANUAL"))
    }

    @Test
    fun `answers that were out of sight follow the language as well`() {
        // 22 answers, of which about twelve fit on the screen.
        start("cat03-band-id", level = 8, height = 700)
        assertEquals(22, state.optionLabels.size)
        for (language in listOf(Language.GERMAN, Language.ENGLISH, Language.GERMAN)) {
            screen.act { screen.model.setLanguage(language) }
            val seen = mutableSetOf<String>()
            for (steps in listOf(-100f, 3f, 100f)) {
                screen.scroll(answers().first { !it.boundsInRoot.isEmpty }.boundsInRoot.center, steps)
                seen += answers().filterNot { it.boundsInRoot.isEmpty }.flatMap { it.texts }.filter { "Hz" in it }
            }
            assertEquals(state.optionLabels.map { it.inLanguage(language) }.toSet(), seen)
        }
    }

    @Test
    fun `the statistics speak the language, also about answers saved before`() {
        // Only a test is kept, and only as a whole.
        val store = TrainerStore(folder.newFolder())
        store.saveSettings(TrainerSettings(rotationMode = "FOCUS", categoryId = "cat03-band-id", questionCount = 20, sessionMode = TrainingMode.TEST.name))
        openOn(store, Language.ENGLISH)
        screen.act { screen.model.startSession() }
        while (state.inSession) {
            screen.press(Key.One)
            screen.press(Key.Enter)
            screen.press(Key.Enter)
        }
        screen.act { screen.model.setLanguage(Language.GERMAN) }
        screen.act { screen.model.navigateTo(Destination.PROGRESS) }
        val texts = screen.nodes().flatMap { it.texts }
        assertTrue("$texts", texts.none { "boost" in it } && texts.any { "lauter" in it })
    }

    @Test
    fun `a page of the manual starts at its top`() {
        openOn(TrainerStore(folder.newFolder()), Language.ENGLISH, height = 700)
        screen.act { screen.model.navigateTo(Destination.MANUAL) }
        var scrolledAway = 0
        // The lines of the contents that can be clicked without scrolling them.
        for (section in Manual.sections.filter { button(it.title.text).run { boundsInRoot == fullBounds } }) {
            click(button(section.title.text))
            assertTrue("${section.id} starts further down", isInSight(section.title.text))
            screen.scroll(Offset(screen.width - 200f, screen.height - 200f), steps = 100f)
            if (!isInSight(section.title.text)) scrolledAway++
        }
        assertTrue("only $scrolledAway pages were long enough to scroll", scrolledAway > 5)
    }

    /** The title over the page, not its line in the contents. */
    private fun isInSight(title: String): Boolean = screen.nodes()
        .any { title in it.texts && SemanticsActions.OnClick !in it.config && it.fullBounds.left > 350 && it.boundsInRoot == it.fullBounds }

    private fun openOn(store: TrainerStore, computer: Language, height: Int = 900) {
        screen = TestScreen(1240, height, store, language = computer)
        assertEquals(tr("TRAIN", "TRAINING"), Destination.TRAIN.label.text.uppercase())
    }
}
