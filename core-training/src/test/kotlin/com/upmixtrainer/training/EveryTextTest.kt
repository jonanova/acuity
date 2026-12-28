package com.upmixtrainer.training

import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.language.Language
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BandChannel
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.RECORDINGS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Nothing the training says is missing in one of the languages, or has got into the other one. */
class EveryTextTest {

    /** Every text the training can produce, with where it comes from. */
    private fun everyText(): List<Pair<String, Words>> = buildList {
        fun add(where: String, vararg words: Words?) = words.filterNotNull().forEach { add(where to it) }

        for (chapter in Manual.chapters) {
            add("chapter", chapter.title)
            for (section in chapter.sections) {
                add(section.id, section.title)
                for (block in section.blocks) add(section.id, *block.texts.toTypedArray())
            }
        }
        for (entry in CategoryRegistry.entries) add(entry.id, entry.workingTitle)
        for (family in CategoryFamily.values()) add("family", family.displayName)

        for (exercise in CategoryRegistry.availableExercises) {
            add(exercise.id, exercise.referenceLabel, exercise.processedLabel)
            for (sound in AnswerSounds.of(exercise)) add("${exercise.id}, sounds", sound.label, sound.sound)
            for (level in exercise.levels) {
                val question = exercise.nextQuestion(0, level, exercise.taskTypeFor(level), true, Random(level.level))
                add("${exercise.id} level ${level.level}", level.name, Instructions.of(exercise, question))
                add("${exercise.id} level ${level.level}", *question.options.map { it.label }.toTypedArray())
                if (question.isDiscrimination) {
                    val hint = ListeningHints.forDiscrimination(exercise)
                    add("${exercise.id}, hint", hint.listenFor, hint.why)
                } else for (correct in level.optionValues) for (chosen in level.optionValues - correct) {
                    val hint = ListeningHints.forAnswer(exercise, correct, chosen) ?: continue
                    add("${exercise.id}, hint", hint.listenFor, hint.why)
                }
                val session = SessionEngine(exercise, SessionConfig(startLevel = level.level), Random(level.level))
                val asked = session.nextQuestion()!!
                if (asked.isMatch) continue
                for (answer in listOf(asked.correctIndex, (asked.correctIndex + 1) % asked.options.size)) {
                    val again = SessionEngine(exercise, SessionConfig(startLevel = level.level), Random(level.level))
                    again.nextQuestion()
                    val result = again.answer(answer, 1_000)
                    add("${exercise.id}, verdict", Verdicts.choice(result))
                    add("${exercise.id}, result", again.summary().resultLine, listOf(again.summary()).resultTitle)
                }
            }
        }

        val ring = FeedbackNotchExercise()
        for (chosen in listOf(1000.0, 1600.0, 1700.0)) {
            val session = SessionEngine(ring, random = Random(1))
            session.nextQuestion()
            add("ring", Verdicts.ring(ring, 1000.0, chosen, session.answerMatch(chosen, 1_000)))
        }
        val balance = MixBalanceExercise()
        for (level in balance.levels) for (seed in 1..6) {
            val setup = balance.buildSetup(level, Random(seed), REFERENCE_SAMPLE_RATE)
            val left = setup.currentOffsetsDb()
            add("mix balance", setup.title, Verdicts.comparedWith(setup.channelNames[setup.anchorChannel]), Verdicts.comparedWith(null), Verdicts.balance(setup, left, false), Verdicts.balance(setup, left, true))
            add("mix balance", *setup.channelNames.toTypedArray())
        }
        add("level", Verdicts.levelChange(LevelChange(1, 2)), Verdicts.levelChange(LevelChange(2, 1)), Verdicts.correctInARow(1, 3))

        for (mode in TrainingMode.values()) add("mode", mode.displayName, mode.consequence)
        for (mode in RotationMode.values()) add("rotation", mode.title, mode.description)
        for (check in ChannelCheck.entries) add("check", check.label, check.expectation)
        for (part in MixPart.values()) {
            add("part", part.label, PartScore(part, 0, 0).text, PartScore(part, 6, 5).text)
        }
        for (ear in Ear.values()) add("ear", ear.label)
        for (song in BandSong.values()) for (channel in song.channels) add(song.title, channel.label, BandChannel.labelOf(channel.name))
        for (recording in RECORDINGS) add("recording", recording.title)

        val range = EarRange(63.0, 12_500.0)
        for (profile in listOf(
            ListeningProfile.untested(),
            ListeningProfile(left = range, right = range, calibratedEpochMs = 1),
            ListeningProfile(left = range, right = EarRange(63.0, 6_300.0), calibratedEpochMs = 1),
            ListeningProfile(perEar = false, left = range, right = range, calibratedEpochMs = 1),
        )) add("profile", profile.describe(), profile.usableRangeLabel, Calibration.result(profile), Calibration.start(profile))

        for (perEar in listOf(true, false)) {
            var step = CalibrationState(perEar)
            add("calibration", step.prompt, step.explanation)
            step = step.levelIsSet()
            while (step.frequencyHz != null) step = step.also { add("calibration", it.prompt, it.frequency, it.explanation) }.answered(true)
        }
        with(Calibration) {
            add("calibration", TITLE, HEADING, PURPOSE, HEADPHONES, EACH_EAR, SPEAKERS, BOTH_EARS, WHAT_IT_CHANGES, EARS_DIFFER)
            add("calibration", DELETE, LEVEL_IS_SET, HEARD, NOT_HEARD, CANCEL)
        }

        add("app", AppInfo.TAGLINE, AppInfo.CREDIT, AppInfo.BUILT_IN_SET, AppInfo.MUSIC_HINT, AppInfo.LOUDNESS_HINT, *AppInfo.notices.toTypedArray())
    }.distinct().filter { it.second.isNotEmpty() }

    @Test
    fun `no text is the same in both languages, except names and figures`() {
        val untranslated = texts.filter { (_, words) ->
            words.en == words.de && words.en !in SAME_WORD && NAMES.none { it in words.en } &&
                UNITS.replace(words.en, "").any(Char::isLetter)
        }
        assertTrue("Not translated:\n" + untranslated.distinctBy { it.second }.joinToString("\n") { "${it.first}: ${it.second.en}" }, untranslated.isEmpty())
    }

    @Test
    fun `no half of a sentence is in the other language`() {
        val wrong = texts.filter { (_, words) ->
            // Addresses and names are the same everywhere.
            val en = " ${strip(words.en)} "
            val de = " ${strip(words.de)} "
            GERMAN_ONLY.containsMatchIn(en) || ENGLISH_ONLY.containsMatchIn(de)
        }
        assertTrue("Mixed:\n" + wrong.joinToString("\n") { "${it.first}: ${it.second}" }, wrong.isEmpty())
    }

    @Test
    fun `no text shows how it was built`() {
        val wrong = texts.filter { (_, words) ->
            listOf(words.en, words.de).any { "Words(" in it || "null" in it || Regex("\\{[A-Z]}").containsMatchIn(it) || "  " in it || " ." in it || ".." in it }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** The manual is the same everywhere, and so is the calibration. */
    @Test
    fun `the manual keeps the calibration from nobody`() {
        val about = Regex("calibrat|kalibrier", RegexOption.IGNORE_CASE)
        val manual = Manual.sections.flatMap { section -> section.blocks.flatMap { it.texts } } + AppInfo.notices
        val told = manual.filter { about.containsMatchIn(it.en) || about.containsMatchIn(it.de) }
        assertTrue("nothing about it", told.isNotEmpty())
        for (words in told) for (text in listOf(words.en, words.de)) {
            assertFalse("\"$text\" is true on every device", Regex("\\b(Mac|Windows|Android)\\b").containsMatchIn(text))
        }
    }

    /** A tone that was not heard stays where too few answers would be left. A text that says "never" is not true. */
    @Test
    fun `nobody is promised that every tone they cannot hear is left out`() {
        val about = Regex("calibrat|kalibrier", RegexOption.IGNORE_CASE)
        val promise = Regex("can(not)? hear|outside|hören kannst|außerhalb")
        val manual = Manual.sections.flatMap { section -> section.blocks.flatMap { it.texts } }.filter { about.containsMatchIn(it.en) }
        val promises = (manual + Calibration.WHAT_IT_CHANGES).flatMap { listOf(it.en, it.de) }.filter(promise::containsMatchIn)
        assertEquals("Preferences and the first steps, in both languages", 4, promises.size)
        for (text in promises) {
            assertTrue("\"$text\" names no exception", Regex("\\b${ListeningProfile.MINIMUM_OPTIONS} (answers|Antworten)").containsMatchIn(text))
        }
    }

    @Test
    fun `German figures have a comma, English ones a point`() {
        val wrong = texts.filter { (_, words) ->
            Regex("\\d\\.\\d").containsMatchIn(strip(words.de)) || Regex("\\d,\\d(?!\\d\\d)").containsMatchIn(strip(words.en))
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun `both languages name the same figures`() {
        fun figures(text: String) = Regex("\\d+([.,]\\d+)?").findAll(text).map { it.value.replace(',', '.') }.toList().sorted()
        val wrong = texts.filter { (_, words) -> figures(words.en) != figures(words.de) }
        assertTrue(wrong.joinToString("\n") { "${it.first}: ${it.second.en} | ${it.second.de}" }, wrong.isEmpty())
    }

    @Test
    fun `quotation marks are those of the language`() {
        val wrong = texts.filter { (_, words) ->
            listOf('„', '“', '”').any { it in words.en } || '"' in words.de ||
                words.de.count { it == '„' } != words.de.count { it == '“' } || words.en.count { it == '"' } % 2 != 0
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun `German talks to the listener as to a friend`() {
        val formal = texts.filter { (_, words) -> Regex("\\b(Ihnen|Ihre?[mnrs]?|\\p{L}+en Sie)\\b").containsMatchIn(words.de) }
        assertTrue(formal.joinToString("\n") { it.second.de }, formal.isEmpty())
    }

    @Test
    fun `results saved in English are shown in the language of the app`() {
        var looked = 0
        for (exercise in CategoryRegistry.availableExercises) for (level in exercise.levels) for (value in level.optionValues) {
            val label = exercise.formatValue(value)
            assertEquals("${exercise.id}: ${label.en}", label, SavedLabels.of(exercise.id, label.en))
            looked++
        }
        assertTrue("$looked", looked > 300)
        assertEquals(FIRST, SavedLabels.of("attr-hum", "First"))
        // An answer older versions had, and a file from who knows where.
        assertEquals("45 dB leiser", SavedLabels.of("attr-noisy", "45 dB below").de)
        assertEquals("1,3 kHz", SavedLabels.of("live-feedback-notch", "1.3 kHz").de)
        assertEquals(Words.same("something"), SavedLabels.of("gone", "something"))
    }

    @Test
    fun `the app speaks the language of the computer until one is chosen`() {
        assertEquals(Language.GERMAN, TrainerSettings().languageOn(Language.GERMAN))
        assertEquals(Language.ENGLISH, TrainerSettings().languageOn(Language.ENGLISH))
        assertEquals(Language.ENGLISH, TrainerSettings(language = "en").languageOn(Language.GERMAN))
        // A language only a newer version knows.
        assertEquals(Language.GERMAN, TrainerSettings(language = "fr").languageOn(Language.GERMAN))
        assertEquals(Language.GERMAN, Language.ofComputer(java.util.Locale("de", "AT")))
        assertEquals(Language.ENGLISH, Language.ofComputer(java.util.Locale("fr", "FR")))
    }

    private fun strip(text: String): String =
        (NAMES + "Version ${AppInfo.VERSION}" + "version ${AppInfo.VERSION}").fold(text) { left, name -> left.replace(name, "") }
            .replace(Regex("https?://\\S+"), "").replace(Regex("CC(0 |[ -]BY)[^,;)]*"), "").replace(Regex("Creative Commons[^,;)]*"), "")

    private val texts get() = ALL

    private companion object {
        /** Collecting them takes some seconds, and every test wants them. */
        val ALL by lazy { EveryTextTest().everyText() }

        /** Words that are spelled alike in both languages. Everything here was looked at one by one. */
        val SAME_WORD = setOf("Mono", "Original", "Mix", "EQ", "Fader", "Kick", "Snare", "Bass", "Percussion")

        val UNITS = Regex("\\b(k?Hz|dB|ms|µs|s|L|R|Q)\\b")

        /** Songs and people. */
        val NAMES: List<String> = BandSong.values().flatMap { listOf(it.title, it.artist) } + RECORDINGS.flatMap { listOf(it.artist, it.title.en.substringAfter(": ")) } + AppInfo.AUTHOR + AppInfo.NAME

        val GERMAN_ONLY = Regex("[äöüßÄÖÜ]|\\b(der|das|und|nicht|ist|mit|von|zu|auf|eine?|ein)\\b")
        val ENGLISH_ONLY = Regex("\\b(the|and|is|are|with|you|your|of|to|not|it|this|that|from|louder|quieter|left|right|voice)\\b", RegexOption.IGNORE_CASE)
    }
}
