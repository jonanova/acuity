package com.upmixtrainer.training

import com.upmixtrainer.dsp.ChannelCheck
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BandChannel
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.RECORDINGS

/** A piece of manual content. */
sealed interface ManualBlock {
    data class Paragraph(val text: Words) : ManualBlock
    data class Heading(val text: Words) : ManualBlock
    data class Bullets(val items: List<Words>) : ManualBlock

    /** Things to do one after the other; shown with numbers. */
    data class Steps(val items: List<Words>) : ManualBlock

    /** Advice set apart from the surrounding prose. */
    data class Tip(val text: Words) : ManualBlock

    data class Table(val headers: List<Words>, val rows: List<List<Words>>) : ManualBlock

    /** Everything there is to read in this block. */
    val texts: List<Words>
        get() = when (this) {
            is Paragraph -> listOf(text)
            is Heading -> listOf(text)
            is Bullets -> items
            is Steps -> items
            is Tip -> listOf(text)
            is Table -> headers + rows.flatten()
        }
}

data class ManualSection(
    val id: String,
    val title: Words,
    val blocks: List<ManualBlock>,
)

/** Top-level grouping in the help navigation. */
data class ManualChapter(
    val title: Words,
    val sections: List<ManualSection>,
)

/**
 * The user manual, in every language of the app.
 *
 * Kept as structured data rather than a document so the app can display it, so
 * it can be tested for completeness against the category registry, and so it
 * cannot quietly fall out of date when a category changes.
 *
 * It is written for someone who has never been taught to listen. The pages of
 * the exercises are in [EXERCISE_GUIDES].
 */
object Manual {

    private fun p(en: String, de: String) = ManualBlock.Paragraph(Words(en, de))
    private fun h(en: String, de: String) = ManualBlock.Heading(Words(en, de))
    private fun b(vararg items: Words) = ManualBlock.Bullets(items.toList())
    private fun tip(en: String, de: String) = ManualBlock.Tip(Words(en, de))
    private fun w(en: String, de: String) = Words(en, de)

    private val gettingStarted = ManualSection(
        id = "getting-started",
        title = w("Getting started", "Erste Schritte"),
        blocks = listOf(
            p(
                "This app trains your ears. You hear a piece of music twice: once as it is, and once with something changed. " +
                    "You say what has changed. If you are often right, it gets harder. If not, it gets easier again.",
                "Diese App trainiert deine Ohren. Du hörst ein Stück Musik zweimal: einmal, wie es ist, und einmal mit einer Änderung. " +
                    "Du sagst, was sich geändert hat. Liegst du oft richtig, wird es schwerer. Wenn nicht, wird es wieder leichter.",
            ),
            h("Before you start", "Bevor du anfängst"),
            b(
                w(
                    "Use headphones with a cable if you have some. Wireless ones change the sound a little by themselves.",
                    "Nimm Kopfhörer mit Kabel, wenn du welche hast. Kabellose verändern den Klang ein wenig von selbst.",
                ),
                w(
                    "Do the channel check. You find it in Preferences. It tells you whether left and right really come out left and right.",
                    "Mach die Kanalprüfung. Du findest sie in den Einstellungen. Sie zeigt dir, ob links und rechts wirklich links und rechts ankommen.",
                ),
                w(
                    "Do the calibration there too. It measures which tones you can hear with your headphones. Then the app leaves out tones that you cannot hear, as long as at least ${ListeningProfile.MINIMUM_OPTIONS} answers are left.",
                    "Mach dort auch die Kalibrierung. Sie misst, welche Töne du mit deinen Kopfhörern hörst. Dann lässt die App Töne weg, die du nicht hören kannst, solange mindestens ${ListeningProfile.MINIMUM_OPTIONS} Antworten übrig bleiben.",
                ),
                w(
                    "Add five to ten songs that you know very well. If you know how a song sounds, you notice at once when something is different.",
                    "Füg fünf bis zehn Lieder hinzu, die du sehr gut kennst. Wenn du weißt, wie ein Lied klingt, merkst du sofort, wenn etwas anders ist.",
                ),
            ),
            tip(
                "Set the volume once so that it is comfortable, and then leave it alone. Every exercise can be done at that volume.",
                "Stell die Lautstärke einmal so ein, dass sie angenehm ist, und lass sie dann so. Jede Übung geht mit dieser Lautstärke.",
            ),
            h("Your first week", "Deine erste Woche"),
            p(
                "Start with Practice. Nothing is saved there, so you can try everything and make as many mistakes as you like. " +
                    "Switch to Assessment when you want to see in Progress how good you are.",
                "Fang mit Üben an. Dort wird nichts gespeichert. Du kannst also alles ausprobieren und so viele Fehler machen, wie du willst. " +
                    "Wechsle zu Test, wenn du unter Fortschritt sehen möchtest, wie gut du bist.",
            ),
            p(
                "Good exercises to begin with are Lowpass ID and Band ID. There you learn to tell deep, middle and high tones apart. " +
                    "You need that for many other exercises.",
                "Gut für den Anfang sind „Tiefpass erkennen“ und „Frequenzband erkennen“. Dort lernst du, tiefe, mittlere und hohe Töne zu unterscheiden. " +
                    "Das brauchst du für viele andere Übungen.",
            ),
        ),
    )

    private val howItWorks = ManualSection(
        id = "how-it-works",
        title = w("How the training works", "So läuft das Training"),
        blocks = listOf(
            h("The two buttons", "Die zwei Knöpfe"),
            p(
                "The first button plays the music as it is. The second one plays the changed version. " +
                    "When you switch, the music goes on at the same place. So the only thing that changes is the sound.",
                "Der erste Knopf spielt die Musik, wie sie ist. Der zweite spielt die veränderte Fassung. " +
                    "Wenn du umschaltest, läuft die Musik an derselben Stelle weiter. Es ändert sich also nur der Klang.",
            ),
            p(
                "After your answer you can also listen to the right answer and to your own. " +
                    "On Mac and Windows the space bar takes you from one button to the next.",
                "Nach deiner Antwort kannst du dir auch die richtige und deine eigene anhören. " +
                    "Auf Mac und Windows kommst du mit der Leertaste von einem Knopf zum nächsten.",
            ),
            tip(
                "Switch quickly and often. If you listen to one version for a long time, you forget how the other one sounded.",
                "Schalte schnell und oft um. Hörst du eine Fassung lange, vergisst du, wie die andere klang.",
            ),
            h("Levels", "Stufen"),
            p(
                "Most exercises have eight levels. If you are right three times in a row, you go up one level. " +
                    "If you are wrong twice in a row, you go down one. The bar under the level shows how far you are.",
                "Die meisten Übungen haben acht Stufen. Liegst du dreimal hintereinander richtig, steigst du eine Stufe auf. " +
                    "Liegst du zweimal hintereinander falsch, gehst du eine zurück. Der Balken unter der Stufe zeigt, wie weit du bist.",
            ),
            p(
                "Every exercise has its own level. In an Assessment every new level is saved at once, even if you then close the app in the middle.",
                "Jede Übung hat ihre eigene Stufe. Beim Test wird jede neue Stufe sofort gespeichert, auch wenn du die App danach mittendrin schließt.",
            ),
            h("Practice and Assessment", "Üben und Test"),
            ManualBlock.Table(
                headers = listOf(Words.NONE, TrainingMode.PRACTICE.displayName, TrainingMode.TEST.displayName),
                rows = listOf(
                    listOf(w("Shows whether you were right", "Zeigt, ob du richtig lagst"), YES, YES),
                    listOf(w("Gets harder or easier", "Wird schwerer oder leichter"), YES, YES),
                    listOf(w("Helps you after a mistake", "Hilft dir nach einem Fehler"), YES, YES),
                    listOf(w("Counts in Progress", "Zählt unter Fortschritt"), NO, YES),
                    listOf(w("Saves your level", "Speichert deine Stufe"), NO, YES),
                ),
            ),
            h("Mixed and Focus", "Gemischt und Fokus"),
            p(
                "Mixed changes the exercise after seven to ten questions. That is harder, and it is meant to be: " +
                    "you have to find out again and again what to listen for. Choose Focus if you want to practise one single exercise.",
                "Gemischt wechselt die Übung nach sieben bis zehn Fragen. Das ist schwerer, und das ist Absicht: " +
                    "Du musst immer wieder neu herausfinden, worauf du achten sollst. Wähl Fokus, wenn du nur eine Übung üben willst.",
            ),
            h("Why both are equally loud", "Warum beides gleich laut ist"),
            p(
                "When something gets louder, everybody notices, and it often seems better. That would give the answer away. " +
                    "So the app makes both versions equally loud. Leave Compensate loudness switched on in Preferences.",
                "Wenn etwas lauter wird, merkt das jeder, und oft klingt es besser. Das würde die Antwort verraten. " +
                    "Darum macht die App beide Fassungen gleich laut. Lass „Lautstärke ausgleichen“ in den Einstellungen an.",
            ),
        ),
    )

    private val YES get() = Words("Yes", "Ja")
    private val NO get() = Words("No", "Nein")

    private val learningFrequencies = ManualSection(
        id = "learning-frequencies",
        title = w("Learning to hear frequencies", "Frequenzen hören lernen"),
        blocks = listOf(
            ManualBlock.Paragraph(
                w(
                    "A tone can be deep like thunder or high like the song of a bird. There is a number for that, the frequency. ",
                    "Ein Ton kann tief sein wie Donner oder hoch wie Vogelgesang. Dafür gibt es eine Zahl, die Frequenz. ",
                ) + HERTZ,
            ),
            p(
                "Almost everybody finds this hard at first, and almost everybody can learn it. You already hear the tones. " +
                    "You only have to learn their names, like the words of a new language.",
                "Fast alle finden das am Anfang schwer, und fast alle können es lernen. Du hörst die Töne ja schon. " +
                    "Du musst nur ihre Namen lernen, wie Wörter in einer neuen Sprache.",
            ),
            h("Start with three tones", "Fang mit drei Tönen an"),
            ManualBlock.Table(
                headers = listOf(w("Tone", "Ton"), w("What it feels like", "Wie es sich anfühlt"), w("Where you know it from", "Woher du es kennst")),
                rows = listOf(
                    listOf(Words.same("100 Hz"), w("Deep, you nearly feel it in your belly", "Tief, du spürst es fast im Bauch"), w("Bass drum, bass guitar", "Basstrommel, Bassgitarre")),
                    listOf(Words.same("1 kHz"), w("The middle, plain and a bit like a beep", "Die Mitte, schlicht und ein bisschen wie ein Piepton"), w("The \"beep\" over a bad word on television", "Der „Piep“ über einem Schimpfwort im Fernsehen")),
                    listOf(Words.same("10 kHz"), w("Very high, glittering", "Sehr hoch, glitzernd"), w("Cymbals, the end of a sharp \"s\"", "Becken, das Ende von einem scharfen „s“")),
                ),
            ),
            p(
                "When you know these three, learn the ones in between: 200 Hz, 400 Hz, 2 kHz and 4 kHz. " +
                    "When the number doubles, that is an octave. It is the step from the first \"do\" to the next \"do\" when you sing a scale.",
                "Wenn du diese drei kennst, lern die dazwischen: 200 Hz, 400 Hz, 2 kHz und 4 kHz. " +
                    "Wird die Zahl doppelt so groß, ist das eine Oktave. Das ist der Schritt vom ersten „do“ zum nächsten „do“, wenn du die Tonleiter singst.",
            ),
            h("Remember them by instruments", "Merk sie dir über Instrumente"),
            p(
                "You know what a bass drum and a cymbal sound like. So it is easier to remember tones by instruments than by numbers.",
                "Du weißt, wie eine Basstrommel und ein Becken klingen. Darum merkst du dir Töne leichter über Instrumente als über Zahlen.",
            ),
            ManualBlock.Table(
                headers = listOf(w("Range", "Bereich"), w("Louder (boost)", "Lauter"), w("Quieter (cut)", "Leiser"), w("You hear it in", "Du hörst es bei")),
                rows = FrequencyCharacter.bands.map { listOf(it.range, it.boosted, it.cut, it.livesIn).map(::sentenceCase) },
            ),
            tip(
                "Learn both: how a part sounds when it is louder, and how it sounds when it is quieter. Quieter is harder to hear.",
                "Lern beides: wie ein Teil klingt, wenn er lauter ist, und wie er klingt, wenn er leiser ist. Leiser hört man schwerer.",
            ),
            h("Three tricks that help", "Drei Tricks, die helfen"),
            b(
                w(
                    "Start with the big differences. Stay on level 1 until you know it at once. The small differences come later.",
                    "Fang mit den großen Unterschieden an. Bleib auf Stufe 1, bis du sie sofort erkennst. Die kleinen kommen später.",
                ),
                w(
                    "Hum along. If you can hum the tone that has changed, you can find it in the answers.",
                    "Summ mit. Wenn du den Ton summen kannst, der sich geändert hat, findest du ihn auch in den Antworten.",
                ),
                w(
                    "First say a word, then look at the answers. Boomy? Boxy? Sharp? So you listen first and guess less.",
                    "Sag erst ein Wort, dann schau auf die Antworten. Wummernd? Kastig? Scharf? So hörst du erst hin und rätst weniger.",
                ),
            ),
            tip(
                "Twenty minutes with a fresh head are better than two hours when you are tired. Tired ears only guess.",
                "Zwanzig Minuten mit wachem Kopf sind besser als zwei Stunden, wenn du müde bist. Müde Ohren raten nur noch.",
            ),
        ),
    )

    private val learningSpace = ManualSection(
        id = "learning-space",
        title = w("Learning to hear space", "Raum hören lernen"),
        blocks = listOf(
            p(
                "You have two ears. That is how you know where a sound comes from. Some exercises play with that: " +
                    "they move the sound to one side, make one side late, or make everything narrow or wide.",
                "Du hast zwei Ohren. Darum weißt du, woher ein Klang kommt. Manche Übungen spielen damit: " +
                    "Sie rücken den Klang zur Seite, lassen eine Seite später kommen oder machen alles schmal oder breit.",
            ),
            ManualBlock.Paragraph(
                w(
                    "For that, left and right must really come out left and right. ",
                    "Dafür müssen links und rechts wirklich links und rechts ankommen. ",
                ) + CHANNELS_FIRST,
            ),
            h("What to listen for", "Worauf du achten sollst"),
            b(
                w(
                    "Find the middle first. Most of the time the singer is there. Then ask: where does the singer go?",
                    "Such zuerst die Mitte. Dort ist meistens der Gesang. Dann frag dich: Wohin geht er?",
                ),
                w(
                    "Follow one single thing and not the whole song.",
                    "Folge nur einer Sache und nicht dem ganzen Lied.",
                ),
                w(
                    "To hear whether it is wide or narrow, listen to the edges on the far left and right, not to the middle.",
                    "Willst du hören, ob es breit oder schmal ist, hör auf die Ränder ganz links und rechts, nicht auf die Mitte.",
                ),
                w(
                    "If one side is late, the sound goes to the other side, the one that is first.",
                    "Kommt eine Seite zu spät, geht der Klang zur anderen Seite, zu der, die zuerst kommt.",
                ),
            ),
            tip(
                "If one side is only a tiny bit late, there is no echo at all. The sound only leans to one side.",
                "Ist eine Seite nur ganz wenig zu spät, gibt es gar kein Echo. Der Klang neigt sich nur zu einer Seite.",
            ),
            p(
                "Perhaps one of your ears hears better than the other. Then these exercises are harder for you. That is not your fault.",
                "Vielleicht hört eins deiner Ohren besser als das andere. Dann sind diese Übungen für dich schwerer. Dafür kannst du nichts.",
            ),
        ),
    )

    private val learningDynamics = ManualSection(
        id = "learning-dynamics",
        title = w("Learning to hear loud and quiet", "Laut und leise hören lernen"),
        blocks = listOf(
            p(
                "Music has loud moments and quiet moments. A compressor is a machine that makes the difference between them smaller. " +
                    "It works as if somebody turned the volume down at every loud hit, and up again right after it.",
                "Musik hat laute und leise Momente. Ein Kompressor ist eine Maschine, die den Unterschied zwischen ihnen kleiner macht. " +
                    "Er arbeitet, als würde jemand bei jedem lauten Schlag leiser drehen und gleich danach wieder lauter.",
            ),
            h("Listen between the hits", "Hör zwischen die Schläge"),
            p(
                "The hit itself sounds nearly the same. The clue comes right after it. There the quiet sounds suddenly get louder: " +
                    "a bit of guitar, a breath, the echo of the room.",
                "Der Schlag selbst klingt fast gleich. Der Hinweis kommt gleich danach. Dort werden die leisen Töne plötzlich lauter: " +
                    "ein Rest Gitarre, ein Atmen, der Hall.",
            ),
            b(
                w(
                    "Find a place with clear hits and gaps, such as drums.",
                    "Such eine Stelle mit klaren Schlägen und Lücken, zum Beispiel ein Schlagzeug.",
                ),
                w(
                    "Look at how far a hit sticks out from the rest. The more it is pressed, the less it sticks out.",
                    "Achte darauf, wie weit ein Schlag aus dem Rest herausragt. Je stärker gedrückt wird, desto weniger ragt er heraus.",
                ),
                w(
                    "If it is pressed very strongly, the music seems to breathe in and out.",
                    "Wird sehr stark gedrückt, scheint die Musik ein- und auszuatmen.",
                ),
            ),
            tip(
                "Do not ask which one is louder. Both are equally loud.",
                "Frag nicht, was lauter ist. Beide sind gleich laut.",
            ),
        ),
    )

    private fun guideSection(guide: ExerciseGuide): ManualSection {
        val entry = CategoryRegistry.entry(guide.categoryId)
        val exercise = CategoryRegistry.exercise(guide.categoryId)
        fun named(text: Words) = Instructions.named(text, exercise)

        val first = exercise.levels.first()
        val sounds = AnswerSounds.of(exercise)

        val blocks = mutableListOf<ManualBlock>()
        blocks += h("What is this about?", "Worum geht es?")
        blocks += guide.about.map { ManualBlock.Paragraph(named(it)) }

        blocks += h("What you hear", "Was du hörst")
        blocks += b(
            named(Words("{A}: ", "{A}: ") + guide.a),
            named(Words("{B}: ", "{B}: ") + guide.b),
            when {
                exercise.asksAboutLoudness -> w("Here you have to listen to how loud it is.", "Hier geht es wirklich darum, wie laut es ist.")
                exercise.taskTypeFor(first) == TaskType.MATCH -> w(
                    "There are no answers to choose from here. You move something yourself.",
                    "Hier gibt es keine Antworten zum Auswählen. Du schiebst selbst.",
                )
                else -> w(
                    "Both are equally loud. So the volume does not give you the answer.",
                    "Beide sind gleich laut. Die Lautstärke verrät dir also nichts.",
                )
            },
        )

        blocks += h("What to listen for", "Worauf du achten sollst")
        blocks += ManualBlock.Steps(guide.steps.map(::named))

        blocks += if (sounds.isEmpty()) h("What the faders do", "Was die Fader machen") else h("What the answers mean", "Was die Antworten bedeuten")
        if (guide.aboutAnswers.isNotEmpty()) blocks += ManualBlock.Paragraph(named(guide.aboutAnswers))
        blocks += if (sounds.isEmpty()) {
            ManualBlock.Table(
                headers = listOf(Words.same("Fader"), w("What it moves", "Was er bewegt")),
                rows = FADER_SOUNDS.map { (name, sound) -> listOf(BandChannel.labelOf(name), sound) },
            )
        } else {
            ManualBlock.Table(
                headers = listOf(w("Answer", "Antwort"), w("What it sounds like", "So klingt es")),
                rows = sounds.map { listOf(it.label, it.sound) },
            )
        }

        blocks += h("The usual mistake", "Der häufigste Fehler")
        blocks += ManualBlock.Paragraph(named(guide.mistake))

        blocks += h("How to improve", "So wirst du besser")
        blocks += ManualBlock.Bullets(guide.improve.map(::named))

        blocks += h("The levels", "Die Stufen")
        blocks += ManualBlock.Paragraph(levelsOf(exercise))

        blocks += h(EXPERTS.en, EXPERTS.de)
        blocks += guide.experts.map { ManualBlock.Paragraph(named(it)) }

        return ManualSection(
            id = "category-${guide.categoryId}",
            title = entry.workingTitle,
            blocks = blocks,
        )
    }

    /** From here on a page of an exercise is for people who mix. */
    internal val EXPERTS = Words("For experts", "Für Profis")

    /** Read from the exercise itself, so the manual cannot drift from the ladder it describes. */
    private fun levelsOf(exercise: Exercise): Words {
        val first = exercise.levels.first()
        val last = exercise.levels.last()
        val range = Words(
            "There are ${exercise.levels.size} levels. Level 1 is \"${first.name.en}\", level ${last.level} is \"${last.name.en}\".",
            "Es gibt ${exercise.levels.size} Stufen. Stufe 1 heißt „${first.name.de}“, Stufe ${last.level} heißt „${last.name.de}“.",
        )
        val whichOne = exercise.levels.firstOrNull { exercise.taskTypeFor(it) == TaskType.DISCRIMINATE } ?: return range
        return range + Words(
            " From level ${whichOne.level} on, the change is so small that the question is a different one: which of the two has it, 1 or 2?",
            " Ab Stufe ${whichOne.level} ist die Änderung so klein, dass du etwas anderes gefragt wirst: Welche von beiden Fassungen hat sie, 1 oder 2?",
        )
    }

    private val aboutMaterial = ManualSection(
        id = "material",
        title = w("Choosing music", "Musik auswählen"),
        blocks = listOf(
            p(
                "The app comes with ${RECORDINGS.size} short pieces of real recordings: ${AppInfo.BUILT_IN_SET.en}. So you can start at once.",
                "Die App bringt ${RECORDINGS.size} kurze Stücke aus echten Aufnahmen mit: ${AppInfo.BUILT_IN_SET.de}. So kannst du sofort anfangen.",
            ),
            h("Use your own music", "Nimm deine eigene Musik"),
            p(
                "It works even better with five to ten songs that you know by heart. You notice a change only if you know how the song really sounds.",
                "Noch besser geht es mit fünf bis zehn Liedern, die du auswendig kennst. Du merkst eine Änderung nur, wenn du weißt, wie das Lied wirklich klingt.",
            ),
            b(
                w(
                    "Take songs that you have heard very often. Whether experts think they are well recorded does not matter.",
                    "Nimm Lieder, die du sehr oft gehört hast. Ob Fachleute die Aufnahme gut finden, ist egal.",
                ),
                w(
                    "Mix them: something with few instruments, something with many, something with a singer.",
                    "Misch sie: etwas mit wenigen Instrumenten, etwas mit vielen, etwas mit Gesang.",
                ),
                w(
                    "Do not take fewer than five. Otherwise you soon know the places by heart and not the sound.",
                    "Nimm nicht weniger als fünf. Sonst kennst du bald die Stellen auswendig und nicht den Klang.",
                ),
            ),
            h("Which track a question uses", "Welches Lied eine Frage nimmt"),
            p(
                "Each question picks a song at random. Your own songs are used for every exercise except Mix balance and Mix check. " +
                    "Those two need a band whose instruments were recorded one by one. " +
                    "From the built-in songs, each exercise takes only those that fit. Noise and hum come with speech or with voice and guitar, " +
                    "because these have quiet moments. Width never comes with a mono recording, because there is no left and right in it.",
                "Jede Frage nimmt ein zufälliges Lied. Deine eigenen Lieder kommen in jeder Übung vor, außer bei „Mix ausbalancieren“ und „Mix-Check“. " +
                    "Diese beiden brauchen eine Band, deren Instrumente einzeln aufgenommen wurden. " +
                    "Von den eingebauten Liedern nimmt jede Übung nur die, die passen. Rauschen und Brummen kommen mit Sprache oder mit Gesang und Gitarre, " +
                    "weil es dort leise Stellen gibt. Die Breite kommt nie mit einer Mono-Aufnahme, weil es darin kein Links und Rechts gibt.",
            ),
            h("Where a question starts in a track", "Wo eine Frage im Lied anfängt"),
            p(
                "The app looks for a place in the song where you can really hear the change. High tones, for example, " +
                    "can only go missing where there are some.",
                "Die App sucht im Lied eine Stelle, an der du die Änderung wirklich hören kannst. Hohe Töne zum Beispiel " +
                    "können nur dort fehlen, wo es welche gibt.",
            ),
            h("Who owns the music", "Wem die Musik gehört"),
            p(
                "The people who made the built-in recordings allow everybody to pass them on. Their names are under About and disclaimer. " +
                    "Most music may be listened to but not passed on, so there is no more of it in the app. " +
                    "Songs that you add stay on your device.",
                "Wer die eingebauten Aufnahmen gemacht hat, erlaubt allen, sie weiterzugeben. Die Namen stehen unter Über die App und Hinweise. " +
                    "Die meiste Musik darf man hören, aber nicht weitergeben. Darum ist nicht mehr davon in der App. " +
                    "Lieder, die du hinzufügst, bleiben auf deinem Gerät.",
            ),
        ),
    )

    private val troubleshooting = ManualSection(
        id = "troubleshooting",
        title = w("When something seems wrong", "Wenn etwas nicht stimmt"),
        blocks = listOf(
            h("Both versions sound the same", "Beide Fassungen klingen gleich"),
            p(
                "On the high levels they nearly do. That is the exercise. If it happens on level 1, do the channel check in Preferences. " +
                    "Perhaps left and right are being mixed together.",
                "Auf den hohen Stufen ist das fast so. Genau das ist die Übung. Passiert es auf Stufe 1, mach die Kanalprüfung in den Einstellungen. " +
                    "Vielleicht werden links und rechts zusammengemischt.",
            ),
            h("The sound does not move to the side", "Der Klang rückt nicht zur Seite"),
            p(
                "Then something mixes left and right together after the app. Try \"${CHANNEL_CHECK.en}\" in the channel check: " +
                    "it should sound wide. If it nearly disappears, that is the reason. " +
                    "On an Android phone it can be the setting Mono audio. It is in the settings of the phone, under Accessibility.",
                "Dann mischt etwas hinter der App links und rechts zusammen. Probier „${CHANNEL_CHECK.de}“ in der Kanalprüfung aus: " +
                    "Das sollte breit klingen. Verschwindet es fast, ist das der Grund. " +
                    "Auf einem Android-Handy kann es die Einstellung Mono-Audio sein. Sie steht in den Einstellungen vom Handy unter Bedienungshilfen.",
            ),
            h("I cannot hear the highest tones", "Ich höre die höchsten Töne nicht"),
            p(
                "Many people do not hear the highest ones, and the older they get, the more are missing. " +
                    "Do the calibration in Preferences. After it, the app no longer asks you about those tones.",
                "Viele Menschen hören die höchsten nicht, und je älter sie werden, desto mehr fehlen. " +
                    "Mach die Kalibrierung in den Einstellungen. Danach fragt dich die App nicht mehr nach diesen Tönen.",
            ),
            h("I suddenly make more mistakes", "Ich mache plötzlich mehr Fehler"),
            p(
                "Look whether you have gone up a level. Then the questions are harder, and more mistakes are normal. " +
                    "Progress shows for every level how often you were right.",
                "Schau, ob du eine Stufe aufgestiegen bist. Dann sind die Fragen schwerer, und mehr Fehler sind normal. " +
                    "Unter Fortschritt siehst du für jede Stufe, wie oft du richtig lagst.",
            ),
            h("I just want to try things out", "Ich will nur etwas ausprobieren"),
            p("Switch to Practice. Nothing is saved there.", "Wechsle zu Üben. Dort wird nichts gespeichert."),
        ),
    )

    private val CHANNEL_CHECK get() = ChannelCheck.OUT_OF_PHASE.label

    private val about = ManualSection(
        id = "about",
        title = ABOUT_TITLE,
        blocks = listOf(
            p("${AppInfo.NAME}, version ${AppInfo.VERSION}.", "${AppInfo.NAME}, Version ${AppInfo.VERSION}."),
            ManualBlock.Paragraph(AppInfo.CREDIT),
            h("Independence", "Unabhängigkeit"),
            ManualBlock.Paragraph(AppInfo.INDEPENDENCE_NOTICE),
            h("Protect your ears", "Schütz deine Ohren"),
            ManualBlock.Paragraph(AppInfo.HEARING_SAFETY_NOTICE),
            tip(
                "Do you want to turn it up because you hear no difference? Take a break instead. Tired ears need more and more volume, " +
                    "and that harms them.",
                "Möchtest du lauter drehen, weil du keinen Unterschied hörst? Mach lieber eine Pause. Müde Ohren brauchen immer mehr Lautstärke, " +
                    "und das schadet ihnen.",
            ),
            h("What the scores mean", "Was die Ergebnisse bedeuten"),
            ManualBlock.Paragraph(AppInfo.ACCURACY_NOTICE),
            h("Music and privacy", "Musik und Datenschutz"),
            ManualBlock.Paragraph(AppInfo.MATERIAL_NOTICE),
            p(
                "The recordings are short excerpts, converted to 48 kHz and set to the same loudness. The artists do not endorse this app.",
                "Die Aufnahmen sind kurze Ausschnitte, in 48 kHz umgewandelt und auf gleiche Lautstärke gebracht. Die Künstler haben mit dieser App nichts zu tun.",
            ),
            ManualBlock.Bullets(
                RECORDINGS.map {
                    credit(it.title, it.artist, Words.NONE, it.licence, it.licenceUrl, it.sourceUrl)
                } + BandSong.values().map {
                    credit(Words.same(it.title), it.artist, w(", on separate channels", ", auf einzelnen Spuren"), it.licence, it.licenceUrl, it.sourceUrl)
                },
            ),
            p(
                "Mix balance and Mix check use passages of the last ${BandSong.values().size} songs, cut into loops, " +
                    "and mix them anew. The passages and mixes of ${BandSong.MIX_TAPE.title} are under the same licence.",
                "„Mix ausbalancieren“ und „Mix-Check“ nehmen Stellen aus den letzten ${BandSong.values().size} Liedern, schneiden sie zu Schleifen " +
                    "und mischen sie neu. Die Stellen und Mischungen von ${BandSong.MIX_TAPE.title} stehen unter derselben Lizenz.",
            ),
            h("Warranty", "Gewährleistung"),
            ManualBlock.Paragraph(AppInfo.WARRANTY_NOTICE),
        ),
    )

    private fun credit(title: Words, artist: String, how: Words, licence: String, licenceUrl: String, sourceUrl: String) = Words(
        "${title.en}, by $artist${how.en}. Licence: $licence ($licenceUrl). Source: $sourceUrl",
        "${title.de}, von $artist${how.de}. Lizenz: $licence ($licenceUrl). Quelle: $sourceUrl",
    )

    private fun sentenceCase(text: Words) =
        Words(text.en.replaceFirstChar(Char::uppercase), text.de.replaceFirstChar(Char::uppercase))

    /** The manual, in reading order. */
    val chapters: List<ManualChapter> by lazy {
        listOf(
            ManualChapter(
                title = w("Start here", "Hier geht es los"),
                sections = listOf(gettingStarted, howItWorks, aboutMaterial),
            ),
            ManualChapter(
                title = w("Learning to listen", "Hören lernen"),
                sections = listOf(learningFrequencies, learningSpace, learningDynamics),
            ),
            ManualChapter(
                title = w("The exercises", "Die Übungen"),
                sections = EXERCISE_GUIDES.map(::guideSection),
            ),
            ManualChapter(
                title = w("Help", "Hilfe"),
                sections = listOf(troubleshooting, about),
            ),
        )
    }

    val sections: List<ManualSection> by lazy { chapters.flatMap { it.sections } }

    fun section(id: String): ManualSection? = sections.firstOrNull { it.id == id }

    /** The manual page for a category, used by the in-session help button. */
    fun forCategory(categoryId: String): ManualSection? = section("category-$categoryId")

    /** Category ids that have written guidance. */
    val documentedCategories: Set<String> = EXERCISE_GUIDES.map { it.categoryId }.toSet()
}

/** The manual page with the credits; the notices point there by its name. */
internal val ABOUT_TITLE = Words("About and disclaimer", "Über die App und Hinweise")
