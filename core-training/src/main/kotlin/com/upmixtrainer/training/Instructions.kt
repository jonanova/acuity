package com.upmixtrainer.training

import com.upmixtrainer.language.Words

/** The two buttons that play the right answer and the listener's own, once the answer is in. */
val CORRECT_ANSWER = Words("Correct", "Richtig")
val YOUR_ANSWER = Words("Yours", "Deine")

/**
 * What the training screen tells the listener to do, found by
 * [Exercise.instructionKey]. {A} and {B} are the names of the exercise's two versions.
 */
object Instructions {

    /** Added where the version to compare with would give the answer away. */
    val REFERENCE_HIDDEN = Words("You hear the balanced mix after your answer.", "Den ausgewogenen Mix hörst du nach deiner Antwort.")

    /** Under the faders until then. */
    val FADERS = Words(
        "The numbers give nothing away. What counts is how loud the instruments are next to each other, not how loud it all is.",
        "Die Zahlen verraten nichts. Es zählt, wie laut die Instrumente nebeneinander sind, nicht wie laut alles zusammen ist.",
    )

    /** Under the faders once the answer is in. */
    val FADER_MARKS = Words(
        "The mark shows where the fader stands in one good balance. The number: how many dB too loud (+) or too quiet (-) you are.",
        "Die Marke zeigt, wo der Fader in einer guten Balance steht. Die Zahl: wie viele dB du zu laut (+) oder zu leise (-) bist.",
    )

    /** For a new exercise that has no text of its own yet. */
    val GENERIC = Words("Compare {A} with {B}. What has changed?", "Vergleich {A} mit {B}. Was hat sich geändert?")

    /** The other texts ask about a setting; this question is about which version has one. */
    val TWO_INTERVALS = Words("One of the two versions has been changed. Which one, 1 or 2?", "Eine der beiden Fassungen wurde verändert. Welche, 1 oder 2?")

    fun of(exercise: Exercise, question: Question): Words =
        if (question.isDiscrimination) TWO_INTERVALS else named(TEXTS[exercise.instructionKey] ?: GENERIC, exercise)

    /** [text] with the names of the exercise's buttons for {A}, {B}, {C} and {Y}. */
    internal fun named(text: Words, exercise: Exercise): Words {
        val names = mapOf(
            "{A}" to exercise.referenceLabel,
            "{B}" to exercise.processedLabel,
            "{C}" to CORRECT_ANSWER,
            "{Y}" to YOUR_ANSWER,
        )
        return names.entries.fold(text) { filled, (mark, name) ->
            Words(filled.en.replace(mark, "\"${name.en}\""), filled.de.replace(mark, "„${name.de}“"))
        }
    }

    private val TEXTS = mapOf(
        "instruction_lowpass" to Words(
            "In {B}, the high tones are missing. From which tone on?",
            "Bei {B} fehlen die hohen Töne. Ab welchem Ton?",
        ),
        "instruction_highpass" to Words(
            "In {B}, the deep tones are missing. Up to which tone?",
            "Bei {B} fehlen die tiefen Töne. Bis zu welchem Ton?",
        ),
        "instruction_band_id" to Words(
            "In {B}, one part of the sound is louder (boost) or quieter (cut). Which part?",
            "Bei {B} ist ein Teil des Klangs lauter oder leiser. Welcher Teil?",
        ),
        "instruction_interchannel_level" to Words(
            "In {B}, the sound has moved to one side. Left or right, and how far?",
            "Bei {B} ist der Klang zu einer Seite gerückt. Links oder rechts, und wie weit?",
        ),
        "instruction_interchannel_delay" to Words(
            "In {B}, one side plays later. Which one, and how much later?",
            "Bei {B} spielt eine Seite später. Welche, und wie viel später?",
        ),
        "instruction_width" to Words(
            "In {B}, the sound is narrower or wider. How wide is it?",
            "Bei {B} ist der Klang schmaler oder breiter. Wie breit ist er?",
        ),
        "instruction_dynamics" to Words(
            "In {B}, loud and quiet are pressed closer together. How strongly?",
            "Bei {B} sind laut und leise enger zusammengedrückt. Wie stark?",
        ),
        "instruction_bright_dull" to Words(
            "Is {B} brighter or duller than {A}?",
            "Klingt {B} heller oder dumpfer als {A}?",
        ),
        "instruction_full_thin" to Words(
            "Is {B} fuller or thinner than {A}?",
            "Klingt {B} voller oder dünner als {A}?",
        ),
        "instruction_coloured" to Words(
            "In {B}, some notes jump out. How strongly? A bigger number means more.",
            "Bei {B} springen manche Töne heraus. Wie stark? Eine größere Zahl heißt mehr.",
        ),
        "instruction_reverberant" to Words(
            "{B} has an echo like a room. How much? A bigger number means more.",
            "Bei {B} klingt ein Raum nach. Wie viel Hall ist es? Eine größere Zahl heißt mehr.",
        ),
        "instruction_noisy" to Words(
            "There is noise behind the music. How far below it? A bigger number means less noise.",
            "Hinter der Musik rauscht es. Wie viel leiser ist das Rauschen? Eine größere Zahl heißt weniger Rauschen.",
        ),
        "instruction_hum" to Words(
            "There is a hum behind the music. How far below it? A bigger number means less hum.",
            "Hinter der Musik brummt es. Wie viel leiser ist das Brummen? Eine größere Zahl heißt weniger Brummen.",
        ),
        "instruction_feedback" to Words(
            "One tone whistles. Move the slider until it gets quiet.",
            "Ein Ton pfeift. Schieb den Regler, bis er leiser wird.",
        ),
        "instruction_room_modes" to Words(
            "One deep note booms louder and longer than the others. Which one?",
            "Ein tiefer Ton dröhnt lauter und länger als die anderen. Welcher?",
        ),
        "instruction_stage_wash" to Words(
            "In {B}, several microphones hear the same voice. How many?",
            "Bei {B} hören mehrere Mikrofone dieselbe Stimme. Wie viele?",
        ),
        "instruction_distortion" to Words(
            "{B} is turned up too far and scratches. How far? Both are equally loud.",
            "{B} ist zu weit aufgedreht und kratzt. Wie weit? Beide sind gleich laut.",
        ),
        "instruction_level_match" to Words(
            "Is {B} louder or quieter than {A}, and by how much?",
            "Ist {B} lauter oder leiser als {A}, und um wie viel?",
        ),
        "instruction_mix_balance" to Words(
            "One or more faders are wrong. Set them so that you hear every instrument well. Then hand in your mix and compare.",
            "Ein oder mehrere Fader stehen falsch. Stell sie so ein, dass du jedes Instrument gut hörst. Gib den Mix dann ab und vergleich.",
        ),
        "instruction_mix_check" to Words(
            "One part of this mix is too loud or too quiet. Which one? The whole song is always equally loud.",
            "Ein Teil dieses Mix ist zu laut oder zu leise. Welcher? Das ganze Lied ist immer gleich laut.",
        ),
    )
}
