package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Holds the version the apps show and the release history to each other. */
class ReleaseHistoryTest {

    private val history = File("../CHANGELOG.md").readLines()
    private val releases = history.filter { it.startsWith("## ") && it != "## Unreleased" }

    @Test
    fun `the newest release in the history is the version the apps show`() {
        assertEquals(AppInfo.VERSION, versionOf(releases.first()))
    }

    @Test
    fun `every release has a number, a date and something to tell`() {
        for (release in releases) {
            assertTrue(release, HEADING.matches(release))
            val told = history.drop(history.indexOf(release) + 1).takeWhile { !it.startsWith("## ") }
            assertTrue("$release says nothing", told.any { it.startsWith("- ") })
        }
    }

    @Test
    fun `releases run from the newest to the oldest, each number once`() {
        // As numbers, so that 1.10.0 comes after 1.9.0.
        val numbers = releases.map { release ->
            versionOf(release).split(".").fold(0) { sum, part -> sum * 1000 + part.toInt() }
        }
        assertEquals(numbers.distinct().sortedDescending(), numbers)
    }

    private fun versionOf(heading: String) = heading.removePrefix("## ").substringBefore(" ")

    private companion object {
        val HEADING = Regex("""## \d+\.\d+\.\d+ \(\d{4}-\d{2}-\d{2}\)""")
    }
}
