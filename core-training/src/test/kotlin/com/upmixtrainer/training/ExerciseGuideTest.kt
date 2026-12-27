package com.upmixtrainer.training

import com.upmixtrainer.language.Language
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BandSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The page behind "What should I listen for?": complete, true, and in words a child of ten knows. */
class ExerciseGuideTest {

    /** What everybody reads. The rest of the page is headed "For experts". */
    private val ExerciseGuide.forEverybody: List<Words>
        get() = about + a + b + steps + aboutAnswers + mistake + improve +
            AnswerSounds.of(CategoryRegistry.exercise(categoryId)).map { it.sound + "." }

    private val pages = EXERCISE_GUIDES.flatMap { guide ->
        Language.values().map { language ->
            Triple(guide.categoryId, language, guide.forEverybody.map { it.inLanguage(language) }.filter(String::isNotEmpty))
        }
    }

    @Test
    fun `a page is as easy to read as a children's book`() {
        for ((id, language, texts) in pages) {
            val sentences = texts.flatMap(::sentences)
            val longest = sentences.maxByOrNull { words(it).size }!!
            assertTrue("$id, $language: ${words(longest).size} words in \"$longest\"", words(longest).size <= 24)

            val lix = lix(sentences)
            assertTrue("$id, $language: LIX is ${lix.toInt()}", lix <= if (language == Language.GERMAN) 27 else 22)
        }
    }

    @Test
    fun `the measure itself tells easy from hard`() {
        // The page about compression as it was up to version 1.5.0. A listener asked for a better one.
        val before = "Recognising compression and estimating the ratio. What happens between hits, not during them. " +
            "Room and reverb rising behind the instruments. Pumping: the mix breathing with the loudest element. " +
            "Judging by loudness. Levels are compensated, so the compressed version is not louder; it merely moves less. " +
            "Start at level 1, where the choice is between gentle and crushed. " +
            "Learn what heavy compression does before trying to grade it."
        val now = pages.single { it.first == "cat13-dynamics" && it.second == Language.ENGLISH }.third
        val (old, new) = lix(sentences(before)) to lix(now.flatMap(::sentences))
        assertTrue("before $old, now $new", old > 2 * new)
    }

    @Test
    fun `words only mixers know stand under "For experts"`() {
        for ((id, language, texts) in pages) for (text in texts) {
            val found = TRADE_WORDS.find(text)?.value
            assertTrue("$id, $language: \"$found\" in \"$text\"", found == null)
        }
    }

    @Test
    fun `every answer of every exercise is explained`() {
        for (exercise in CategoryRegistry.availableExercises) for (level in exercise.levels) {
            if (exercise.taskTypeFor(level) != TaskType.IDENTIFY) continue
            for (value in level.optionValues) {
                assertTrue(
                    "${exercise.id} level ${level.level}: nothing about \"${exercise.formatValue(value).en}\"",
                    AnswerSounds.of(exercise, value) != null,
                )
            }
        }
    }

    @Test
    fun `no explanation is for answers that never come up`() {
        for (exercise in CategoryRegistry.availableExercises) {
            val asked = exercise.levels.filter { exercise.taskTypeFor(it) == TaskType.IDENTIFY }.flatMap { it.optionValues }
            for (row in AnswerSounds.of(exercise)) {
                // The bands of the ear are the same table everywhere, whether or not each is asked for.
                if (exercise is BandIdExercise) continue
                assertTrue("${exercise.id}: \"${row.label.en}\"", asked.isEmpty() || asked.any(row.covers))
            }
        }
    }

    @Test
    fun `every fader is explained`() {
        val channels = BandSong.values().flatMap { song -> song.channels.map { it.name } }.toSet()
        assertEquals(channels, FADER_SOUNDS.map { it.first }.toSet())
    }

    @Test
    fun `a button that is named is on the screen`() {
        for (guide in EXERCISE_GUIDES) {
            val page = Manual.forCategory(guide.categoryId)!!.blocks.flatMap { it.texts }
            for (words in page) {
                assertTrue("${guide.categoryId}: a mark is left in \"${words.en}\"", listOf(words.en, words.de).none { Regex("\\{\\w}") in it })
            }
            val exercise = CategoryRegistry.exercise(guide.categoryId)
            val labels = exercise.levels.flatMap { level -> level.optionValues.map(exercise::formatValue) } +
                exercise.referenceLabel + exercise.processedLabel + CORRECT_ANSWER + YOUR_ANSWER + FIRST + SECOND +
                exercise.levels.map { it.name }
            for (text in guide.forEverybody) for (language in Language.values()) {
                val quoted = Regex(if (language == Language.GERMAN) "„([A-ZÄÖÜ][^“]*)“" else "\"([A-Z][^\"]*)\"").findAll(text.inLanguage(language))
                for (name in quoted.map { it.groupValues[1] }) {
                    assertTrue(
                        "${guide.categoryId}, $language: there is no \"$name\"",
                        labels.any { " $name " in " ${it.inLanguage(language)} " || " ${name.lowercase()} " in " ${it.inLanguage(language)} " },
                    )
                }
            }
        }
    }

    @Test
    fun `every page has something of its own to say`() {
        for (part in listOf<(ExerciseGuide) -> Any>({ it.about }, { it.steps }, { it.mistake }, { it.improve }, { it.experts })) {
            assertEquals(EXERCISE_GUIDES.size, EXERCISE_GUIDES.map(part).distinct().size)
        }
        assertEquals(CategoryRegistry.availableExercises.map { it.id }.toSet(), EXERCISE_GUIDES.map { it.categoryId }.toSet())
    }

    private fun sentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?:])[\"“]?\\s+")).filter { words(it).isNotEmpty() }

    private fun words(sentence: String): List<String> = Regex("[\\p{L}][\\p{L}'’-]*").findAll(sentence).map { it.value }.toList()

    /**
     * Words per sentence plus the share of words longer than six letters.
     *
     * Under 30 counts as very easy, like books for children. German comes out
     * higher, because it writes in one word what English writes in two.
     */
    private fun lix(sentences: List<String>): Double {
        val words = sentences.flatMap(::words)
        return words.size.toDouble() / sentences.size + 100.0 * words.count { it.length > 6 } / words.size
    }

    private companion object {
        val TRADE_WORDS = Regex(
            "\\b(ratio|threshold|transient|sustain|attack|release|timbre|sibilan|precedence|comb filter|phantom|haas|spectr|attenuat|" +
                "decorrelat|resonan|modal|modes?\\b|cutoff|slope|bandwidth|RMS|LUFS|harmonics?|clipping|decay|gain|programme|" +
                "Schwellwert|Transiente|Verhältnis|Einschwing|Kammfilter|Phantommitte|Grenzfrequenz|Flankensteilheit|Bandbreite|" +
                "Obert[öo]n|Raummode|Klangfarbe|Dynamikumfang|Nachhallzeit|Pegel)",
            RegexOption.IGNORE_CASE,
        )
    }
}
