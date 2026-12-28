package com.upmixtrainer.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** README.md is the first thing anybody sees of the app on GitHub, and nobody notices there when it is out of date. */
class ReadmeTest {

    private val readme = File("../README.md").readText()

    @Test
    fun `it is called what the app is called`() {
        assertEquals(AppInfo.NAME, Regex("<h1[^>]*>(.*?)</h1>").find(readme)?.groupValues?.get(1))
    }

    @Test
    fun `it lists every exercise and counts them right`() {
        val exercises = CategoryRegistry.entries.filter { it.status == CategoryStatus.AVAILABLE }.map { it.workingTitle.en }
        assertEquals("missing in README.md", emptyList<String>(), exercises.filterNot { "| **$it** |" in readme })
        assertTrue("README.md does not say ${exercises.size} exercises", "${exercises.size} exercises" in readme)
    }

    @Test
    fun `every picture and page it shows is there`() {
        val links = Regex("""(?:src="|href="|]\()([^")#]+)""").findAll(readme).map { it.groupValues[1] }.filterNot { "://" in it }.toList()
        assertTrue("$links", links.any { it.endsWith(".png") })
        assertEquals("not there", emptyList<String>(), links.filterNot { File("..", it).exists() })
    }
}
