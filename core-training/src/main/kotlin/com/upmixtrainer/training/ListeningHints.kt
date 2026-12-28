package com.upmixtrainer.training

import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.language.Words
import java.util.Locale
import kotlin.math.abs

/**
 * Coaching shown after a wrong answer.
 *
 * [listenFor] says what the right answer sounds like. [why] explains the
 * mistake that was actually made, which is the part that teaches: "an octave
 * too low" is far more useful than "wrong".
 */
data class ListeningHint(
    val listenFor: Words,
    val why: Words? = null,
)

/**
 * Builds the hint shown after a wrong answer.
 *
 * What an answer sounds like comes from [AnswerSounds], so the hint says the
 * same as the help page. What to do next time is here, so the wording can be
 * reviewed and tested in one place.
 */
object ListeningHints {

    /** Coaching for a wrong choice. After a right one it would only teach to read instead of to listen. */
    fun after(exercise: Exercise, result: AnswerResult): ListeningHint? {
        val answered = result.answered
        return when {
            answered.isCorrect -> null
            answered.question.isDiscrimination -> forDiscrimination(exercise)
            else -> forAnswer(exercise, answered.question.correctOption.value, answered.chosenOption.value)
        }
    }

    /**
     * Coaching for a two-interval question.
     *
     * The option values in that task are presentation slots, not parameter
     * values, so the value-based hints would produce nonsense. What helps at
     * threshold is advice on *how* to listen rather than what to listen for.
     */
    fun forDiscrimination(exercise: Exercise): ListeningHint {
        val what = when (exercise) {
            is ColouredExercise -> Words("some notes jump out", "springen manche Töne heraus")
            is ReverberantExercise -> Words("the sound goes on in the gaps", "klingt es in den Lücken weiter")
            is NoisyExercise -> Words("a soft \"shhhh\" stays in the gaps", "bleibt in den Lücken ein leises „schhhh“")
            is HumExercise -> Words("a deep \"mmmm\" stays in the gaps", "bleibt in den Lücken ein tiefes „mmmm“")
            is DistortionExercise -> Words("the loudest hits are a bit hard and scratchy", "sind die lautesten Schläge etwas hart und kratzig")
            is LevelMatchExercise -> Words("everything is a tiny bit louder or quieter", "ist alles ein winziges bisschen lauter oder leiser")
            is InterchannelLevelExercise -> Words("the sound leans a tiny bit to one side", "neigt sich der Klang ein wenig zu einer Seite")
            is InterchannelDelayExercise -> Words("the sound leans a tiny bit to one side", "neigt sich der Klang ein wenig zu einer Seite")
            is DynamicsExercise -> Words("the quiet sounds after a hit are a tiny bit louder", "sind die leisen Töne nach einem Schlag ein winziges bisschen lauter")
            is StageWashExercise -> Words("the voice is a bit hollow and further away", "klingt die Stimme etwas hohl und weiter weg")
            else -> Words("something is different", "ist etwas anders")
        }
        return ListeningHint(
            listenFor = Words(
                "In one of the two, ${what.en}. It is very faint here, so nobody hears it at once.",
                "Bei einem der beiden ${what.de}. Das ist hier sehr schwach, sofort hört das niemand.",
            ),
            why = Words(
                "Switch quickly, many times. If you listen to one of them for a long time, you forget how the other one sounded.",
                "Schalte schnell und oft um. Hörst du eins lange, vergisst du, wie das andere klang.",
            ),
        )
    }

    fun forAnswer(
        exercise: Exercise,
        correctValue: Double,
        chosenValue: Double,
    ): ListeningHint? {
        val why = why(exercise, correctValue, chosenValue) ?: return null
        val sound = if (exercise is BandIdExercise) bandSound(correctValue)
        else AnswerSounds.of(exercise, correctValue) ?: return null
        return ListeningHint(place(exercise, correctValue) + sound + ".", why)
    }

    /** A row about left and right leaves out which of the two it was. */
    private fun place(exercise: Exercise, correct: Double): Words = when (exercise) {
        is InterchannelLevelExercise ->
            if (correct > 0) Words("The right side was louder. ", "Rechts war lauter. ") else Words("The left side was louder. ", "Links war lauter. ")
        is InterchannelDelayExercise ->
            if (correct > 0) Words("The right side was late. ", "Rechts war zu spät. ") else Words("The left side was late. ", "Links war zu spät. ")
        is LevelMatchExercise ->
            if (correct > 0) Words("It was louder. ", "Es war lauter. ") else Words("It was quieter. ", "Es war leiser. ")
        else -> Words.NONE
    }

    private fun bandSound(correct: Double): Words {
        val sound = if (correct > 0) FrequencyCharacter.boostCharacter(abs(correct)) else FrequencyCharacter.cutCharacter(abs(correct))
        return Words(sound.en.replaceFirstChar(Char::uppercase), sound.de.replaceFirstChar(Char::uppercase))
    }

    private fun why(exercise: Exercise, correct: Double, chosen: Double): Words? {
        val tooMuch = chosen > correct
        return when (exercise) {
            is BandIdExercise ->
                if (abs(chosen) == abs(correct)) {
                    Words(
                        "You found the right part, but the wrong direction. Boost means there is more of it, cut means there is less.",
                        "Du hast den richtigen Teil gefunden, aber die falsche Richtung. Angehoben heißt: mehr davon. Abgesenkt heißt: weniger.",
                    )
                } else {
                    FrequencyCharacter.confusionAdvice(abs(chosen), abs(correct))
                }

            is FeedbackNotchExercise ->
                FrequencyCharacter.confusionAdvice(chosen, correct) ?: Words(
                    "Very close, but not quite the whistling tone. Hum the tone first, then look for it with the slider.",
                    "Ganz nah, aber noch nicht der Pfeifton. Summ den Ton zuerst, dann such ihn mit dem Regler.",
                )

            is RoomModeExercise ->
                if (tooMuch) Words(
                    "Your answer was too high. Hum the note that booms, then look for something deeper.",
                    "Deine Antwort war zu hoch. Summ den Ton, der dröhnt, und such dann weiter unten.",
                ) else Words(
                    "Your answer was too low. Hum the note that booms, then look for something higher.",
                    "Deine Antwort war zu tief. Summ den Ton, der dröhnt, und such dann weiter oben.",
                )

            is LowpassIdExercise ->
                if (tooMuch) Words(
                    "You chose a higher number, but more was missing than you thought. Ask yourself how well you still understand the words.",
                    "Du hast eine höhere Zahl gewählt, aber es fehlte mehr, als du dachtest. Frag dich, wie gut du die Wörter noch verstehst.",
                ) else Words(
                    "You chose a lower number, but less was missing than you thought. Were the words really hard to understand, or was only the glitter gone?",
                    "Du hast eine niedrigere Zahl gewählt, aber es fehlte weniger, als du dachtest. Waren die Wörter wirklich schwer zu verstehen, oder fehlte nur das Glitzern?",
                )

            is HighpassIdExercise ->
                if (tooMuch) Words(
                    "You chose a higher number, but less was missing than you thought. Was the whole belly of the sound gone, or only the deepest boom?",
                    "Du hast eine höhere Zahl gewählt, aber es fehlte weniger, als du dachtest. War der ganze Bauch des Klangs weg oder nur das tiefste Wummern?",
                ) else Words(
                    "You chose a lower number, but more was missing than you thought. Do not only listen to the deepest boom, listen to the voices as well.",
                    "Du hast eine niedrigere Zahl gewählt, aber es fehlte mehr, als du dachtest. Hör nicht nur auf das tiefste Wummern, hör auch auf die Stimmen.",
                )

            is InterchannelLevelExercise -> when {
                (chosen > 0) != (correct > 0) -> Words(
                    "You chose the wrong side. Close your eyes, find the middle first, and then point at where the sound goes.",
                    "Du hast die falsche Seite gewählt. Mach die Augen zu, such erst die Mitte, und zeig dann, wohin der Klang geht.",
                )
                abs(chosen) > abs(correct) -> Words(
                    "The side was right, but the sound had not moved that far.",
                    "Die Seite stimmt, aber so weit war der Klang nicht gerückt.",
                )
                else -> Words(
                    "The side was right, but the sound had moved further. Follow the singer: how far from the middle?",
                    "Die Seite stimmt, aber der Klang war weiter gerückt. Folge der Stimme: Wie weit weg von der Mitte?",
                )
            }

            is InterchannelDelayExercise -> when {
                (chosen > 0) != (correct > 0) -> Words(
                    "You chose the wrong side. The sound goes to the side that is first. The other side is the late one.",
                    "Du hast die falsche Seite gewählt. Der Klang geht zu der Seite, die zuerst kommt. Die andere ist die späte.",
                )
                abs(chosen) > abs(correct) -> Words(
                    "The side was right, but it was less late than you thought. Could you really hear two hits?",
                    "Die Seite stimmt, aber sie war weniger spät, als du dachtest. Hast du wirklich zwei Schläge gehört?",
                )
                else -> Words(
                    "The side was right, but it was later than you thought. Listen for a second hit behind the first one.",
                    "Die Seite stimmt, aber sie war später, als du dachtest. Achte auf einen zweiten Schlag hinter dem ersten.",
                )
            }

            is StereoWidthExercise ->
                if (tooMuch) Words(
                    "It was narrower than you thought. Do not follow the singer, listen to the edges on the far left and right.",
                    "Es war schmaler, als du dachtest. Folge nicht der Stimme, hör auf die Ränder ganz links und rechts.",
                ) else Words(
                    "It was wider than you thought. Do not follow the singer, listen to the edges on the far left and right.",
                    "Es war breiter, als du dachtest. Folge nicht der Stimme, hör auf die Ränder ganz links und rechts.",
                )

            is DynamicsExercise ->
                if (tooMuch) Words(
                    "It was pressed less than you thought. Compare how far a hit sticks out in both versions. Louder or quieter does not matter.",
                    "Es war weniger gedrückt, als du dachtest. Vergleich, wie weit ein Schlag bei beiden herausragt. Lauter oder leiser spielt keine Rolle.",
                ) else Words(
                    "It was pressed more than you thought. Listen between the hits: how much do the quiet sounds come up there?",
                    "Es war stärker gedrückt, als du dachtest. Hör zwischen die Schläge: Wie sehr kommen dort die leisen Töne hoch?",
                )

            is BrightDullExercise -> Words(
                "It was the other way round. Pick one high sound, such as a cymbal or an \"s\", and follow only that one while you switch.",
                "Es war andersherum. Such dir einen hohen Klang, zum Beispiel ein Becken oder ein „s“, und folge nur ihm, während du umschaltest.",
            )

            is FullThinExercise -> Words(
                "It was the other way round. Pick a deep voice or the bass, and follow only that one while you switch.",
                "Es war andersherum. Such dir eine tiefe Stimme oder den Bass, und folge nur diesem Klang, während du umschaltest.",
            )

            is ColouredExercise ->
                if (tooMuch) Words(
                    "It was less than you thought. Listen to a whole line of the song and not only to one note.",
                    "Es war weniger, als du dachtest. Hör eine ganze Zeile des Lieds und nicht nur einen Ton.",
                ) else Words(
                    "It was more than you thought. Follow a melody and notice which notes suddenly get louder.",
                    "Es war mehr, als du dachtest. Folge einer Melodie und achte darauf, welche Töne plötzlich lauter werden.",
                )

            is ReverberantExercise ->
                if (tooMuch) Words(
                    "It was less than you thought. Listen to the gap after a hit: how fast does it get quiet?",
                    "Es war weniger, als du dachtest. Hör auf die Lücke nach einem Schlag: Wie schnell wird es still?",
                ) else Words(
                    "It was more than you thought. Listen to how a note ends and not to how it starts.",
                    "Es war mehr, als du dachtest. Hör darauf, wie ein Ton aufhört, und nicht, wie er anfängt.",
                )

            is NoisyExercise ->
                if (tooMuch) Words(
                    "The noise was louder than you thought. Remember: a small number means loud noise.",
                    "Das Rauschen war lauter, als du dachtest. Denk daran: Eine kleine Zahl heißt lautes Rauschen.",
                ) else Words(
                    "The noise was quieter than you thought. Wait for a gap and listen to what is left there.",
                    "Das Rauschen war leiser, als du dachtest. Warte auf eine Lücke und hör, was dort übrig bleibt.",
                )

            is HumExercise ->
                if (tooMuch) Words(
                    "The hum was louder than you thought. Remember: a small number means a loud hum.",
                    "Das Brummen war lauter, als du dachtest. Denk daran: Eine kleine Zahl heißt lautes Brummen.",
                ) else Words(
                    "The hum was quieter than you thought. A bass note that changes is not the hum. The hum always stays the same.",
                    "Das Brummen war leiser, als du dachtest. Ein Basston, der wechselt, ist kein Brummen. Das Brummen bleibt immer gleich.",
                )

            is StageWashExercise ->
                if (tooMuch) Words(
                    "It was fewer microphones than you thought. Listen to the starts of the words: were they still clear?",
                    "Es waren weniger Mikrofone, als du dachtest. Hör auf die Anfänge der Wörter: Waren sie noch klar?",
                ) else Words(
                    "It was more microphones than you thought. The more there are, the further away the voice sounds.",
                    "Es waren mehr Mikrofone, als du dachtest. Je mehr es sind, desto weiter weg klingt die Stimme.",
                )

            is DistortionExercise ->
                if (tooMuch) Words(
                    "It was less than you thought. A lively song can sound rough by itself, so always compare the two.",
                    "Es war weniger, als du dachtest. Ein lebhaftes Lied kann von selbst rau klingen. Vergleich darum immer beide.",
                ) else Words(
                    "It was more than you thought. Listen to the cymbals: do they still go \"tss\", or do they sound like sand?",
                    "Es war mehr, als du dachtest. Hör auf die Becken: Machen sie noch „tss“, oder klingen sie wie Sand?",
                )

            is LevelMatchExercise ->
                if ((correct > 0) != (chosen > 0)) Words(
                    "The direction was wrong. First decide only this: does it come closer or go away? The number comes after that.",
                    "Die Richtung war falsch. Entscheide erst nur: Kommt es näher, oder geht es weg? Danach kommt die Zahl.",
                ) else Words(
                    "The direction was right, only the number was not. Switch faster, then you hear the step better.",
                    "Die Richtung stimmt, nur die Zahl nicht. Schalte schneller um, dann hörst du den Schritt besser.",
                )

            is MixCheckExercise -> mixCheckWhy(MixFault.of(correct), MixFault.of(chosen))

            // Mix balance has faders and a report of its own.
            else -> null
        }
    }

    private fun mixCheckWhy(fault: MixFault, picked: MixFault): Words =
        if (picked.part == MixPart.REVERB || fault.part == MixPart.REVERB) Words(
            "Listen to the moment just after a word or a hit. If the sound hangs on there, it is the reverb. If it stops cleanly, it is one of the other parts.",
            "Hör auf den Moment gleich nach einem Wort oder Schlag. Klingt es dort weiter, ist es der Hall. Hört es sauber auf, ist es ein anderer Teil.",
        ) else Words(
            "You chose \"${picked.part.label.en}\". Next time, take one part at a time and follow only that one for a few seconds.",
            "Du hast „${picked.part.label.de}“ gewählt. Nimm dir beim nächsten Mal immer nur einen Teil vor und folge ihm ein paar Sekunden.",
        )
}

/** "6 dB", "0.75 dB": no digit that says nothing. */
internal fun decibels(value: Double): Words = Words.figure("${"%.2f".format(Locale.ROOT, value).trimEnd('0').trimEnd('.')} dB")

/** "1 octave", "1.7 octaves": the same words wherever a distance between frequencies is named. */
internal fun octavesInWords(octaves: Double): Words {
    val number = Words.figure("%.1f".format(Locale.ROOT, octaves).removeSuffix(".0"))
    return number + if (number.en == "1") Words(" octave", " Oktave") else Words(" octaves", " Oktaven")
}
