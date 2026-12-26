package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * What the listener reads is written in one place, also when both apps show it.
 *
 * The desktop app once had its own copies of the questions. One of them asked
 * "How much has been added?" long after the answers had become "First" and
 * "Second", because the change was made in the other copy only.
 */
class WrittenOnceTest {

    @Test
    fun `no two files hold the same sentence`() {
        val places = mutableMapOf<String, MutableSet<String>>()
        for (module in listOf("app", "desktop", "core-training", "core-media", "core-dsp")) {
            val sources = File("../$module/src/main/kotlin").walk().filter { it.extension == "kt" }.toList()
            assertTrue("no sources in $module", sources.isNotEmpty())
            for (source in sources) sentencesIn(source.readText()).forEach { places.getOrPut(it) { mutableSetOf() } += "$module/${source.name}" }
        }
        assertTrue("only ${places.size} sentences found", places.size > 200)
        assertEquals(emptyMap<String, Set<String>>(), places.filterValues { it.size > 1 })
    }

    private fun sentencesIn(code: String): List<String> {
        val joined = code.replace("\r", "").replace(COMMENT, "").replace(Regex("\"\\s*\\+\\s*\""), "")
        return STRING.findAll(joined).flatMap { it.groupValues[1].split(Regex("(?<=[.?!]) ")) }.map { it.trim() }
            .filter { it.replace(Regex("\\$\\{[^}]*\\}|\\$\\w+"), "").length >= LONG_ENOUGH && ' ' in it && "Locale" !in it }.toList()
    }

    private companion object {
        /** Shorter ones are labels such as "Start session". */
        const val LONG_ENOUGH = 38
        val COMMENT = Regex("/\\*.*?\\*/|(?<![:\"])//[^\n]*", RegexOption.DOT_MATCHES_ALL)
        val STRING = Regex("\"((?:[^\"\\\\\n]|\\\\.)*)\"")
    }
}
