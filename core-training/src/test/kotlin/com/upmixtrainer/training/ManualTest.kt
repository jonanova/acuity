package com.upmixtrainer.training

import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.RECORDINGS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The manual is only useful if it stays true.
 *
 * Documentation that lives beside the code still rots unless something checks
 * it, so these tests hold it to the category registry: a new exercise without
 * guidance fails the build rather than shipping undocumented.
 */
class ManualTest {

    private val material: Words = Manual.section("material")!!.blocks
        .filterIsInstance<ManualBlock.Paragraph>()
        .fold(Words.NONE) { all, block -> all + block.text + " " }

    @Test
    fun `every playable category has a manual page`() {
        val undocumented = CategoryRegistry.entries
            .filter { it.status == CategoryStatus.AVAILABLE }
            .filter { Manual.forCategory(it.id) == null }
            .map { "${it.number}. ${it.workingTitle.en} (${it.id})" }

        if (undocumented.isNotEmpty()) {
            throw AssertionError(
                "These categories are playable but have no guidance in the manual:\n" +
                    undocumented.joinToString("\n"),
            )
        }
    }

    @Test
    fun `the manual does not document categories that do not exist`() {
        for (categoryId in Manual.documentedCategories) {
            assertTrue(
                "the manual documents $categoryId, which is not in the registry",
                runCatching { CategoryRegistry.entry(categoryId) }.isSuccess,
            )
        }
    }

    @Test
    fun `every category page says what to listen for and how to improve`() {
        for (entry in CategoryRegistry.entries.filter { it.status == CategoryStatus.AVAILABLE }) {
            val section = Manual.forCategory(entry.id)!!
            val headings = section.blocks.filterIsInstance<ManualBlock.Heading>().map { it.text.en }

            for (heading in listOf("What is this about?", "What you hear", "What to listen for", "The usual mistake", "How to improve", "The levels")) {
                assertTrue("${entry.id} has no '$heading'", heading in headings)
            }
            val steps = section.blocks.filterIsInstance<ManualBlock.Steps>()
            assertTrue("${entry.id} does not say what to do first", steps.single().items.size >= 2)
        }
    }

    @Test
    fun `category pages describe the ladder that is actually implemented`() {
        // The level names come from the exercise, so a renamed rung cannot
        // leave the manual describing something that no longer exists.
        for (entry in CategoryRegistry.entries.filter { it.status == CategoryStatus.AVAILABLE }) {
            val exercise = entry.exercise!!
            val texts = Manual.forCategory(entry.id)!!.blocks.flatMap { it.texts }
            for (part in listOf(exercise.levels.first().name, exercise.levels.last().name, exercise.referenceLabel, exercise.processedLabel)) {
                assertTrue("${entry.id} does not mention \"${part.en}\"", texts.any { part.en in it.en })
                assertTrue("${entry.id} does not mention \"${part.de}\"", texts.any { part.de in it.de })
            }
        }
    }

    @Test
    fun `the manual teaches technique before listing exercises`() {
        // A beginner who is told that 315 Hz sounds hollow learns nothing until
        // they know how to build that association, so ordering matters.
        val titles = Manual.chapters.map { it.title.en }
        assertEquals("Start here", titles.first())
        assertTrue(
            "technique should come before the exercise reference",
            titles.indexOf("Learning to listen") < titles.indexOf("The exercises"),
        )
    }

    @Test
    fun `the frequency chapter gives beginners concrete anchors`() {
        val section = Manual.section("learning-frequencies")
        assertNotNull(section)

        val tables = section!!.blocks.filterIsInstance<ManualBlock.Table>()
        assertTrue("expected an anchor table and a range table", tables.size >= 2)

        val anchors = tables.first()
        val anchorText = anchors.rows.flatten().joinToString(" ") { it.en }
        for (landmark in listOf("100 Hz", "1 kHz", "10 kHz")) {
            assertTrue("no anchor for $landmark", anchorText.contains(landmark))
        }

        val ranges = tables.last()
        assertTrue("the range table is too coarse", ranges.rows.size >= 8)
        assertTrue(
            "the range table should cover boosts and cuts",
            ranges.headers.any { it.en.contains("Boost", true) } &&
                ranges.headers.any { it.en.contains("Cut", true) },
        )
    }

    @Test
    fun `section ids are unique so navigation cannot collide`() {
        val ids = Manual.sections.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun `no section is empty`() {
        for (section in Manual.sections) {
            assertTrue("${section.id} has no title", section.title.isNotEmpty())
            assertTrue("${section.id} has no content", section.blocks.isNotEmpty())
        }
    }

    @Test
    fun `tables are rectangular`() {
        for (section in Manual.sections) {
            for (table in section.blocks.filterIsInstance<ManualBlock.Table>()) {
                for (row in table.rows) {
                    assertEquals(
                        "ragged table in ${section.id}: $row",
                        table.headers.size,
                        row.size,
                    )
                }
            }
        }
    }

    @Test
    fun `the manual credits every bundled recording`() {
        val text = Manual.section("about")!!.blocks
            .filterIsInstance<ManualBlock.Bullets>()
            .flatMap { it.items }
            .flatMap { listOf(it.en, it.de) }
        for (song in BandSong.values()) {
            for (entry in text.filter { it.startsWith(song.title) }.also { assertEquals(2, it.size) }) for (part in listOf(song.artist, song.licence, song.licenceUrl, song.sourceUrl)) {
                assertTrue("${song.title} is not credited with $part", entry.contains(part))
            }
        }
        for (recording in RECORDINGS) {
            for (entry in text.filter { it.startsWith(recording.title.en) || it.startsWith(recording.title.de) }.also { assertEquals(2, it.size) }) for (part in listOf(recording.artist, recording.licence, recording.licenceUrl, recording.sourceUrl)) {
                assertTrue("${recording.title.en} is not credited with $part", entry.contains(part))
            }
        }
    }

    @Test
    fun `texts about the credits name the section as the contents list does`() {
        val title = Manual.section("about")!!.title
        for (text in listOf(AppInfo.MATERIAL_NOTICE, material)) {
            assertTrue(text.en, "under ${title.en}" in text.en)
            assertTrue(text.de, "unter ${title.de}" in text.de)
        }
    }

    @Test
    fun `the manual's examples of which exercise uses which recording are true`() {
        assertTrue(material.en.contains("Noise and hum come with speech or with voice and guitar"))
        for (id in listOf("attr-noisy", "attr-hum")) {
            assertTrue(id, MaterialChoice.builtInFor(id)!!.containsAll(listOf("speech", "voice-guitar")))
        }
        assertTrue(material.en.contains("Width never comes with a mono recording"))
        val mono = RECORDINGS.filter { it.channels == 1 }.map { it.externalId }
        assertTrue(MaterialChoice.builtInFor("cat08-width")!!.none { it in mono })
    }

    @Test
    fun `no text promises pink noise in the built-in set`() {
        for (text in listOf(material, AppInfo.MATERIAL_NOTICE)) {
            assertFalse(text.en, text.en.contains("pink", true))
            assertFalse(text.de, text.de.contains("rosa", true))
        }
    }

    @Test
    fun `troubleshooting covers the faults users actually hit`() {
        val text = Manual.section("troubleshooting")!!.blocks
            .filterIsInstance<ManualBlock.Heading>()
            .joinToString(" ") { it.text.en }
            .lowercase()

        assertTrue("no guidance on identical-sounding A and B", text.contains("sound the same"))
        assertTrue("no guidance on panning", text.contains("move to the side"))
        assertTrue("no guidance on inaudible high options", text.contains("highest"))
    }
}
