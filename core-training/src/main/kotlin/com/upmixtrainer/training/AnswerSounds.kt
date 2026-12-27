package com.upmixtrainer.training

import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Words
import com.upmixtrainer.language.joined
import kotlin.math.abs

/** What some answers of an exercise sound like: one row of the table in its help page. */
class AnswerSound(
    /** The answers as the listener sees them, e.g. "2:1 to 3:1". */
    val label: Words,
    /** Half a sentence without a full stop, starting with a capital letter. */
    val sound: Words,
    val covers: (Double) -> Boolean,
)

/**
 * What every answer of every exercise sounds like.
 *
 * The only place that says so: the help page shows all rows of an exercise, and
 * the hint after a wrong answer shows the one that was right. They are written
 * for somebody who has never done this, so with things everybody has heard.
 */
object AnswerSounds {

    fun of(exercise: Exercise): List<AnswerSound> = ALL[exercise.id].orEmpty()

    /** What [value] sounds like in [exercise]. */
    fun of(exercise: Exercise, value: Double): Words? = of(exercise).firstOrNull { it.covers(value) }?.sound

    private val ALL: Map<String, List<AnswerSound>> by lazy {
        mapOf(
            on(LowpassIdExercise()) {
                values(100.0, 250.0, "Only a deep boom is left, like a party in the flat next door", "Nur ein tiefes Wummern bleibt, wie eine Party in der Nachbarwohnung")
                values(315.0, 800.0, "Very muffled, like music under a thick blanket", "Sehr dumpf, wie Musik unter einer dicken Decke")
                values(1000.0, 2500.0, "Like music behind a closed door: you hear the singing, but the words are hard to understand", "Wie Musik hinter einer geschlossenen Tür: Du hörst den Gesang, aber die Wörter sind schwer zu verstehen")
                values(3150.0, 6300.0, "A bit dull: you understand the words, but every \"s\" and the cymbals are weak", "Etwas dumpf: Du verstehst die Wörter, aber jedes „s“ und die Becken sind schwach")
                values(8000.0, 12500.0, "Almost like the original, only the finest glitter of the cymbals is gone", "Fast wie das Original, nur das feinste Glitzern der Becken fehlt")
            },
            on(HighpassIdExercise()) {
                values(100.0, 160.0, "Only the very deep boom is gone, the bass drum is a little less fat", "Nur das ganz tiefe Wummern fehlt, die Basstrommel ist etwas weniger fett")
                values(200.0, 400.0, "The bass is thin, and the bass drum goes \"tock\" and not \"boom\"", "Der Bass ist dünn, und die Basstrommel macht „tock“ statt „bumm“")
                values(500.0, 1250.0, "Small and tinny, like music from a phone", "Klein und blechern, wie Musik aus dem Handy")
                values(1600.0, 5000.0, "Only thin hissing and ticking, like headphones lying on the table", "Nur noch dünnes Zischen und Ticken, wie Kopfhörer, die auf dem Tisch liegen")
            },
            on(BandIdExercise()) {
                for (band in FrequencyCharacter.bands) {
                    row(
                        band.range,
                        Words(
                            "Turned up: ${band.boosted.en}. Turned down: ${band.cut.en}",
                            "Lauter gemacht: ${band.boosted.de}. Leiser gemacht: ${band.cut.de}",
                        ),
                    ) { FrequencyCharacter.bandFor(abs(it)) === band }
                }
            },
            on(InterchannelLevelExercise()) {
                sides(6.0, 12.0, "Far to one side: the more dB, the closer the sound is to that speaker", "Weit auf einer Seite: Je mehr dB, desto näher ist der Klang an dieser Box")
                sides(2.0, 4.0, "Clearly beside the middle, but not at the speaker", "Deutlich neben der Mitte, aber nicht an der Box")
                sides(1.0, 1.5, "A small step away from the middle", "Ein kleiner Schritt weg von der Mitte")
                sides(0.1, 0.75, "Almost in the middle, it only leans a tiny bit", "Fast in der Mitte, es neigt sich nur ein winziges bisschen")
            },
            on(InterchannelDelayExercise()) {
                sides(100_000.0, 100_000.0, "A real echo: you hear every hit twice, \"tak - tak\"", "Ein richtiges Echo: Du hörst jeden Schlag zweimal, „tak - tak“")
                sides(30_000.0, 30_000.0, "Two hits right behind each other, \"t-tak\"", "Zwei Schläge ganz dicht hintereinander, „t-tak“")
                sides(3_000.0, 10_000.0, "No echo any more, but the sound may get a bit hollow, and it moves to the side that comes first", "Kein Echo mehr, aber der Klang wird vielleicht etwas hohl und rückt zu der Seite, die zuerst kommt")
                sides(100.0, 1_000.0, "No echo at all: the sound only leans to the side that comes first", "Gar kein Echo: Der Klang neigt sich nur zu der Seite, die zuerst kommt")
            },
            on(StereoWidthExercise()) {
                values(0.0, 0.0, "Everything sits on one single spot in the middle", "Alles sitzt auf einem einzigen Punkt in der Mitte")
                values(0.25, 0.6, "The musicians stand close together", "Die Musiker stehen dicht zusammen")
                values(0.7, 0.97, "Nearly like the original, only a little closer together", "Fast wie das Original, nur etwas enger zusammen")
                values(1.03, 1.2, "Nearly like the original, only a little further apart", "Fast wie das Original, nur etwas weiter auseinander")
                values(1.3, 2.0, "The musicians stand far apart, and the echo of the room spreads out", "Die Musiker stehen weit auseinander, und der Hall breitet sich aus")
            },
            on(DynamicsExercise()) {
                values(1.05, 1.25, "Almost nothing: the quiet sounds get only a tiny bit louder", "Fast nichts: Die leisen Töne werden nur ein winziges bisschen lauter")
                values(1.3, 1.8, "A little: right after a hit, the quiet sounds are slightly louder", "Ein bisschen: Gleich nach einem Schlag sind die leisen Töne etwas lauter")
                values(2.0, 3.0, "Clear: the hits stick out less, and the quiet sounds between them come up", "Deutlich: Die Schläge ragen weniger heraus, und die leisen Töne dazwischen kommen hoch")
                values(4.0, 8.0, "Strong: loud and quiet are nearly the same, and the music seems to breathe", "Stark: Laut und leise sind fast gleich, und die Musik scheint zu atmen")
                values(20.0, 20.0, "Squashed flat: hardly any hit sticks out", "Platt gedrückt: Kaum ein Schlag ragt noch heraus")
            },
            on(BrightDullExercise()) {
                upOrDown(
                    "Cymbals, breathing and every \"s\" come forward, as if you had taken off a woolly hat", "Becken, Atmen und jedes „s“ kommen nach vorn, als hättest du eine Wollmütze abgenommen",
                    "Cymbals and every \"s\" lose their shine, as if you had pulled a woolly hat over your ears", "Becken und jedes „s“ verlieren ihren Glanz, als hättest du eine Wollmütze über den Ohren",
                )
            },
            on(FullThinExercise()) {
                upOrDown(
                    "Bass and deep voices get warm and heavy, as if the singer came close to your ear", "Bass und tiefe Stimmen werden warm und kräftig, als käme der Sänger nah an dein Ohr",
                    "Everything gets smaller and lighter, a bit like music from a small radio", "Alles wird kleiner und leichter, ein bisschen wie Musik aus einem kleinen Radio",
                )
            },
            on(ColouredExercise()) {
                values(0.5, 1.5, "Very hard to hear: a long note gets a tiny bit louder or quieter when it changes its pitch", "Sehr schwer zu hören: Ein langer Ton wird ein winziges bisschen lauter oder leiser, wenn er seine Höhe ändert")
                values(1.75, 3.0, "Slightly hollow, and only on some notes", "Leicht hohl, aber nur bei manchen Tönen")
                values(3.5, 6.0, "Some notes are clearly louder than others, like singing in the bathroom", "Manche Töne sind deutlich lauter als andere, wie beim Singen im Badezimmer")
                values(8.0, 12.0, "Some notes jump out at you, like speaking through a tube", "Einzelne Töne springen dich an, wie wenn jemand durch ein Rohr spricht")
            },
            on(ReverberantExercise()) {
                values(2.0, 4.5, "Almost dry: only in the breaks a tiny bit of sound is left", "Fast trocken: Nur in den Pausen bleibt ein winziger Rest Klang")
                values(5.0, 8.0, "Like a living room: each note ends a little softer", "Wie im Wohnzimmer: Jeder Ton hört etwas weicher auf")
                values(10.0, 16.0, "Like a big empty room: you hear the notes fade away", "Wie in einem großen leeren Raum: Du hörst die Töne ausklingen")
                values(18.0, 30.0, "Like a church or a stairwell: each note goes on after it has stopped", "Wie in einer Kirche oder im Treppenhaus: Jeder Ton klingt weiter, wenn er schon vorbei ist")
            },
            on(NoisyExercise()) {
                values(18.0, 21.0, "A clear hiss all the time, like a shower in the next room", "Ein klares Rauschen, die ganze Zeit, wie eine Dusche im Nebenzimmer")
                values(24.0, 28.0, "A soft hiss, easy to hear as soon as the music gets quiet", "Ein leises Rauschen, gut zu hören, sobald die Musik leise wird")
                values(30.0, 36.0, "A very soft hiss that you only hear in the breaks", "Ein sehr leises Rauschen, das du nur in den Pausen hörst")
            },
            on(HumExercise()) {
                values(9.0, 12.0, "A clear deep \"mmmm\" all the time, like an old fridge right beside you", "Ein klares tiefes „mmmm“, die ganze Zeit, wie ein alter Kühlschrank direkt neben dir")
                values(14.0, 18.0, "A soft \"mmmm\", easy to hear as soon as the music gets quiet", "Ein leises „mmmm“, gut zu hören, sobald die Musik leise wird")
                values(19.0, 24.0, "A very soft \"mmmm\" that you only hear in the breaks", "Ein sehr leises „mmmm“, das du nur in den Pausen hörst")
            },
            on(FeedbackNotchExercise()) {
                values(63.0, 200.0, "A deep \"mmm\", like blowing across a big bottle", "Ein tiefes „mmm“, wie wenn du über eine große Flasche bläst")
                values(250.0, 800.0, "A \"hooo\", like an owl", "Ein „huuu“, wie eine Eule")
                values(1000.0, 3150.0, "A whistle, like somebody whistling with their lips", "Ein Pfeifen, wie wenn jemand mit dem Mund pfeift")
                values(4000.0, 16000.0, "A thin squeal, like squeaking brakes", "Ein dünnes Quietschen, wie quietschende Bremsen")
            },
            on(RoomModeExercise()) {
                values(80.0, 112.0, "A very deep boom that you nearly feel in your belly", "Ein ganz tiefes Wummern, das du fast im Bauch spürst")
                values(125.0, 180.0, "A deep hum, about as low as a man's speaking voice", "Ein tiefes Brummen, etwa so tief wie die Stimme eines Mannes beim Sprechen")
                values(200.0, 315.0, "A hum that is higher, about like a woman's or a child's speaking voice", "Ein höheres Brummen, etwa wie die Stimme einer Frau oder eines Kindes beim Sprechen")
            },
            on(StageWashExercise()) {
                values(2.0, 2.0, "The voice is a little hollow, like speaking into a cardboard tube", "Die Stimme ist ein wenig hohl, wie durch eine Papprolle gesprochen")
                values(3.0, 5.0, "Hollow and further away, the starts of the words get blurry", "Hohl und weiter weg, die Anfänge der Wörter verschwimmen")
                values(8.0, 8.0, "Far away and washed out, as if the person spoke from the back of a hall", "Weit weg und verwaschen, als käme die Stimme von ganz hinten aus einer Halle")
            },
            on(DistortionExercise()) {
                values(2.0, 3.0, "Only the loudest hits are a bit hard", "Nur die lautesten Schläge sind etwas hart")
                values(3.5, 5.5, "The drums get flat and a bit scratchy", "Das Schlagzeug wird platt und etwas kratzig")
                values(6.0, 8.0, "Everything loud is scratchy, and cymbals sound like sand", "Alles Laute kratzt, und Becken klingen wie Sand")
                values(10.0, 12.0, "It crackles and rattles, like a small speaker turned up far too loud", "Es knistert und scheppert, wie eine kleine Box, die viel zu laut aufgedreht ist")
            },
            on(LevelMatchExercise()) {
                sides(3.0, 6.0, "Easy to hear: clearly louder or clearly quieter", "Leicht zu hören: deutlich lauter oder deutlich leiser")
                sides(1.0, 2.0, "A small step: you may have to switch a few times to be sure", "Ein kleiner Schritt: Vielleicht musst du ein paarmal umschalten, bis du sicher bist")
                sides(0.3, 0.75, "A tiny step: you notice it only if you switch quickly", "Ein winziger Schritt: Du merkst ihn nur, wenn du schnell umschaltest")
            },
            on(MixCheckExercise()) {
                for (part in MixPart.values()) for (tooMuch in listOf(true, false)) {
                    val fault = MixFault(part, tooMuch)
                    row(fault.label, soundOf(fault)) { it == fault.code }
                }
            },
        )
    }

    private fun soundOf(fault: MixFault): Words = when (fault.part to fault.tooMuch) {
        MixPart.VOCALS to true -> Words("The singer stands right in front of you, and the band is small behind them", "Die Stimme steht direkt vor dir, und die Band ist klein dahinter")
        MixPart.VOCALS to false -> Words("You have to try hard to understand the words", "Du musst dich anstrengen, um die Wörter zu verstehen")
        MixPart.INSTRUMENTS to true -> Words("Guitar and bass push the singer and the drums away", "Gitarre und Bass drängen Gesang und Schlagzeug weg")
        MixPart.INSTRUMENTS to false -> Words("Singer and drums are nearly alone, and something is missing in between", "Gesang und Schlagzeug sind fast allein, dazwischen fehlt etwas")
        MixPart.DRUMS to true -> Words("Every hit pokes you, and you forget to listen to the singer", "Jeder Schlag piekst dich, und du vergisst, auf den Gesang zu hören")
        MixPart.DRUMS to false -> Words("The beat is there, but it does not make you want to move", "Der Takt ist da, aber er reißt dich nicht mit")
        MixPart.REVERB to true -> Words("Everything is far away, and the ends of the words blur, like in a church", "Alles ist weit weg, und die Enden der Wörter verschwimmen, wie in einer Kirche")
        else -> Words("Everything is very close and bare, and every note stops at once", "Alles ist ganz nah und nackt, und jeder Ton hört sofort auf")
    }

    private fun on(exercise: Exercise, rows: Rows.() -> Unit): Pair<String, List<AnswerSound>> =
        exercise.id to Rows(exercise).apply(rows).all

    private class Rows(private val exercise: Exercise) {
        val all = mutableListOf<AnswerSound>()

        fun row(label: Words, sound: Words, covers: (Double) -> Boolean) {
            all += AnswerSound(label, sound, covers)
        }

        fun values(from: Double, to: Double, en: String, de: String) =
            row(range(exercise.formatValue(from), exercise.formatValue(to)), Words(en, de)) { it in from..to }

        /** Answers that come in pairs, one for each side. */
        fun sides(from: Double, to: Double, en: String, de: String) {
            // "L +3 dB" stands for both sides, so only what follows the side is shown.
            fun amount(value: Double) = exercise.formatValue(value).let { Words(withoutSide(it.en), withoutSide(it.de)) }
            row(range(amount(from), amount(to)), Words(en, de)) { abs(it) in from..to }
        }

        fun upOrDown(upEn: String, upDe: String, downEn: String, downDe: String) {
            row(exercise.formatValue(1.0), Words(upEn, upDe)) { it > 0 }
            row(exercise.formatValue(-1.0), Words(downEn, downDe)) { it < 0 }
        }

        private fun withoutSide(label: String) =
            label.replace(Regex("^[LR] (lags )?|^[+\u2212]| später$"), "").removePrefix("+")

        private fun range(from: Words, to: Words): Words =
            if (from == to) from else listOf(from, to).joined(" \u2013 ")
    }
}

/**
 * What each part of the spectrum sounds like.
 *
 * Somebody who has been told that a cut around 300 Hz sounds hollow has
 * something to listen for; being told the wrong number teaches nothing.
 */
object FrequencyCharacter {

    class Band internal constructor(
        val lowerHz: Double,
        val upperHz: Double,
        /** "the low middle" */
        val name: Words,
        val boosted: Words,
        val cut: Words,
        /** Where everybody has heard it. */
        val livesIn: Words,
    ) {
        /** "80 Hz – 160 Hz" */
        val range: Words get() = listOf(ThirdOctave.format(lowerHz), ThirdOctave.format(upperHz)).joined(" \u2013 ")
    }

    val bands: List<Band> = listOf(
        Band(20.0, 40.0, Words("lowest bass", "tiefster Bass"),
            Words("a rumble that you feel more than you hear", "ein Grollen, das du eher spürst als hörst"),
            Words("most speakers do not play it anyway, so hardly anything is missing", "die meisten Boxen spielen es gar nicht, darum fehlt kaum etwas"),
            Words("a truck driving past", "ein vorbeifahrender Lastwagen")),
        Band(40.0, 80.0, Words("deep bass", "tiefer Bass"),
            Words("a strong boom", "ein kräftiges Wummern"),
            Words("thin, the power is gone", "dünn, die Kraft ist weg"),
            Words("bass drum, bass guitar", "Basstrommel, Bassgitarre")),
        Band(80.0, 160.0, Words("bass", "Bass"),
            Words("fat and boomy", "fett und wummernd"),
            Words("thin, as if the floor were missing", "dünn, als würde der Boden fehlen"),
            Words("bass guitar, big drums", "Bassgitarre, große Trommeln")),
        // 160 Hz to 500 Hz is the classic muddy, boxy and hollow region.
        Band(160.0, 250.0, Words("upper bass", "oberer Bass"),
            Words("thick and muddy", "dick und matschig"),
            Words("clean, but a bit cold", "sauber, aber etwas kalt"),
            Words("deep voices, the body of a guitar", "tiefe Stimmen, der Bauch einer Gitarre")),
        Band(250.0, 500.0, Words("low middle", "untere Mitten"),
            Words("boxy, like out of a cardboard box", "kastig, wie aus einem Pappkarton"),
            Words("hollow, as if somebody had scooped out the inside", "hohl, als hätte jemand das Innere herausgelöffelt"),
            Words("snare drum, piano, voices", "Snare-Trommel, Klavier, Stimmen")),
        Band(500.0, 1000.0, Words("middle", "Mitten"),
            Words("like calling through cupped hands", "wie durch die hohlen Hände gerufen"),
            Words("further away", "weiter weg"),
            Words("voices, guitar", "Stimmen, Gitarre")),
        Band(1000.0, 2000.0, Words("high middle", "obere Mitten"),
            Words("like somebody talking through their nose, or on the telephone", "näselnd, wie am Telefon"),
            Words("unclear, the words are harder to understand", "undeutlich, die Wörter sind schwerer zu verstehen"),
            Words("the words of a song", "die Wörter in einem Lied")),
        Band(2000.0, 4000.0, Words("low treble", "untere Höhen"),
            Words("hard and close, the singer jumps forward", "hart und nah, die Stimme springt nach vorn"),
            Words("dull, the singer steps back", "dumpf, die Stimme tritt zurück"),
            Words("a crying baby, the start of a drum hit", "ein weinendes Baby, der Anfang eines Trommelschlags")),
        Band(4000.0, 8000.0, Words("treble", "Höhen"),
            Words("sharp, every \"s\" and \"t\" stings", "scharf, jedes „s“ und „t“ sticht"),
            Words("soft, every \"s\" is gentle", "weich, jedes „s“ ist sanft"),
            Words("\"s\" and \"t\", the crack of a snare drum", "„s“ und „t“, das Knallen einer Snare-Trommel")),
        Band(8000.0, 12500.0, Words("high treble", "hohe Höhen"),
            Words("hissing and very sharp", "zischend und sehr scharf"),
            Words("dark, the cymbals lose their shine", "dunkel, die Becken verlieren ihren Glanz"),
            Words("cymbals, breathing", "Becken, Atmen")),
        Band(12500.0, 20000.0, Words("top treble", "höchste Höhen"),
            Words("light and airy, like fine glitter", "leicht und luftig, wie feiner Glitzer"),
            Words("closed, the glitter is gone", "geschlossen, der Glitzer ist weg"),
            Words("the finest shimmer of cymbals", "der feinste Schimmer der Becken")),
    )

    fun bandFor(frequencyHz: Double): Band = bands.firstOrNull { frequencyHz <= it.upperHz } ?: bands.last()

    /** "treble", "low middle". */
    fun regionName(frequencyHz: Double): Words = bandFor(frequencyHz).name

    /** What a boost at [frequencyHz] sounds like. */
    fun boostCharacter(frequencyHz: Double): Words = bandFor(frequencyHz).boosted

    /** What a cut at [frequencyHz] sounds like. */
    fun cutCharacter(frequencyHz: Double): Words = bandFor(frequencyHz).cut

    /** What to do after choosing [chosenHz] when it was [correctHz]. Distances are in octaves because the ear hears them so. */
    fun confusionAdvice(chosenHz: Double, correctHz: Double): Words? {
        if (chosenHz <= 0.0 || correctHz <= 0.0) return null
        val octaves = ThirdOctave.stepsBetween(chosenHz, correctHz) / 3.0
        if (abs(octaves) < 0.15) return null

        val far = octavesInWords(abs(octaves))
        return if (octaves > 0) {
            Words("Your answer was ${far.en} too low. Next time, listen for something higher.", "Deine Antwort war ${far.de} zu tief. Such beim nächsten Mal weiter oben.")
        } else {
            Words("Your answer was ${far.en} too high. Next time, listen for something deeper.", "Deine Antwort war ${far.de} zu hoch. Such beim nächsten Mal weiter unten.")
        }
    }
}
