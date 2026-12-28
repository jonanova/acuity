package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * No screen of the two apps has a text of its own that is said in one language only.
 *
 * The screens of the desktop app are also drawn in both languages and compared,
 * see `ScreenTourTest`. Those of the Android app cannot be drawn in a test, so
 * this reads what is written in the code.
 */
class ScreenSourcesTest {

    @Test
    fun `every text of a screen is said in both languages`() {
        val screens = listOf("app", "desktop").flatMap { module ->
            File("../$module/src/main/kotlin").walk()
                .filter { it.extension == "kt" && Regex("@Composable|Words").containsMatchIn(it.readText()) }
                .map { "$module/${it.name}" to it.readText() }
        }
        assertTrue("only ${screens.map { it.first }}", screens.count { it.first.startsWith("app") } > 8 && screens.size > 18)

        val single = screens.flatMap { (name, code) -> textsOfOneLanguage(code).map { "$name: $it" } }
        assertEquals("", single.joinToString("\n"))
    }

    @Test
    fun `it finds what it looks for`() {
        val code = """
            Text("Start session") // "a comment"
            Text(tr("Start (again)", "Noch \"einmal\""), title = "Level ${'$'}{state.level}")
            Text("${'$'}{hz.toInt()} Hz")
            Text("playing")
            error("only for programmers")
            require(level > 0) { "for them too" }
            type = "audio/*"
            Text("after a star")
            /** Not this. */
        """
        assertEquals(listOf("Start session", "Level ", "playing", "after a star"), textsOfOneLanguage(code))
    }

    private fun textsOfOneLanguage(code: String): List<String> {
        val bare = withoutCalls(code.replace("\r", "").replace(COMMENT, "").replace(FOR_PROGRAMMERS, ""))
        return STRING.findAll(bare).map { TEMPLATE.replace(it.groupValues[1], "") }
            .filter { text -> WORD.containsMatchIn(UNIT.replace(text, "")) && text !in SAME_EVERYWHERE && !NAME_IN_CODE.matches(text) }
            .toList()
    }

    /** [code] without the calls that give both languages, and without those the listener never sees. */
    private fun withoutCalls(code: String): String = buildString {
        var at = 0
        while (true) {
            val call = CALL.find(code, at) ?: break
            append(code, at, call.range.first)
            at = endOfCall(code, call.range.last + 1)
        }
        append(code, at, code.length)
    }

    private fun endOfCall(code: String, start: Int): Int {
        var at = start
        var open = 1
        while (open > 0) {
            when (code[at]) {
                '(' -> open++
                ')' -> open--
                '"' -> at = endOfString(code, at + 1)
            }
            at++
        }
        return at
    }

    private fun endOfString(code: String, start: Int): Int {
        var at = start
        var braces = 0
        while (code[at] != '"' || braces > 0) {
            when {
                code[at] == '\\' -> at++
                code.startsWith("\${", at) -> braces++
                code[at] == '}' && braces > 0 -> braces--
            }
            at++
        }
        return at
    }

    private companion object {
        val COMMENT = Regex("(?<!\\w)/\\*.*?\\*/|(?<![:\"])//[^\n]*", RegexOption.DOT_MATCHES_ALL)
        /** What went wrong inside the app. The listener is told in other words. */
        val FOR_PROGRAMMERS = Regex("\\brequire\\([^\n]*|[^\n]*\\berrors\\b[^\n]*")

        /** Those that give both languages, and those that take no text for the listener. */
        val CALL = Regex("\\b(tr|Words|Words\\.(same|figure)|checkNotNull|error|getProperty|getenv|Suppress)\\(")
        val STRING = Regex("\"((?:[^\"\\\\\n]|\\\\.)*)\"")
        val TEMPLATE = Regex("\\$\\{[^}]*\\}|\\$\\w+|\\\\u[0-9a-f]{4}|%[-+.0-9]*[a-z]")
        val WORD = Regex("\\p{L}{2,}")
        val UNIT = Regex("\\b(k?Hz|dB)\\b")

        /** Names of files, settings and exercises: without a space, and with a sign no word has. And the kinds of sound file. */
        val NAME_IN_CODE = Regex("[\\w./-]*[-_./][\\w./*-]*|local|wav|aiff?|au|mp3|ogg|flac")

        val SAME_EVERYWHERE = setOf("OK", "ok", "Pause", "Language  Sprache", "UpmixTrainer-Render")
    }
}
