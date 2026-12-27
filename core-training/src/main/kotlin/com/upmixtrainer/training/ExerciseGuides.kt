package com.upmixtrainer.training

import com.upmixtrainer.language.Words

/**
 * The help page of one exercise, as it opens under "What should I listen for?".
 *
 * Everything but [experts] is written for a ten-year-old who has never heard of
 * mixing: short sentences, things everybody knows, and no word of the trade
 * without its meaning. `ExerciseGuideTest` measures that. The names of the two
 * buttons are written {A} and {B}, and come from the exercise; {C} and {Y} are the
 * two that play the right answer and the listener's own afterwards.
 */
internal class ExerciseGuide(
    val categoryId: String,
    /** What happens to the sound, told with something from everyday life. */
    val about: List<Words>,
    /** What button {A} plays, after its name. */
    val a: Words,
    /** What button {B} plays, after its name. */
    val b: Words,
    val steps: List<Words>,
    /** Something to know before reading the table of answers, or nothing. */
    val aboutAnswers: Words = Words.NONE,
    val mistake: Words,
    val improve: List<Words>,
    /** For those who mix. Here the words of the trade are welcome. */
    val experts: List<Words>,
)

private fun w(en: String, de: String) = Words(en, de)

/** Said in the chapters of the manual as well. */
internal val CHANNELS_FIRST = w("Do the channel check in Preferences first.", "Mach zuerst die Kanalprüfung in den Einstellungen.")

internal val HERTZ = w(
    "Hz is short for hertz and says how high or deep a tone is. A small number is deep, a big number is high. 1 kHz is 1000 Hz.",
    "Hz heißt Hertz und sagt, wie hoch oder tief ein Ton ist. Kleine Zahl: tief. Große Zahl: hoch. 1 kHz sind 1000 Hz.",
)

internal val EXERCISE_GUIDES = listOf(
    ExerciseGuide(
        "cat01-lowpass",
        about = listOf(
            w(
                "Imagine a sieve for sound. The deep tones fall through, the high tones get stuck. That sieve is called a low-pass filter.",
                "Stell dir ein Sieb für Töne vor. Die tiefen Töne fallen durch, die hohen bleiben hängen. So ein Sieb heißt Tiefpass.",
            ),
            w(
                "You know this sound from home: music in the next room with the door closed. Your job is to say where the sieve starts to hold tones back.",
                "Das kennst du von zu Hause: Musik im Nebenzimmer, und die Tür ist zu. Du sollst sagen, ab wo das Sieb die Töne festhält.",
            ),
        ),
        a = w("The song as it is.", "Das Lied, wie es ist."),
        b = w("The same song without its high tones.", "Dasselbe Lied ohne seine hohen Töne."),
        steps = listOf(
            w("Press {A} and find the highest sounds: the \"tss\" of the cymbals and every \"s\" of the singer.", "Drück auf {A} und such die höchsten Töne: das „tss“ der Becken und jedes „s“ beim Gesang."),
            w("Press {B}. Are they still there, weaker, or gone?", "Drück auf {B}. Sind sie noch da, schwächer oder weg?"),
            w("Only the glitter is gone? Then take a big number.", "Nur das Glitzern fehlt? Dann nimm eine große Zahl."),
            w("Are the words hard to understand? Then take a number around 1 or 2 kHz.", "Sind die Wörter schwer zu verstehen? Dann nimm eine Zahl um 1 oder 2 kHz."),
            w("Only a dull boom is left? Then take a small number.", "Nur noch ein dumpfes Wummern? Dann nimm eine kleine Zahl."),
        ),
        aboutAnswers = HERTZ,
        mistake = w(
            "Many people take a number that is too big. The missing glitter is easy to notice, so they stop there. Always ask as well: can I still understand the words?",
            "Viele nehmen eine zu große Zahl. Das fehlende Glitzern merkt man sofort, und dann hören sie auf. Frag dich immer auch: Verstehe ich die Wörter noch?",
        ),
        improve = listOf(
            w("Hold a cushion in front of a speaker while music plays. The high tones disappear first.", "Halte ein Kissen vor eine Box, während Musik läuft. Die hohen Töne verschwinden zuerst."),
            w("Stay on level 1 until you hear the three answers at once. They are very far apart.", "Bleib auf Stufe 1, bis du die drei Antworten sofort erkennst. Sie liegen sehr weit auseinander."),
            w("After each answer, switch between {C} and {Y} and listen to how they differ.", "Schalte nach jeder Antwort zwischen {C} und {Y} um und hör auf den Unterschied."),
        ),
        experts = listOf(
            w(
                "The answer is the cutoff of a low-pass. The slope falls from 48 to 12 dB per octave with the levels, so the edge gets softer. Lost sparkle and lost speech clarity are two different things: the second means that the presence region is gone too.",
                "Gesucht ist die Grenzfrequenz eines Tiefpasses. Die Flankensteilheit sinkt mit den Stufen von 48 auf 12 dB pro Oktave, die Kante wird also weicher. Fehlender Glanz und fehlende Sprachverständlichkeit sind zweierlei: Beim zweiten ist auch der Präsenzbereich weg.",
            ),
        ),
    ),
    ExerciseGuide(
        "cat02-highpass",
        about = listOf(
            w(
                "Imagine a sieve for sound that works the other way round. The high tones fall through, the deep tones get stuck. That sieve is called a high-pass filter.",
                "Stell dir ein Sieb für Töne vor, das andersherum arbeitet. Die hohen Töne fallen durch, die tiefen bleiben hängen. So ein Sieb heißt Hochpass.",
            ),
            w(
                "You know this sound from music on a phone: you hear the song, but the deep boom is missing. Your job is to say how much is missing from below.",
                "Das kennst du von Musik aus dem Handy: Du hörst das Lied, aber das tiefe Wummern fehlt. Du sollst sagen, wie viel von unten fehlt.",
            ),
        ),
        a = w("The song as it is.", "Das Lied, wie es ist."),
        b = w("The same song without its deep tones.", "Dasselbe Lied ohne seine tiefen Töne."),
        steps = listOf(
            w("Press {A} and find the deepest sounds: the bass drum and the bass guitar.", "Drück auf {A} und such die tiefsten Töne: die Basstrommel und die Bassgitarre."),
            w("Press {B}. Does the drum still go \"boom\", or only \"tock\"?", "Drück auf {B}. Macht die Trommel noch „bumm“ oder nur noch „tock“?"),
            w("It is only a bit less fat? Then take a small number.", "Sie ist nur etwas weniger fett? Dann nimm eine kleine Zahl."),
            w("It sounds like a phone? Then take a number around 1 kHz.", "Es klingt wie aus dem Handy? Dann nimm eine Zahl um 1 kHz."),
            w("Only thin hissing is left? Then take a big number.", "Nur noch dünnes Zischen? Dann nimm eine große Zahl."),
        ),
        aboutAnswers = HERTZ,
        mistake = w(
            "Many people take a number that is too small. Small speakers hardly play the deepest tones, so it seems that less is missing than really is.",
            "Viele nehmen eine zu kleine Zahl. Kleine Boxen spielen die tiefsten Töne kaum. Darum scheint weniger zu fehlen, als wirklich fehlt.",
        ),
        improve = listOf(
            w("Play the same song on a phone and on a big speaker. The difference is what this exercise is about.", "Spiel dasselbe Lied auf dem Handy und auf einer großen Box. Genau um diesen Unterschied geht es hier."),
            w("Use headphones or speakers that play deep tones well.", "Nimm Kopfhörer oder Boxen, die tiefe Töne gut spielen."),
            w("Use songs with a bass drum. Where there are no deep tones, none can go missing.", "Nimm Lieder mit Basstrommel. Wo keine tiefen Töne sind, können auch keine fehlen."),
        ),
        experts = listOf(
            w(
                "The answer is the cutoff of a high-pass, from 100 Hz up, because small speakers hardly play what lies below. The slope falls from 48 to 12 dB per octave with the levels. If the kick has lost its thump but keeps the click, the cutoff is at 200 Hz or above.",
                "Gesucht ist die Grenzfrequenz eines Hochpasses ab 100 Hz, weil kleine Lautsprecher darunter kaum etwas wiedergeben. Die Flankensteilheit sinkt mit den Stufen von 48 auf 12 dB pro Oktave. Hat die Kick keinen Druck mehr, aber noch ihren Klick, liegt die Grenze bei 200 Hz oder darüber.",
            ),
        ),
    ),
    ExerciseGuide(
        "cat03-band-id",
        about = listOf(
            w(
                "Imagine a row of volume knobs. One is for the deep tones, one for the middle, one for the high tones, and so on. That row is called an equaliser, or EQ.",
                "Stell dir eine Reihe von Lautstärkereglern vor. Einer ist für die tiefen Töne, einer für die mittleren, einer für die hohen und so weiter. So eine Reihe heißt Equalizer, kurz EQ.",
            ),
            w(
                "Here somebody has turned one of those knobs. Your job is to find out which one, and whether it was turned up or down.",
                "Hier hat jemand an einem dieser Regler gedreht. Du sollst herausfinden, an welchem, und ob lauter oder leiser.",
            ),
        ),
        a = w("The song as it is. No knob has been touched.", "Das Lied, wie es ist. Kein Regler wurde angefasst."),
        b = w("The same song with one knob turned up or down.", "Dasselbe Lied, aber ein Regler steht lauter oder leiser."),
        steps = listOf(
            w("Switch between {A} and {B} a few times, quickly.", "Schalte ein paarmal schnell zwischen {A} und {B} um."),
            w("Which instrument changes most? Bass and drums are deep, voices and guitars are in the middle, cymbals are high.", "Welches Instrument ändert sich am meisten? Bass und Trommeln sind tief, Stimmen und Gitarren in der Mitte, Becken hoch."),
            w("Does it come closer? Then the knob went up. That answer is called \"boost\".", "Kommt es näher? Dann wurde lauter gedreht. Die Antwort heißt „lauter“."),
            w("Does it go further away? Then the knob went down. That answer is called \"cut\".", "Geht es weiter weg? Dann wurde leiser gedreht. Die Antwort heißt „leiser“."),
            w("Find a word for the sound, such as boomy, boxy or sharp. Look for that word in the table below.", "Such ein Wort für den Klang, zum Beispiel wummernd, kastig oder scharf. Schau in der Tabelle unten nach diesem Wort."),
        ),
        aboutAnswers = HERTZ,
        mistake = w(
            "Many people find the right knob but the wrong direction. Do not only ask what is different. Ask: in which of the two is there more of it?",
            "Viele finden den richtigen Regler, aber die falsche Richtung. Frag nicht nur, was anders ist. Frag: Bei welchem von beiden ist mehr davon da?",
        ),
        improve = listOf(
            w("Stay on levels 1 and 2 until you know both answers at once. There are only two knobs, one deep and one high.", "Bleib auf Stufe 1 und 2, bis du beide Antworten sofort erkennst. Dort gibt es nur zwei Regler, einen tiefen und einen hohen."),
            w("Say your word out loud before you look at the answers. Then your ears decide and not the list.", "Sag dein Wort laut, bevor du auf die Antworten schaust. Dann entscheiden deine Ohren und nicht die Liste."),
            w("Turning down is harder to hear than turning up. That is normal.", "Leiser gedreht hört man schwerer als lauter gedreht. Das ist normal."),
        ),
        experts = listOf(
            w(
                "The filter is a bell with a Q of 1.4, about one octave wide. The gain falls from 6 to 3 dB with the levels, and the bands move together to a third of an octave. This is the core skill of equalising, and the most useful one to drill.",
                "Der Filter ist eine Glocke mit Güte 1,4, etwa eine Oktave breit. Die Verstärkung sinkt mit den Stufen von 6 auf 3 dB, und die Bänder rücken bis auf eine Terz zusammen. Das ist die Grundfertigkeit beim Entzerren und lohnt das Üben am meisten.",
            ),
        ),
    ),
    ExerciseGuide(
        "cat06-interchannel-level",
        about = listOf(
            w(
                "Imagine a singer who stands right in front of you. Now they take a step to the left or to the right.",
                "Stell dir vor, jemand steht genau vor dir und singt. Jetzt geht die Person einen Schritt nach links oder nach rechts.",
            ),
            w(
                "Speakers can play that trick: they make one side a bit louder, and the sound seems to move there. Your job is to say which way it moved, and how far.",
                "Diesen Trick können Boxen auch: Sie spielen eine Seite etwas lauter, und der Klang scheint dorthin zu wandern. Du sollst sagen, wohin er gewandert ist und wie weit.",
            ),
        ),
        a = w("The sound sits in the middle.", "Der Klang sitzt in der Mitte."),
        b = w("The sound has moved to one side.", "Der Klang ist zu einer Seite gerückt."),
        steps = listOf(
            w("Sit in the middle between your speakers, or put on headphones the right way round. L is left, R is right.", "Setz dich in die Mitte zwischen die Boxen, oder setz Kopfhörer richtig herum auf. L ist links, R ist rechts."),
            w("Press {A} and find one thing in the middle. The singer is best.", "Drück auf {A} und such dir etwas, das in der Mitte ist. Am besten die Stimme."),
            w("Close your eyes and point at it with your finger.", "Mach die Augen zu und zeig mit dem Finger darauf."),
            w("Press {B}. Where does your finger have to go now?", "Drück auf {B}. Wohin muss dein Finger jetzt?"),
            w("Far to the side: take a big number. Only a little: take a small number.", "Weit zur Seite: große Zahl. Nur ein bisschen: kleine Zahl."),
        ),
        aboutAnswers = w(
            "\"L +3 dB\" means: the left side is 3 dB louder. dB is short for decibel and says how much louder something is.",
            "„L +3 dB“ heißt: Die linke Seite ist 3 dB lauter. dB heißt Dezibel und sagt, wie viel lauter etwas ist.",
        ),
        mistake = w(
            "Many people think the sound moved further than it did. The whole song does not move away. Only the middle shifts a little.",
            "Viele denken, der Klang ist weiter gewandert, als er wirklich ist. Nicht das ganze Lied wandert. Nur die Mitte rückt ein Stück.",
        ),
        improve = listOf(
            CHANNELS_FIRST + w(" If left and right are mixed up or mixed together, nobody can solve this exercise.", " Sind links und rechts vertauscht oder vermischt, kann niemand diese Übung lösen."),
            w("Do not turn your head while you compare.", "Dreh den Kopf nicht, während du vergleichst."),
            w("First decide only: left or right? Then think about the number.", "Entscheide erst nur: links oder rechts? Dann denk über die Zahl nach."),
        ),
        experts = listOf(
            w(
                "This is the level difference between the channels, as a pan pot makes it. It moves the phantom centre. A tenth of a decibel is close to the smallest shift anybody hears, so the last level only asks whether anything moved.",
                "Das ist der Pegelunterschied zwischen den Kanälen, wie ihn ein Panoramaregler macht. Er verschiebt die Phantommitte. Ein Zehntel Dezibel liegt nahe an der Hörschwelle, darum fragt die letzte Stufe nur, ob sich überhaupt etwas bewegt hat.",
            ),
        ),
    ),
    ExerciseGuide(
        "cat07-interchannel-delay",
        about = listOf(
            w(
                "Imagine two friends who clap for you, one on the left and one on the right. One of them is a tiny bit too late.",
                "Stell dir zwei Freunde vor, die für dich klatschen, einer links und einer rechts. Einer von beiden ist ein winziges bisschen zu spät.",
            ),
            w(
                "If the friend is very late, you hear two claps. If they are only a tiny bit late, you hear one clap, but it seems to come from the side that was first. Your job is to say which side is late, and by how much.",
                "Ist er sehr spät, hörst du zwei Klatscher. Ist er nur ganz wenig zu spät, hörst du einen, und der scheint von der Seite zu kommen, die zuerst war. Du sollst sagen, welche Seite zu spät ist und um wie viel.",
            ),
        ),
        a = w("Left and right play at the same time.", "Links und rechts spielen gleichzeitig."),
        b = w("One side plays a little later.", "Eine Seite spielt etwas später."),
        steps = listOf(
            w("Press {B} and listen to a short sound, such as a drum. Do you hear it twice?", "Drück auf {B} und hör auf einen kurzen Klang, zum Beispiel eine Trommel. Hörst du ihn doppelt?"),
            w("Twice means an echo. Take a big number. The side of the second hit is the late one.", "Doppelt heißt Echo. Nimm eine große Zahl. Die Seite mit dem zweiten Schlag ist die späte."),
            w("No echo? Then find out where the sound is now. Switch between {A} and {B}.", "Kein Echo? Dann finde heraus, wo der Klang jetzt ist. Schalte zwischen {A} und {B} um."),
            w("Now comes the trick: the sound goes to the side that is first. If it moves to the left, the right side is late.", "Jetzt kommt der Trick: Der Klang geht zu der Seite, die zuerst kommt. Rückt er nach links, ist rechts zu spät."),
        ),
        aboutAnswers = w(
            "\"R lags 10 ms\" means: the right side comes 10 ms later. 1000 ms are one second. 1000 \u00b5s are one ms, so \u00b5s are really tiny.",
            "„R 10 ms später“ heißt: Die rechte Seite kommt 10 ms später. 1000 ms sind eine Sekunde. 1000 \u00b5s sind eine ms, \u00b5s sind also winzig.",
        ),
        mistake = w(
            "Many people wait for an echo where there is none, and think that nothing happens. If you hear no echo, listen for the place of the sound.",
            "Viele warten auf ein Echo, wo keins ist, und denken, es passiert nichts. Hörst du kein Echo, dann achte auf den Ort, von dem der Klang kommt.",
        ),
        improve = listOf(
            w("Clap your hands in front of a big wall, some twenty steps away. The clap that comes back is an echo.", "Klatsch vor einer großen Wand, etwa zwanzig Schritte entfernt. Das Klatschen, das zurückkommt, ist ein Echo."),
            w("Learn three things one after the other: the echo, the hollow sound without an echo, and the sound that only leans to one side.", "Lern drei Dinge nacheinander: das Echo, den hohlen Klang ohne Echo und den Klang, der sich nur zu einer Seite neigt."),
            w("The middle numbers, from 1 to 10 ms, are the hardest. Do not give up there.", "Die mittleren Zahlen von 1 bis 10 ms sind am schwersten. Gib dort nicht auf."),
        ),
        experts = listOf(
            w(
                "Three regions share one control. Above roughly 30 ms the delay is a separate repeat. Between about 1 and 30 ms it is fused with the original, and the cues are comb filtering and the precedence (Haas) effect. Below 1 ms it is pure localisation. That is why the ladder gets hardest in the middle, and why the two shortest delays are asked only as \"which one has it\".",
                "Drei Bereiche teilen sich einen Regler. Über etwa 30 ms ist die Verzögerung eine eigene Wiederholung. Zwischen etwa 1 und 30 ms verschmilzt sie mit dem Original, und man hört Kammfilter und den Präzedenzeffekt (Haas-Effekt). Unter 1 ms geht es nur noch um die Ortung. Darum ist die Leiter in der Mitte am schwersten, und bei den zwei kürzesten Zeiten wird nur gefragt, welches von beiden verzögert ist.",
            ),
        ),
    ),
    ExerciseGuide(
        "cat08-width",
        about = listOf(
            w(
                "Imagine a band on a stage. Sometimes the musicians stand close together, all on one spot. Sometimes they spread out over the whole stage.",
                "Stell dir eine Band auf einer Bühne vor. Mal stehen alle dicht zusammen auf einem Fleck. Mal verteilen sie sich über die ganze Bühne.",
            ),
            w(
                "Music from two speakers can be narrow or wide in the same way. Your job is to say how wide the stage is now.",
                "Musik aus zwei Boxen kann genauso schmal oder breit sein. Du sollst sagen, wie breit die Bühne jetzt ist.",
            ),
        ),
        a = w("The song as it is.", "Das Lied, wie es ist."),
        b = w("The same song, but the stage is narrower or wider.", "Dasselbe Lied, aber die Bühne ist schmaler oder breiter."),
        steps = listOf(
            w("Do not listen to the singer. The singer stays in the middle.", "Hör nicht auf die Stimme. Sie bleibt in der Mitte."),
            w("Press {A} and find something at the edge, such as a guitar on the far left or the echo of the room.", "Drück auf {A} und such etwas am Rand, zum Beispiel eine Gitarre ganz links oder den Hall."),
            w("Press {B}. Did it move towards the middle? Then the answer is \"Narrow\".", "Drück auf {B}. Ist es zur Mitte gerückt? Dann heißt die Antwort „Schmal“."),
            w("Did it move further out? Then the answer is \"Wide\".", "Ist es weiter nach außen gerückt? Dann heißt die Antwort „Breit“."),
            w("Is everything on one spot? Then the answer is \"Mono\".", "Sitzt alles auf einem Punkt? Dann heißt die Antwort „Mono“."),
        ),
        aboutAnswers = w(
            "100 % is the song as it is. 50 % is half as wide, 200 % is twice as wide.",
            "100 % ist das Lied, wie es ist. 50 % ist halb so breit, 200 % ist doppelt so breit.",
        ),
        mistake = w(
            "Many people listen to the singer, because the singer is the loudest. But the singer hardly moves. Listen to the edges.",
            "Viele hören auf die Stimme, weil sie am lautesten ist. Aber die bewegt sich kaum. Hör auf die Ränder.",
        ),
        improve = listOf(
            w("Use headphones. With them you hear the edges best.", "Nimm Kopfhörer. Damit hörst du die Ränder am besten."),
            w("Use songs in which different things play on the left and on the right.", "Nimm Lieder, in denen links und rechts Verschiedenes spielt."),
            w("Learn \"Mono\" first: everything comes from one spot. Then the other answers are easier.", "Lern zuerst „Mono“: Alles kommt von einem Punkt. Dann sind die anderen Antworten leichter."),
        ),
        experts = listOf(
            w(
                "The value is the ratio of side to mid signal, with the total energy kept. Width shows in reverb tails and doubled parts and not in a centred lead vocal. A nearly mono recording makes this exercise almost impossible.",
                "Der Wert ist das Verhältnis von Seiten- zu Mittensignal bei gleicher Gesamtenergie. Breite hört man an Hallfahnen und gedoppelten Spuren, nicht am mittigen Gesang. Mit einer fast monofonen Aufnahme ist die Übung kaum lösbar.",
            ),
        ),
    ),
    ExerciseGuide(
        "cat13-dynamics",
        about = listOf(
            w(
                "Imagine somebody who sits at the volume knob while music plays. When a loud part comes, they quickly turn it down. When it gets quiet again, they turn it back up.",
                "Stell dir vor, jemand sitzt am Lautstärkeregler, während Musik läuft. Kommt eine laute Stelle, dreht die Person schnell leiser. Wird es wieder leise, dreht sie zurück.",
            ),
            w(
                "Now the loud parts are not so loud any more. Then the whole song is turned up a bit, and so the quiet parts get louder. Loud and quiet have moved closer together.",
                "Die lauten Stellen sind jetzt nicht mehr so laut. Dann wird das ganze Lied etwas lauter gedreht, und so werden die leisen Stellen lauter. Laut und leise sind näher zusammengerückt.",
            ),
            w(
                "A machine that does this is called a compressor. Compressed means pressed together. Your job is to say how strongly it presses.",
                "Eine Maschine, die das macht, heißt Kompressor. Komprimiert heißt zusammengedrückt. Du sollst sagen, wie stark er drückt.",
            ),
        ),
        a = w("The song as it is: loud hits, quiet gaps.", "Das Lied, wie es ist: laute Schläge, leise Lücken."),
        b = w("The same song, but loud and quiet are pressed closer together.", "Dasselbe Lied, aber laut und leise sind enger zusammengedrückt."),
        steps = listOf(
            w("Press {A} and find a loud hit, such as a drum. Notice how far it sticks out from the rest.", "Drück auf {A} und such einen lauten Schlag, zum Beispiel eine Trommel. Merk dir, wie weit er herausragt."),
            w("Press {B}. The music plays on at the same place. Does the hit still stick out as much?", "Drück auf {B}. Die Musik läuft an derselben Stelle weiter. Ragt der Schlag noch genauso heraus?"),
            w("Now listen to the short moment right after the hit. This is the best clue.", "Hör jetzt auf den kurzen Moment gleich nach dem Schlag. Das ist der beste Hinweis."),
            w("Do the quiet sounds there get louder? A bit of guitar, the singer's breath, the echo of the room?", "Werden die leisen Töne dort lauter? Ein Rest Gitarre, das Atmen, der Hall?"),
            w("If it is hard to tell, take a small number. If the music seems to breathe in and out, take a big one.", "Merkst du es kaum, dann nimm eine kleine Zahl. Scheint die Musik ein- und auszuatmen, dann nimm eine große."),
        ),
        aboutAnswers = w(
            "The number says how strongly it presses. 2:1 is said \"two to one\": of every 2 steps the music gets louder, only 1 gets through. At 20:1, only 1 of 20 steps gets through.",
            "Die Zahl sagt, wie stark gedrückt wird. 2:1 spricht man „zwei zu eins“: Wird die Musik 2 Schritte lauter, kommt nur 1 Schritt durch. Bei 20:1 kommt von 20 Schritten nur 1 durch.",
        ),
        mistake = w(
            "Many people ask: which one is louder? That does not help here, because both are equally loud. Ask: in which one is there less difference between loud and quiet?",
            "Viele fragen: Welches ist lauter? Das hilft hier nicht, denn beide sind gleich laut. Frag: Bei welchem ist der Unterschied zwischen laut und leise kleiner?",
        ),
        improve = listOf(
            w("Play compressor yourself. Put on a song and keep your hand on the volume knob. Turn it down at every loud hit, and back up after it.", "Spiel selbst Kompressor. Mach ein Lied an und lass die Hand am Lautstärkeregler. Dreh bei jedem lauten Schlag leiser und danach wieder zurück."),
            w("Stay on level 1 for a while. There are only two answers: a gentle press and a squashed-flat one.", "Bleib eine Weile auf Stufe 1. Dort gibt es nur zwei Antworten: sanft und platt gedrückt."),
            w("Listen to one drum only, and forget the rest of the song.", "Hör nur auf eine Trommel und vergiss den Rest des Lieds."),
            w("The big numbers sound alike. From 4:1 upwards the differences get small, so mistakes there are normal.", "Die großen Zahlen klingen ähnlich. Ab 4:1 werden die Unterschiede klein. Fehler sind dort ganz normal."),
        ),
        experts = listOf(
            w(
                "The answer is the ratio, at a fixed threshold of -30 dB and an attack of 5 ms. The release gets slower with the levels, from 50 to 400 ms, and make-up gain restores the level. The cue is the release: the tail after a hit and the reverb behind it come up. When the whole mix moves in time with the loudest part, that is called pumping.",
                "Gesucht ist die Ratio bei festem Threshold von -30 dB und 5 ms Attack. Das Release wird mit den Stufen langsamer, von 50 bis 400 ms, und Make-up-Gain gleicht den Pegel aus. Der Hinweis steckt im Release: Der Ausklang nach einem Schlag und der Hall dahinter kommen hoch. Bewegt sich der ganze Mix im Takt des lautesten Teils, nennt man das Pumpen.",
            ),
            w(
                "Measured on three of the built-in songs: at 2:1 the quiet parts between the hits come up by 3 to 8 dB, at 4:1 by 5 to 11 dB, at 20:1 by 7 to 13 dB. Below 1.2:1 it is less than 2 dB, which is why the last level only asks which of the two is compressed.",
                "Gemessen an drei der eingebauten Lieder: Bei 2:1 kommen die leisen Stellen zwischen den Schlägen um 3 bis 8 dB hoch, bei 4:1 um 5 bis 11 dB, bei 20:1 um 7 bis 13 dB. Unter 1,2:1 sind es weniger als 2 dB. Darum fragt die letzte Stufe nur, welches von beiden komprimiert ist.",
            ),
        ),
    ),
    ExerciseGuide(
        "attr-bright-dull",
        about = listOf(
            w(
                "Pull a thick woolly hat over your ears. Everything sounds dull. Take it off again, and everything is bright and clear.",
                "Zieh dir eine dicke Wollmütze über die Ohren. Alles klingt dumpf. Nimm sie wieder ab, und alles ist hell und klar.",
            ),
            w(
                "The hat swallows the high tones. Your job is to say whether there are more or fewer high tones now.",
                "Die Mütze schluckt die hohen Töne. Du sollst sagen, ob es jetzt mehr oder weniger hohe Töne sind.",
            ),
        ),
        a = w("The song as it is.", "Das Lied, wie es ist."),
        b = w("The same song with more or with fewer high tones.", "Dasselbe Lied mit mehr oder mit weniger hohen Tönen."),
        steps = listOf(
            w("Press {A} and pick one high sound: the \"tss\" of a cymbal, or an \"s\" of the singer.", "Drück auf {A} und such dir einen hohen Klang: das „tss“ eines Beckens oder ein „s“ beim Gesang."),
            w("Press {B} and follow only that sound.", "Drück auf {B} und folge nur diesem Klang."),
            w("Does it hiss more and come closer? Then the answer is \"Brighter\".", "Zischt er mehr und kommt näher? Dann heißt die Antwort „Heller“."),
            w("Is it softer, as if covered? Then the answer is \"Duller\".", "Ist er weicher, wie zugedeckt? Dann heißt die Antwort „Dumpfer“."),
        ),
        mistake = w(
            "Many people listen to the whole song at once. Then they miss the small changes. Pick one high sound and stay with it.",
            "Viele hören auf das ganze Lied auf einmal. Dann entgehen ihnen kleine Änderungen. Such dir einen hohen Klang und bleib dabei.",
        ),
        improve = listOf(
            w("Say a long \"sss\" and slowly put your hand in front of your mouth. That is bright and dull.", "Sag ein langes „sss“ und leg langsam die Hand vor den Mund. Das ist hell und dumpf."),
            w("Switch fast. The difference is easiest to hear in the moment of switching.", "Schalte schnell um. Den Unterschied hörst du am besten im Moment des Umschaltens."),
        ),
        experts = listOf(
            w(
                "A high shelf from 4 kHz, up or down, by 8 dB on the first level and 0.7 dB on the last. Hi-hat and sibilance show it best; at small settings the balance of the whole mix hardly changes.",
                "Ein High-Shelf ab 4 kHz, nach oben oder unten, um 8 dB auf der ersten und 0,7 dB auf der letzten Stufe. Hi-Hat und S-Laute zeigen es am besten; bei kleinen Werten ändert sich die Balance des ganzen Mix kaum.",
            ),
        ),
    ),
    ExerciseGuide(
        "attr-full-thin",
        about = listOf(
            w(
                "Think of a big wooden guitar and a tiny toy guitar. The big one sounds full and warm, the tiny one sounds thin.",
                "Denk an eine große Gitarre aus Holz und an eine winzige Spielzeuggitarre. Die große klingt voll und warm, die winzige dünn.",
            ),
            w(
                "The difference is in the lower tones, the belly of the sound. Your job is to say whether the song has more or less belly now.",
                "Der Unterschied liegt in den tieferen Tönen, dem Bauch des Klangs. Du sollst sagen, ob das Lied jetzt mehr oder weniger Bauch hat.",
            ),
        ),
        a = w("The song as it is.", "Das Lied, wie es ist."),
        b = w("The same song with more or with less belly.", "Dasselbe Lied mit mehr oder mit weniger Bauch."),
        steps = listOf(
            w("Press {A} and pick a deep voice, a guitar or the bass.", "Drück auf {A} und such dir eine tiefe Stimme, eine Gitarre oder den Bass."),
            w("Press {B} and follow only that one.", "Drück auf {B} und folge nur diesem Klang."),
            w("Is it warmer and heavier? Then the answer is \"Fuller\".", "Ist er wärmer und kräftiger? Dann heißt die Antwort „Voller“."),
            w("Is it smaller and lighter? Then the answer is \"Thinner\".", "Ist er kleiner und leichter? Dann heißt die Antwort „Dünner“."),
        ),
        mistake = w(
            "Many people listen for the very deepest boom. But the change is a little higher, where deep voices and guitars are.",
            "Viele achten auf das allertiefste Wummern. Die Änderung liegt aber etwas höher, dort, wo tiefe Stimmen und Gitarren sind.",
        ),
        improve = listOf(
            w("Speak and pinch your nose, then let go. Notice how your voice gets its belly back.", "Sprich und halte dir die Nase zu, dann lass los. Achte darauf, wie deine Stimme ihren Bauch zurückbekommt."),
            w("Use songs you know very well. Then you notice at once if something is missing.", "Nimm Lieder, die du sehr gut kennst. Dann merkst du sofort, wenn etwas fehlt."),
        ),
        experts = listOf(
            w(
                "A low shelf at 250 Hz, up or down, by 8 dB on the first level and 0.7 dB on the last. It changes body and warmth more than sub-bass, so it can be heard on small speakers too.",
                "Ein Low-Shelf bei 250 Hz, nach oben oder unten, um 8 dB auf der ersten und 0,7 dB auf der letzten Stufe. Er ändert Körper und Wärme mehr als den Tiefbass und ist darum auch auf kleinen Lautsprechern zu hören.",
            ),
        ),
    ),
    ExerciseGuide(
        "attr-coloured",
        about = listOf(
            w(
                "Sing in the bathroom, slowly from low to high. Suddenly one note gets much louder than the others. The room likes that note.",
                "Sing im Badezimmer langsam von tief nach hoch. Plötzlich wird ein Ton viel lauter als die anderen. Der Raum mag diesen Ton.",
            ),
            w(
                "Bad speakers do the same: they make some notes louder and leave others alone. People say the sound is coloured. Your job is to say how strong that is.",
                "Schlechte Boxen machen das auch: Manche Töne werden lauter, andere nicht. Man sagt dazu: Der Klang ist verfärbt. Du sollst sagen, wie stark das ist.",
            ),
        ),
        a = w("The song as it is. All notes are treated the same.", "Das Lied, wie es ist. Alle Töne werden gleich behandelt."),
        b = w("The same song, but some notes jump out.", "Dasselbe Lied, aber manche Töne springen heraus."),
        steps = listOf(
            w("Pick a melody, best a singer or a guitar. Listen for several notes in a row.", "Such dir eine Melodie, am besten Gesang oder Gitarre. Hör mehrere Töne hintereinander."),
            w("Press {A}. Are the notes about equally strong?", "Drück auf {A}. Sind die Töne ungefähr gleich kräftig?"),
            w("Press {B}. Do some of them jump out, or sound as if they came from a tube?", "Drück auf {B}. Springen einzelne heraus, oder klingen sie wie aus einem Rohr?"),
            w("Very clear: take a big number. Hardly there: take a small number.", "Sehr deutlich: große Zahl. Kaum da: kleine Zahl."),
        ),
        aboutAnswers = w(
            "The number says how much louder the favourite notes get. dB is short for decibel and measures how loud something is.",
            "Die Zahl sagt, wie viel lauter die Lieblingstöne werden. dB heißt Dezibel und misst, wie laut etwas ist.",
        ),
        mistake = w(
            "Many people listen to one single note. But perhaps that note is not one of the favourites. Listen to a whole line of the song.",
            "Viele hören auf einen einzigen Ton. Vielleicht ist der aber gar kein Lieblingston. Hör eine ganze Zeile des Lieds.",
        ),
        improve = listOf(
            w("Talk through a cardboard tube, such as from a kitchen roll. That is a strongly coloured sound.", "Sprich durch eine Papprolle, zum Beispiel von einer Küchenrolle. So klingt es, wenn etwas stark verfärbt ist."),
            w("Compare the two ends first: the biggest number and the smallest number.", "Vergleich zuerst die beiden Enden: die größte und die kleinste Zahl."),
        ),
        experts = listOf(
            w(
                "Narrow resonances, given as the height of their peaks. They only show on notes that land on them, so tone changes with pitch. This is the ear that tells you the room or the speaker is at fault, and not the mix.",
                "Schmale Resonanzen, angegeben als Höhe ihrer Spitzen. Sie zeigen sich nur bei Tönen, die darauf fallen, darum ändert sich die Klangfarbe mit der Tonhöhe. Dieses Gehör sagt dir, dass der Raum oder der Lautsprecher schuld ist und nicht der Mix.",
            ),
        ),
    ),
    ExerciseGuide(
        "attr-reverberant",
        about = listOf(
            w(
                "Clap your hands in a church or in a stairwell. The clap goes on for a while, although your hands are still. That is called reverb.",
                "Klatsch in einer Kirche oder im Treppenhaus in die Hände. Das Klatschen klingt noch eine Weile weiter, obwohl deine Hände schon still sind. Das nennt man Hall.",
            ),
            w(
                "In a room full of cushions the clap stops at once. That is called dry. Your job is to say how much reverb was added.",
                "In einem Zimmer voller Kissen ist das Klatschen sofort vorbei. Das nennt man trocken. Du sollst sagen, wie viel Hall dazukam.",
            ),
        ),
        a = w("The song as it is.", "Das Lied, wie es ist."),
        b = w("The same song, as if it played in a room with an echo.", "Dasselbe Lied, als würde es in einem halligen Raum spielen."),
        steps = listOf(
            w("Find a place where something stops: the end of a word, or a drum hit.", "Such eine Stelle, an der etwas aufhört: das Ende eines Worts oder einen Trommelschlag."),
            w("Press {A} and listen to the little gap after it.", "Drück auf {A} und hör auf die kleine Lücke danach."),
            w("Press {B}. Is the gap still empty, or does the sound go on in it?", "Drück auf {B}. Ist die Lücke noch leer, oder klingt es dort weiter?"),
            w("A long tail like in a church: take a big number. Almost empty: take a small number.", "Klingt es lange nach, wie in der Kirche: große Zahl. Fast leer: kleine Zahl."),
        ),
        aboutAnswers = w(
            "The number says how much of the sound is reverb. \"Wet\" is what sound people call it. The opposite is dry.",
            "Die Zahl sagt, wie viel vom Klang Hall ist. Ohne Hall sagt man „trocken“ dazu.",
        ),
        mistake = w(
            "Many people listen while the notes are playing. There the reverb hides. Listen to the gaps.",
            "Viele hören hin, während die Töne spielen. Dort versteckt sich der Hall. Hör auf die Lücken.",
        ),
        improve = listOf(
            w("Walk through your home and clap once in every room. Which one has the longest tail?", "Geh durch die Wohnung und klatsch in jedem Zimmer einmal. Wo klingt es am längsten nach?"),
            w("Choose songs with gaps. Where everything plays all the time, there is nothing to hear.", "Nimm Lieder mit Lücken. Wo immer alles spielt, hörst du vom Hall kaum etwas."),
        ),
        experts = listOf(
            w(
                "The value is the wet/dry mix of a reverb, so larger always means wetter. A busy passage masks a small tail completely; judge the decay, not the attack.",
                "Der Wert ist der Hallanteil (Wet/Dry-Mix), größer heißt also immer mehr Hall. Eine volle Passage verdeckt eine kleine Hallfahne ganz; beurteile das Ausklingen, nicht den Einsatz.",
            ),
        ),
    ),
    ExerciseGuide(
        "attr-noisy",
        about = listOf(
            w(
                "Turn on a shower in the next room, or blow gently: \"shhhh\". That is noise. Old recordings often have it behind the music.",
                "Dreh im Nebenzimmer die Dusche auf, oder mach leise „schhhh“. Das ist Rauschen. Alte Aufnahmen haben es oft hinter der Musik.",
            ),
            w("Your job is to say how loud the noise behind the music is.", "Du sollst sagen, wie laut das Rauschen hinter der Musik ist."),
        ),
        a = w("The recording as it is, without the noise.", "Die Aufnahme, wie sie ist, ohne das Rauschen."),
        b = w("The same recording with a \"shhhh\" behind it.", "Dieselbe Aufnahme mit einem „schhhh“ dahinter."),
        steps = listOf(
            w("Press {B} and wait for a quiet moment, such as when somebody breathes in.", "Drück auf {B} und warte auf einen leisen Moment, zum Beispiel wenn jemand Luft holt."),
            w("Listen to what is left there. Is there a \"shhhh\" that does not stop?", "Hör, was dann noch übrig ist. Ist da ein „schhhh“, das nicht aufhört?"),
            w("Press {A} at the same place. Now it should be gone.", "Drück an derselben Stelle auf {A}. Jetzt sollte es weg sein."),
            w("Did you hear the noise all the time, even when somebody spoke? Then take the smallest number.", "Hast du das Rauschen die ganze Zeit gehört, auch beim Sprechen oder Singen? Dann nimm die kleinste Zahl."),
            w("Did you hear it only in the gaps? Then take a bigger number.", "Hast du es nur in den Lücken gehört? Dann nimm eine größere Zahl."),
        ),
        aboutAnswers = w(
            "Careful, it works backwards. The number says how far the noise is below the music. Small number: loud noise. Big number: quiet noise.",
            "Achtung, es geht andersherum. Die Zahl sagt, wie viel leiser das Rauschen ist als die Musik. Kleine Zahl: lautes Rauschen. Große Zahl: leises Rauschen.",
        ),
        mistake = w(
            "Many people think a cymbal or an \"s\" is noise. But those come and go. Noise is always there.",
            "Viele halten ein Becken oder ein „s“ für Rauschen. Aber die kommen und gehen. Rauschen ist immer da.",
        ),
        improve = listOf(
            w("Practise in a quiet room. A computer fan or the street hides the noise.", "Übe in einem ruhigen Raum. Ein Computerlüfter oder die Straße verdeckt das Rauschen."),
            w("Leave the volume where it is. Every level can be heard without turning it up.", "Lass die Lautstärke, wie sie ist. Jede Stufe ist ohne Lauterdrehen zu hören."),
        ),
        experts = listOf(
            w(
                "Broadband noise, given in decibels below the programme, like a signal-to-noise ratio. The steps get closer together with the levels but never go below what an ordinary listening level shows in a quiet room.",
                "Breitbandiges Rauschen, angegeben in Dezibel unter dem Programm, wie ein Signal-Rausch-Abstand. Die Schritte werden mit den Stufen enger, gehen aber nie unter das, was man bei normaler Lautstärke in einem ruhigen Raum hört.",
            ),
        ),
    ),
    ExerciseGuide(
        "attr-hum",
        about = listOf(
            w(
                "Stand beside an old fridge. It goes \"mmmmm\", always the same deep tone. When a cable or a speaker makes that sound, it is called hum.",
                "Stell dich neben einen alten Kühlschrank. Er macht „mmmmm“, immer denselben tiefen Ton. Wenn ein Kabel oder eine Box so klingt, nennt man das Netzbrummen.",
            ),
            w("Your job is to say how loud the hum behind the music is.", "Du sollst sagen, wie laut das Brummen hinter der Musik ist."),
        ),
        a = w("The recording as it is, without the hum.", "Die Aufnahme, wie sie ist, ohne das Brummen."),
        b = w("The same recording with a deep \"mmmmm\" behind it.", "Dieselbe Aufnahme mit einem tiefen „mmmmm“ dahinter."),
        steps = listOf(
            w("Press {B} and wait for a quiet moment.", "Drück auf {B} und warte auf einen leisen Moment."),
            w("Is there a deep tone that always stays the same and never stops? That is the hum.", "Ist da ein tiefer Ton, der immer gleich bleibt und nie aufhört? Das ist das Brummen."),
            w("Press {A} at the same place. Now it should be gone.", "Drück an derselben Stelle auf {A}. Jetzt sollte es weg sein."),
            w("Did you hear the hum all the time? Then take the smallest number. Only in the gaps? Then take a bigger one.", "Hast du das Brummen die ganze Zeit gehört? Dann nimm die kleinste Zahl. Nur in den Lücken? Dann nimm eine größere."),
        ),
        aboutAnswers = w(
            "Careful, it works backwards. The number says how far the hum is below the music. Small number: loud hum. Big number: quiet hum.",
            "Achtung, es geht andersherum. Die Zahl sagt, wie viel leiser das Brummen ist als die Musik. Kleine Zahl: lautes Brummen. Große Zahl: leises Brummen.",
        ),
        mistake = w(
            "Many people think a long bass note is the hum. But a bass guitar changes its notes. The hum always stays on the same one.",
            "Viele halten einen langen Basston für das Brummen. Aber ein Bass wechselt seine Töne. Das Brummen bleibt immer auf demselben.",
        ),
        improve = listOf(
            w("Hum along with it: \"mmmmm\". If your tone fits all the time, you have found it.", "Brumm mit: „mmmmm“. Passt dein Ton die ganze Zeit, hast du es gefunden."),
            w("Use headphones or bigger speakers, because the hum is deep.", "Nimm Kopfhörer oder größere Boxen, denn das Brummen ist tief."),
            w("Leave the volume where it is. Every level can be heard without turning it up.", "Lass die Lautstärke, wie sie ist. Jede Stufe ist ohne Lauterdrehen zu hören."),
        ),
        experts = listOf(
            w(
                "50 Hz mains hum with its harmonics, in decibels below the programme. Real hum buzzes, it is not a pure tone. On small speakers only the harmonics remain, which is enough.",
                "Netzbrummen mit 50 Hz und seinen Obertönen, in Dezibel unter dem Programm. Echtes Brummen schnarrt, es ist kein reiner Ton. Auf kleinen Lautsprechern bleiben nur die Obertöne, und die genügen.",
            ),
        ),
    ),
    ExerciseGuide(
        "live-feedback-notch",
        about = listOf(
            w(
                "You know this from the school hall: somebody goes too close to the speaker with the microphone, and it whistles terribly. That is called feedback.",
                "Das kennst du aus der Schulaula: Jemand kommt mit dem Mikrofon zu nah an die Box, und es pfeift ganz schrecklich. Das nennt man Rückkopplung.",
            ),
            w(
                "The microphone hears the speaker, the speaker plays that again, and so on in a circle. Your job is to find the whistling tone and take it away.",
                "Das Mikrofon hört die Box, die Box spielt das wieder ab, und so geht es im Kreis. Du sollst den Pfeifton finden und wegnehmen.",
            ),
        ),
        a = w("The song without the whistle.", "Das Lied ohne den Pfeifton."),
        b = w("The song with the whistle, and with your slider.", "Das Lied mit dem Pfeifton und mit deinem Schieberegler."),
        steps = listOf(
            w("Listen for the one tone that goes on and on, even when the music has a gap.", "Hör auf den einen Ton, der immer weitergeht, auch wenn die Musik eine Lücke hat."),
            w("Hum or whistle along with it. Is it deep, in the middle or high?", "Summ oder pfeif ihn mit. Ist er tief, mittel oder hoch?"),
            w("Move the slider there. It works like a rubber for one single tone. Left is deep, right is high.", "Schieb den Regler dorthin. Er ist wie ein Radiergummi für einen einzigen Ton. Links ist tief, rechts ist hoch."),
            w("Move it slowly until the whistle gets quiet. Then hand in your answer.", "Schieb langsam, bis das Pfeifen leiser wird. Dann gib deine Antwort ab."),
            w("Watch the clock. You have less than a minute.", "Achte auf die Uhr. Du hast weniger als eine Minute."),
        ),
        aboutAnswers = HERTZ,
        mistake = w(
            "Many people push the slider around wildly. First hum the tone, then move the slider. That is faster.",
            "Viele schieben wild herum. Summ zuerst den Ton, dann schieb. Das geht schneller.",
        ),
        improve = listOf(
            w("After your answer, listen to it again. If your tone was wrong, it still whistles.", "Hör dir deine Antwort danach noch einmal an. War dein Ton falsch, pfeift es weiter."),
            w("Learn the four kinds of tone in the table first. The exact number comes later.", "Lern zuerst die vier Arten von Tönen in der Tabelle. Die genaue Zahl kommt später."),
        ),
        experts = listOf(
            w(
                "Ringing out a system with a notch. The first two levels howl above unity loop gain; from level 3 it only rings and decays, ever quieter. The limit falls from 45 to 25 seconds, because on a show you have seconds before the audience notices. The answer counts within two thirds of an octave at first, later within one third.",
                "Einpfeifen einer Anlage mit einem Notch-Filter. Auf den ersten zwei Stufen ist die Schleifenverstärkung über eins und es heult; ab Stufe 3 klingt es nur nach, immer leiser. Die Zeit sinkt von 45 auf 25 Sekunden, denn bei einer Show bleiben nur Sekunden, bis das Publikum es merkt. Als richtig zählt anfangs ein Abstand bis zwei Terzen, später bis eine Terz.",
            ),
        ),
    ),
    ExerciseGuide(
        "live-mix-balance",
        about = listOf(
            w(
                "Imagine a school band. The drummer hits so hard that nobody hears the singer. Somebody has to say: you a bit quieter, you a bit louder.",
                "Stell dir eine Schulband vor. Das Schlagzeug ist so laut, dass niemand den Gesang hört. Jemand muss sagen: Du etwas leiser, du etwas lauter.",
            ),
            w(
                "That somebody is you. You have one fader for each instrument. A fader is a volume control that you push up or down.",
                "Dieser Jemand bist du. Für jedes Instrument hast du einen Fader. Ein Fader ist ein Lautstärkeregler zum Schieben.",
            ),
        ),
        a = w("The song with your faders.", "Das Lied mit deinen Fadern."),
        b = w("The song as the band meant it. You can hear it after your answer.", "Das Lied, wie die Band es gemeint hat. Du hörst es nach deiner Antwort."),
        steps = listOf(
            w("Go through the instruments one by one. Can you hear each of them?", "Geh die Instrumente der Reihe nach durch. Hörst du jedes?"),
            w("Is one missing or hard to find? Push its fader up slowly.", "Fehlt eins oder ist es schwer zu finden? Schieb seinen Fader langsam hoch."),
            w("Does one cover all the others? Pull its fader down.", "Übertönt eins alle anderen? Zieh seinen Fader herunter."),
            w("The song should feel like one band. Then hand in your mix.", "Das Lied soll sich wie eine Band anfühlen. Dann gib deinen Mix ab."),
            w("Now switch between {A} and {B} and listen to what differs.", "Schalte jetzt zwischen {A} und {B} um und hör, was anders ist."),
        ),
        aboutAnswers = w(
            "These are the faders you may see, and what you hear when you move them.",
            "Diese Fader kann es geben, und das hörst du, wenn du sie bewegst.",
        ),
        mistake = w(
            "Many people push everything up. That does not help. It only counts how loud the instruments are compared with each other.",
            "Viele schieben alles hoch. Das hilft nicht. Es zählt nur, wie laut die Instrumente im Vergleich zueinander sind.",
        ),
        improve = listOf(
            w("Do not look for a pattern in the numbers on the faders. They are different every time.", "Such kein Muster in den Zahlen an den Fadern. Sie sind jedes Mal anders."),
            w("Listen to a song you like and count the instruments. How many do you find?", "Hör ein Lied, das du magst, und zähl die Instrumente. Wie viele findest du?"),
            w("Pull a fader all the way down for a moment. Now you know what it does. Then push it back up.", "Zieh einen Fader kurz ganz herunter. Jetzt weißt du, was er macht. Dann schieb ihn wieder hoch."),
        ),
        experts = listOf(
            w(
                "You are scored on your worst channel and not on the average: a mix is as good as the part nobody can hear. Overall level is not scored. Everything is measured against the kick as anchor; if the kick itself is out, it is measured against the others. Afterwards you see for each channel how many decibels it was off.",
                "Gewertet wird dein schlechtester Kanal und nicht der Durchschnitt: Ein Mix ist so gut wie der Teil, den niemand hört. Die Gesamtlautstärke zählt nicht. Alles wird an der Kick als Anker gemessen; liegt die Kick selbst daneben, wird sie an den anderen gemessen. Danach siehst du für jeden Kanal, um wie viele Dezibel er danebenlag.",
            ),
            w(
                "The bands are real, and the reference comes from their own mix of the song. Treat it as one good balance and not the only one. The cymbals are the two microphones above the drum kit, so they carry some kick and snare too.",
                "Die Bands sind echt, und die Vorlage stammt aus ihrem eigenen Mix des Lieds. Sie ist eine gute Balance, nicht die einzige. Die Becken sind die zwei Mikrofone über dem Schlagzeug, darum ist dort auch etwas Kick und Snare zu hören.",
            ),
        ),
    ),
    ExerciseGuide(
        "live-room-modes",
        about = listOf(
            w(
                "Sing in the shower, from deep to high. At one deep note the whole room starts to boom. Every room has notes like that.",
                "Sing unter der Dusche von tief nach hoch. Bei einem tiefen Ton fängt plötzlich der ganze Raum an zu dröhnen. Jeder Raum hat solche Töne.",
            ),
            w("Your job is to find out which deep note the room makes too loud.", "Du sollst herausfinden, welchen tiefen Ton der Raum zu laut macht."),
        ),
        a = w("The song as it is.", "Das Lied, wie es ist."),
        b = w("The song in a room that booms on one deep note.", "Das Lied in einem Raum, der bei einem tiefen Ton dröhnt."),
        steps = listOf(
            w("Listen only to the deep notes: the bass guitar, or a deep voice.", "Hör nur auf die tiefen Töne: die Bassgitarre oder eine tiefe Stimme."),
            w("Press {B}. Does one note get much louder than its neighbours, and does it hang on longer?", "Drück auf {B}. Wird ein Ton viel lauter als seine Nachbarn, und klingt er länger nach?"),
            w("Hum that note.", "Summ diesen Ton mit."),
            w("Is it so deep that you can hardly hum it? Take a small number. Is it easy to hum? Take a bigger one.", "Ist er so tief, dass du ihn kaum summen kannst? Nimm eine kleine Zahl. Geht es leicht? Nimm eine größere."),
        ),
        aboutAnswers = HERTZ,
        mistake = w(
            "Many people think: too much bass. But it is only one note that is too loud. The other deep notes are fine.",
            "Viele denken: Da ist zu viel Bass. Es ist aber nur ein einziger Ton zu laut. Die anderen tiefen Töne sind in Ordnung.",
        ),
        improve = listOf(
            w("Use headphones or good speakers. Your own room booms too and can fool you.", "Nimm Kopfhörer oder gute Boxen. Dein eigenes Zimmer dröhnt nämlich auch und kann dich täuschen."),
            w("Use songs in which the bass plays many different notes.", "Nimm Lieder, in denen der Bass viele verschiedene Töne spielt."),
            w("On level 1 there are only two notes, far apart. Learn those two first.", "Auf Stufe 1 gibt es nur zwei Töne, weit auseinander. Lern zuerst diese beiden."),
        ),
        experts = listOf(
            w(
                "A narrow resonance between 80 and 315 Hz. Rooms ring lower too, but small speakers do not play that. A mode needs time to build up, so sustained notes show it better than hits. This does not replace a measurement with a microphone and a sweep; it is the ear that tells you where to look before you open the laptop.",
                "Eine schmale Resonanz zwischen 80 und 315 Hz. Räume dröhnen auch tiefer, aber kleine Lautsprecher geben das nicht wieder. Eine Mode braucht Zeit zum Aufbauen, darum zeigen gehaltene Töne sie besser als Schläge. Das ersetzt keine Messung mit Mikrofon und Sweep; es ist das Gehör, das dir sagt, wo du suchen musst, bevor du den Laptop aufklappst.",
            ),
        ),
    ),
    ExerciseGuide(
        "live-stage-wash",
        about = listOf(
            w(
                "Imagine a school play with many microphones on the stage. One child speaks. The microphone in front hears it, and all the others hear it too, a little later and quieter.",
                "Stell dir ein Schultheater mit vielen Mikrofonen auf der Bühne vor. Ein Kind spricht. Das Mikrofon davor hört es, und alle anderen hören es auch, etwas später und leiser.",
            ),
            w(
                "All of that comes out of the speakers together, and the voice gets blurry. Your job is to say how many microphones are switched on.",
                "Alles zusammen kommt aus den Boxen, und die Stimme verschwimmt. Du sollst sagen, wie viele Mikrofone eingeschaltet sind.",
            ),
        ),
        a = w("Only one microphone is on. The voice is clear and close.", "Nur ein Mikrofon ist an. Die Stimme ist klar und nah."),
        b = w("Several microphones are on at the same time.", "Mehrere Mikrofone sind gleichzeitig an."),
        steps = listOf(
            w("Press {A} and notice how close the voice is.", "Drück auf {A} und merk dir, wie nah die Stimme ist."),
            w("Press {B}. Is the voice hollow, as if spoken through a tube?", "Drück auf {B}. Klingt die Stimme hohl, wie durch ein Rohr?"),
            w("Did it go further away? The further away, the more microphones.", "Ist sie weiter weg gerückt? Je weiter weg, desto mehr Mikrofone."),
            w("Listen to the starts of the words, such as \"t\", \"k\" and \"p\". Are they clear or blurry?", "Hör auf die Anfänge der Wörter, zum Beispiel „t“, „k“ und „p“. Sind sie klar oder verschwommen?"),
        ),
        mistake = w(
            "Many people wait until it sounds broken. It never does. It only sounds a bit worse with every microphone.",
            "Viele warten, bis es kaputt klingt. Das tut es nie. Es klingt nur mit jedem Mikrofon ein bisschen schlechter.",
        ),
        improve = listOf(
            w("Let somebody talk to you from close by, and then from the other end of the hallway. That is the difference between few and many.", "Lass jemanden ganz nah mit dir sprechen und dann vom anderen Ende des Flurs. Das ist der Unterschied zwischen wenigen und vielen."),
            w("The step from 2 to 3 microphones is easy to hear. The more there are, the smaller each step gets.", "Den Schritt von 2 auf 3 Mikrofone hörst du gut. Je mehr es sind, desto kleiner wird jeder Schritt."),
        ),
        experts = listOf(
            w(
                "Several arrivals of one source comb-filter each other: the 3:1 rule by ear. Intelligibility goes before the tone does, and the usual reaction is to reach for an EQ that is not at fault. On a show, muting what is not in use buys back both clarity and gain before feedback. With the levels, the counts stay the same and the spill gets quieter.",
                "Mehrere Ankünfte einer Quelle erzeugen einen Kammfilter: die 3:1-Regel nach Gehör. Die Verständlichkeit leidet vor dem Klang, und meistens greift man dann zu einem EQ, der nichts dafür kann. Bei einer Show bringt das Stummschalten unbenutzter Mikrofone Klarheit und Abstand zur Rückkopplung zurück. Mit den Stufen bleiben die Anzahlen gleich, und das Übersprechen wird leiser.",
            ),
        ),
    ),
    ExerciseGuide(
        "dyn-distortion",
        about = listOf(
            w(
                "Think of a tiny speaker that is turned up too far. It starts to rattle and scratch. It wants to be louder, but it cannot.",
                "Denk an eine winzige Box, die zu weit aufgedreht ist. Sie scheppert und kratzt. Sie will lauter sein, kann es aber nicht.",
            ),
            w(
                "Think of a room that is too low for you: you bump your head on the ceiling. The sound bumps against a ceiling too, and its tops are cut off flat. Your job is to say how hard it bumps.",
                "Denk an ein Zimmer, das zu niedrig für dich ist: Du stößt dir den Kopf an der Decke. Der Klang stößt auch an eine Decke, und seine Spitzen werden platt abgeschnitten. Du sollst sagen, wie stark er anstößt.",
            ),
        ),
        a = w("The song as it is, with enough room at the top.", "Das Lied, wie es ist, mit genug Platz nach oben."),
        b = w("The same song, pushed against the ceiling.", "Dasselbe Lied, gegen die Decke gedrückt."),
        steps = listOf(
            w("Press {A} and listen to a drum or a cymbal. It is round and clean.", "Drück auf {A} und hör auf eine Trommel oder ein Becken. Es klingt rund und sauber."),
            w("Press {B}. Does it scratch or crackle in the loud places?", "Drück auf {B}. Kratzt oder knistert es an den lauten Stellen?"),
            w("Listen to a long note as well. Does it get hard and rough?", "Hör auch auf einen langen Ton. Wird er hart und rau?"),
            w("Only the loudest hits scratch: take a small number. Everything scratches: take a big one.", "Nur die lautesten Schläge kratzen: kleine Zahl. Alles kratzt: große Zahl."),
        ),
        aboutAnswers = w(
            "The number says how far the song is pushed through the ceiling. dB is short for decibel and measures how loud something is.",
            "Die Zahl sagt, wie weit das Lied über die Decke hinaus gedrückt wird. dB heißt Dezibel und misst, wie laut etwas ist.",
        ),
        mistake = w(
            "Many people take a lively song for a scratchy one. Always compare with {A}: did it scratch there already?",
            "Viele halten ein lebhaftes Lied für kratzig. Vergleich immer mit {A}: Hat es da auch schon gekratzt?",
        ),
        improve = listOf(
            w("Remember the biggest number first. Then you know what you are looking for.", "Merk dir zuerst die größte Zahl. Dann weißt du, wonach du suchst."),
            w("Listen to the cymbals. They turn from \"tss\" into sand.", "Hör auf die Becken. Aus „tss“ wird Sand."),
        ),
        experts = listOf(
            w(
                "Clipping, given in decibels past the point where it starts, because that is what a meter shows and what you act on. Total harmonic distortion is only properly defined for a sine wave. The levels are matched on purpose: louder usually wins, so a driven system can seem better until it is matched.",
                "Clipping, angegeben in Dezibel über dem Punkt, an dem es beginnt, denn das zeigt ein Pegelmesser, und danach handelst du. Der Klirrfaktor ist nur für einen Sinuston sauber definiert. Die Pegel sind mit Absicht angeglichen: Lauter gewinnt meistens, darum wirkt eine übersteuerte Anlage oft besser, bis man sie angleicht.",
            ),
        ),
    ),
    ExerciseGuide(
        "dyn-level-match",
        about = listOf(
            w(
                "Somebody has touched the volume while you were not looking. It is a little louder or a little quieter now. Nothing else has changed.",
                "Jemand hat an der Lautstärke gedreht, als du nicht hingeschaut hast. Es ist jetzt etwas lauter oder etwas leiser. Sonst ist alles gleich.",
            ),
            w("Your job is to say which way it went, and how much.", "Du sollst sagen, in welche Richtung und wie viel."),
        ),
        a = w("The song as it was.", "Das Lied, wie es war."),
        b = w("The same song, louder or quieter.", "Dasselbe Lied, lauter oder leiser."),
        steps = listOf(
            w("Find a place where the music stays about equally loud, such as a long note.", "Such eine Stelle, an der die Musik ungefähr gleich laut bleibt, zum Beispiel einen langen Ton."),
            w("Switch quickly from {A} to {B}. Does the sound come closer or go away?", "Schalte schnell von {A} auf {B}. Kommt der Klang näher, oder geht er weg?"),
            w("Closer is louder: that is a plus. Away is quieter: that is a minus.", "Näher ist lauter: Das ist Plus. Weg ist leiser: Das ist Minus."),
            w("Only then think about how much. Very clear: a big number. Hardly there: a small number.", "Denk erst danach darüber nach, wie viel. Sehr deutlich: große Zahl. Kaum da: kleine Zahl."),
        ),
        aboutAnswers = w(
            "dB is short for decibel and measures how loud something is. +3 dB is louder, \u22123 dB is quieter.",
            "dB heißt Dezibel und misst, wie laut etwas ist. +3 dB ist lauter, \u22123 dB ist leiser.",
        ),
        mistake = w(
            "Many people think about the number first and forget the direction. A right number with the wrong sign is still wrong.",
            "Viele denken zuerst über die Zahl nach und vergessen die Richtung. Eine richtige Zahl mit dem falschen Vorzeichen ist trotzdem falsch.",
        ),
        improve = listOf(
            w("Learn one step by heart, for example 3 dB. Then compare the others with it.", "Lern einen Schritt auswendig, zum Beispiel 3 dB. Dann vergleich die anderen damit."),
            w("Do not wait between switching. After a few seconds you forget how loud it was.", "Warte beim Umschalten nicht. Nach ein paar Sekunden vergisst du, wie laut es war."),
        ),
        experts = listOf(
            w(
                "This is the only exercise in which loudness is the question and is not matched. Every other judgement rests on it: the louder version usually seems better, so a small level difference that you do not notice passes for an improvement.",
                "Nur in dieser Übung ist die Lautstärke die Frage und wird nicht angeglichen. Jedes andere Urteil baut darauf auf: Die lautere Fassung wirkt meistens besser, und ein kleiner Pegelunterschied, den du nicht bemerkst, geht als Verbesserung durch.",
            ),
        ),
    ),
    ExerciseGuide(
        "live-mix-check",
        about = listOf(
            w(
                "A song is like a pizza. The toppings are the singing, the instruments, the drums and the reverb. Reverb is the echo of a room, like in a church.",
                "Ein Lied ist wie eine Pizza. Der Belag sind der Gesang, die Instrumente, das Schlagzeug und der Hall. Hall ist das Echo eines Raums, wie in einer Kirche.",
            ),
            w(
                "Here the cook has taken too much or too little of one topping. Your job is to say which one.",
                "Hier hat der Koch von einer Zutat zu viel oder zu wenig genommen. Du sollst sagen, von welcher.",
            ),
        ),
        a = w("The song with everything in the right amount.", "Das Lied, in dem alles gut zusammenpasst."),
        b = w("The same song, but one part is too much or too little.", "Dasselbe Lied, aber ein Teil ist zu viel oder zu wenig."),
        steps = listOf(
            w("Read the answers first. They tell you whether to look for too much or for too little.", "Lies zuerst die Antworten. Sie verraten dir, ob du nach zu viel oder nach zu wenig suchst."),
            w("Listen to the singer. Do you understand every word without trying hard?", "Hör auf den Gesang. Verstehst du jedes Wort, ohne dich anzustrengen?"),
            w("Listen to the drums. Do they push the song, or do they poke you?", "Hör auf das Schlagzeug. Treibt es das Lied an, oder piekst es dich?"),
            w("Listen to guitar and bass. Do they carry the singer, or cover them?", "Hör auf Gitarre und Bass. Tragen sie den Gesang, oder verdecken sie ihn?"),
            w("Listen to the gap after a word or a hit. Is it empty, or does the sound hang on like in a church?", "Hör auf die Lücke nach einem Wort oder Schlag. Ist sie leer, oder hallt es wie in einer Kirche?"),
            w("Switch between {A} and {B}. Which of the four moved most?", "Schalte zwischen {A} und {B} um. Welches von den vieren hat sich am meisten bewegt?"),
        ),
        mistake = w(
            "Many people say the singer is too quiet when there is too much reverb. Both push the singer away. But only reverb blurs the ends of the words.",
            "Viele sagen, der Gesang ist zu leise, wenn eigentlich zu viel Hall da ist. Beides schiebt den Gesang weg. Aber nur der Hall lässt die Enden der Wörter verschwimmen.",
        ),
        improve = listOf(
            w("Take one part at a time and follow only that one for a few seconds.", "Nimm dir immer nur einen Teil vor und folge ihm ein paar Sekunden."),
            w("On level 6 and above you hear {A} only after your answer. Think of songs you know: how loud is the singer there?", "Ab Stufe 6 hörst du {A} erst nach deiner Antwort. Denk an Lieder, die du kennst: Wie laut ist dort der Gesang?"),
        ),
        experts = listOf(
            w(
                "Every version is matched in loudness, so raising one part lowers all the others a little. The answers to one question therefore all go the same way. The balance taught here puts vocals at -3, instruments at -5.5, drums at -7.5 and reverb at -14 LU against the whole mix. That is a common starting point and not a law: genres differ.",
                "Jede Fassung ist in der Lautheit angeglichen, darum senkt ein angehobener Teil alle anderen ein wenig ab. Die Antworten einer Frage gehen deshalb alle in dieselbe Richtung. Die Balance hier setzt den Gesang auf -3, die Instrumente auf -5,5, das Schlagzeug auf -7,5 und den Hall auf -14 LU gegenüber dem ganzen Mix. Das ist ein üblicher Ausgangspunkt und kein Gesetz: Jeder Stil ist anders.",
            ),
        ),
    ),
)

/** What moves with each fader of [MixBalanceExercise]; `ExerciseGuideTest` holds it to the channels of the bands. */
internal val FADER_SOUNDS: List<Pair<String, Words>> = listOf(
    "Kick" to w("The big drum on the floor, \"boom\"", "Die große Trommel am Boden, „bumm“"),
    "Snare" to w("The sharp drum in the middle, \"tack\"", "Die knallende Trommel in der Mitte, „tack“"),
    "Bass" to w("The deep guitar that goes along with the big drum", "Die tiefe Gitarre, die mit der großen Trommel mitgeht"),
    "Lead vocal" to w("The main singer", "Die Hauptstimme"),
    "Guitar" to w("The guitar", "Die Gitarre"),
    "Cymbals" to w("The metal plates of the drum kit, \"tss\"", "Die Metallscheiben am Schlagzeug, „tss“"),
    "Backing vocals" to w("The voices that sing along in the background", "Die Stimmen, die im Hintergrund mitsingen"),
    "Organ" to w("Long, soft notes that fill the background", "Lange, weiche Töne, die den Hintergrund füllen"),
    "Percussion" to w("Small shakers and drums that tick along", "Kleine Rasseln und Trommeln, die mitlaufen"),
)
