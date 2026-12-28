package com.upmixtrainer.desktop

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import com.upmixtrainer.language.Language
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.RECORDINGS
import com.upmixtrainer.training.AppInfo
import com.upmixtrainer.training.AppLogo
import org.junit.Assert.assertEquals
import java.io.File
import kotlin.math.max

/**
 * What a program can tell about the screens it goes through, on a computer and
 * on a phone, and a picture of each in `build/screens` for somebody to look at.
 */
class TourReport(private val language: Language, part: String) {

    private val pictures = File("build/screens/${language.code}/$part").apply { deleteRecursively() }
    private val problems = mutableListOf<String>()

    /** The texts that are the same in both languages, with the screens they were seen on. */
    private val untranslated = mutableMapOf<String, String>()

    operator fun plusAssign(problem: String) {
        problems += problem
    }

    fun assertNoProblems() {
        assertEquals(problems.joinToString("\n"), 0, problems.size)
        val forgotten = untranslated.filterKeys { text ->
            val words = NAMES.fold(text) { left, name -> left.replace(name, "") }.removeSuffix(": ")
            words !in SAME_WORD && LETTERS.containsMatchIn(words)
        }
        assertEquals("the same in both languages: $forgotten", 0, forgotten.size)
    }

    /** Looks at what [screen] shows now. If it is [overAnother], the texts of that one shine through. */
    fun visit(name: String, screen: DrawnScreen, overAnother: Boolean = false, setLanguage: (Language) -> Unit) {
        screen.savePicture(File(pictures, "${name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}.png"))
        switchLanguage(name, screen, setLanguage)
        val all = screen.textNodes()
        for (text in all) checkText(name, text)
        if (overAnother) return
        val fixed = all.filterNot { it.canScroll }
        for ((i, one) in fixed.withIndex()) for (other in fixed.drop(i + 1)) {
            val shared = one.fullBounds.intersect(other.fullBounds)
            if (shared.width > 1 && shared.height > 1) this += "$name: ${one.texts} and ${other.texts} overlap"
        }
    }

    private fun checkText(name: String, text: SemanticsNode) {
        val layout = mutableListOf<TextLayoutResult>()
            .also { text.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it) }.first()
        val lines = 0 until layout.lineCount
        // Sizes are whole pixels, so up to one can be missing without a trace.
        // What is scrolled out of sight can be reached, but has to fit on its button all the same.
        val room = generateSequence(text.parent) { it.parent }.firstOrNull { it.isButton }?.fullBounds
        val hidden = when {
            !text.canScroll -> max(text.fullBounds.width - text.boundsInRoot.width, text.fullBounds.height - text.boundsInRoot.height)
            room != null -> text.fullBounds.run { maxOf(room.left - left, right - room.right, room.top - top, bottom - room.bottom) }
            else -> 0f
        }
        val missing = max(lines.maxOf { layout.getLineRight(it) - layout.getLineLeft(it) } - layout.size.width, layout.getLineBottom(lines.last) - layout.size.height)
        val written = layout.layoutInput.text.text.trimEnd()
        val seen = layout.getLineEnd(lines.last, visibleEnd = true)
        if (seen < written.length) this += "$name: only \"${written.take(seen)}\" is left of \"$written\""
        if (max(hidden, missing) > 1) this += "$name: ${text.texts} is cut off by ${max(hidden, missing)} pixels"
        if (layout.lineCount > 1 && FIGURE.matches(written)) this += "$name: \"$written\" is torn apart"
        for (end in lines.map { layout.getLineEnd(it) }) {
            if (end in 1 until written.length && written[end - 1].isLetter() && written[end].isLetter()) {
                this += "$name: a line ends in the middle of a word: \"${written.take(end)}|${written.drop(end)}\""
            }
        }
    }

    /** Every text follows the setting at once, also in the middle of a question. */
    private fun switchLanguage(name: String, screen: DrawnScreen, setLanguage: (Language) -> Unit) {
        val here = screen.textsInSight()
        val other = Language.values().single { it != language }
        screen.act { setLanguage(other) }
        val there = screen.textsInSight()
        // Of what scrolls there is less in sight where the words are longer.
        if (there.size != here.size && !screen.canScroll) this += "$name: ${here.size} texts, but ${there.size} in $other"
        for (text in here.intersect(there.toSet())) untranslated.putIfAbsent(text, name)
        screen.act { setLanguage(language) }
        if (screen.textsInSight() != here) this += "$name: not the same after switching back"
    }

    private val DrawnScreen.canScroll: Boolean
        get() = nodes().any { (it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() ?: 0f) > 0 }

    private fun DrawnScreen.textsInSight(): List<String> = nodes().filterNot { it.boundsInRoot.isEmpty }.flatMap { it.texts }

    /** The picture left of [title] is the logo of the icon files. */
    fun checkLogo(where: String, screen: DrawnScreen, title: String) {
        val name = screen.textNodes().last { title in it.texts }.fullBounds
        val background = screen.colourAt(name.left.toInt() - 2, name.top.toInt())
        val height = name.top.toInt() - 40..name.bottom.toInt() + 40
        val drawn = (max(0, name.left.toInt() - 100) until name.left.toInt()).flatMap { x -> height.map { y -> x to y } }
            .filter { (x, y) -> y > 0 && screen.colourAt(x, y) != background && screen.colourAt(x, y) in LOGO_COLOURS }
        val left = drawn.minOfOrNull { it.first } ?: return plusAssign("$where: no logo at \"$title\"")
        val top = drawn.minOf { it.second }
        val steps = AppLogo.stepsIn(drawn.maxOf { it.first } - left + 1, drawn.maxOf { it.second } - top + 1)
        val wrong = steps.count { screen.colourAt(left + it.x + it.width / 2, top + it.y + it.height / 2) != it.colour.toInt() }
        if (steps.size != 14 || wrong > 0) this += "$where: $wrong of ${steps.size} steps of the logo are wrong at \"$title\""
    }

    private companion object {
        /** Words that are the same in both languages. Everything here was looked at one by one. */
        val SAME_WORD = setOf(
            "ACUITY", "Acuity", "Language \u00B7 Sprache", "LANGUAGE \u00B7 SPRACHE", "English \u00B7 Deutsch", "English", "Deutsch",
            "Pause", "OK", "EQ", "Mono", "Original", "Mix", "FADER", "Kick", "Snare", "Bass", "Percussion", "Band", "Groove",
        )

        /** Songs and people. */
        val NAMES = BandSong.values().flatMap { listOf(it.title, it.artist) } + RECORDINGS.flatMap { listOf(it.artist, it.title.en.substringAfter(": ")) } + AppInfo.AUTHOR

        /** A figure with its unit, and nothing else. */
        val FIGURE = Regex("[\\d.,]+ \\p{L}+")

        /** Figures and units are no words. */
        val LETTERS = Regex("(?!\\b(?:k?Hz|dB|ms|\u00B5s|ok|LUFS)\\b)\\b\\p{L}{2,}")

        val LOGO_COLOURS = AppLogo.steps(64).map { it.colour.toInt() }.toSet()
    }
}

/** Scrolled out of sight is not cut off. */
val SemanticsNode.canScroll: Boolean
    get() = generateSequence(this) { it.parent }.any { SemanticsProperties.VerticalScrollAxisRange in it.config }
