package com.upmixtrainer.training

import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.RECORDINGS

/**
 * Identity, version and the notices the application has to carry.
 *
 * Single-sourced here so the window title, the Help tab and the packaged
 * installer cannot disagree about what version this is.
 */
object AppInfo {

    const val NAME = "Acuity"

    /**
     * What the name means.
     *
     * "Acuity" is a real word, not an abbreviation: keenness of perception.
     * Auditory acuity is the standard term for the thing this application
     * trains, so the gloss is shown next to the name rather than a restatement
     * of the product category.
     */
    val TAGLINE = Words("Keenness of hearing", "Hörschärfe")

    /**
     * Semantic version, and the only place it is written: the build reads it
     * from this line for the packages. CHANGELOG.md tells what each one brought.
     *
     * New features raise the minor number, bug fixes alone the last one. Major
     * changes when saved statistics or settings stop being readable by
     * an older build, because that is the change a user actually feels.
     */
    const val VERSION = "1.6.0"

    const val AUTHOR = "Valentin Schmidtke"

    /** Shown wherever there is room for one line. */
    val CREDIT = Words("Designed by $AUTHOR", "Entworfen von $AUTHOR")

    val title: String get() = "$NAME $VERSION"

    /**
     * Every notice, in the order they should be read.
     *
     * Collected here so a new notice appears wherever notices are shown
     * without anyone having to remember a second place to add it.
     */
    val notices: List<Words>
        get() = listOf(
            INDEPENDENCE_NOTICE,
            HEARING_SAFETY_NOTICE,
            ACCURACY_NOTICE,
            MATERIAL_NOTICE,
            WARRANTY_NOTICE,
        )

    /**
     * The independence notice.
     *
     * This matters more than it looks. The application is modelled on the
     * published *description* of desktop critical-listening trainers, and on
     * standard audio engineering practice. No code, audio, artwork, screen
     * layout or scoring formula has been taken from any other product, and
     * saying so plainly is the honest position as well as the safe one.
     */
    val INDEPENDENCE_NOTICE = Words(
        "This is an independent implementation, written from functional descriptions and " +
            "from standard audio engineering practice. It contains no code, audio, artwork, " +
            "screen layouts or scoring formulas from any other product, and it is not " +
            "affiliated with, endorsed by or derived from any other trainer.",
        "Diese App ist eigenständig entstanden, nach Beschreibungen von Funktionen und nach " +
            "üblicher Praxis der Tontechnik. Sie enthält weder Code noch Ton, Bilder, " +
            "Bildschirmaufteilung oder Bewertungsformeln eines anderen Produkts. Sie ist mit " +
            "keinem anderen Trainer verbunden, von keinem empfohlen und von keinem abgeleitet.",
    )

    /**
     * The hearing-safety notice.
     *
     * A critical-listening tool encourages long sessions at a fixed level with
     * headphones on, which is precisely the exposure pattern that causes
     * permanent damage. It would be negligent to ship one without saying so.
     */
    val HEARING_SAFETY_NOTICE = Words(
        "Do not listen too loud. This app plays long tones and noise, often through headphones. " +
            "Loud sound for a long time damages your hearing, and that never heals. " +
            "Choose a comfortable volume during the calibration. Take a break about every " +
            "twenty minutes. Turn it down at once if anything is unpleasant.",
        "Hör nicht zu laut. Diese App spielt lange Töne und Rauschen, oft über Kopfhörer. " +
            "Lauter Klang über lange Zeit schadet deinem Gehör, und das heilt nie wieder. " +
            "Wähl beim Kalibrieren eine angenehme Lautstärke. Mach ungefähr alle zwanzig " +
            "Minuten eine Pause. Dreh sofort leiser, wenn etwas unangenehm ist.",
    )

    /** The limits of what the results mean. */
    val ACCURACY_NOTICE = Words(
        "Your score says how you did today, with this music and these headphones or speakers. " +
            "The calibration measures your ears and your headphones together and cannot tell " +
            "them apart. So it is not a hearing test and does not replace one. If you think that " +
            "you hear badly, see an ear doctor or an audiologist.",
        "Dein Ergebnis sagt, wie es heute lief, mit dieser Musik und diesen Kopfhörern oder Boxen. " +
            "Die Kalibrierung misst deine Ohren und deine Kopfhörer zusammen und kann sie nicht " +
            "trennen. Sie ist also kein Hörtest und ersetzt keinen. Wenn du glaubst, dass du " +
            "schlecht hörst, geh zum Ohrenarzt oder zu einem Hörakustiker.",
    )

    /** What the built-in tracks are, for every text that lists them. */
    val BUILT_IN_SET = Words(
        "speech, voice and guitar, a funk groove, two bands, an electronic track and a dense mix",
        "Sprache, Gesang mit Gitarre, ein Funk-Groove, zwei Bands, ein elektronisches Stück und ein dichter Mix",
    )

    /** Under "Music" in the preferences, as long as there is none. */
    val NO_OWN_SONGS = Words("Without songs of your own, the training plays the built-in ones: ", "Ohne eigene Lieder spielt das Training die eingebauten: ") +
        BUILT_IN_SET + "."

    /** Under "Language" in the preferences. */
    val LANGUAGE_HINT = Words("The whole app speaks the language you choose here.", "Die ganze App spricht die Sprache, die du hier wählst.")

    /** In place of the statistics, as long as there are none. */
    val NO_RESULTS = Words(
        "Nothing here yet. Practice does not count. Switch to Assessment when you want to see how good you are.",
        "Hier steht noch nichts. Üben zählt nicht mit. Wechsle zu Test, wenn du sehen willst, wie gut du bist.",
    )

    /** Under "Music" in the preferences. */
    val MUSIC_HINT = Words(
        "The songs that the training plays. Take songs you know well: then you notice at once when something is different.",
        "Die Lieder, die im Training laufen. Nimm Lieder, die du gut kennst: Dann merkst du sofort, wenn etwas anders ist.",
    )

    /** Under "Compensate loudness" in the preferences. */
    val LOUDNESS_HINT = Words(
        "Makes both versions equally loud, so that the volume does not give the answer away.",
        "Macht beide Fassungen gleich laut, damit die Lautstärke nicht die Antwort verrät.",
    )

    /** The licence of a track the listener has added. */
    const val OWN_FILE_LICENCE = "User-supplied file; rights are the user's responsibility"

    /** Material and licensing position. */
    val MATERIAL_NOTICE = Words(
        "The app contains ${RECORDINGS.size} short excerpts of real recordings and ${BandSong.values().size} songs " +
            "recorded on separate channels, all under licences that allow redistribution. They " +
            "are credited in the manual, under ${ABOUT_TITLE.en}. A track being free to download " +
            "does not make it free to redistribute, which is why there are no others. Any music " +
            "you add stays on your own device and is never sent anywhere.",
        "Die App enthält ${RECORDINGS.size} kurze Ausschnitte echter Aufnahmen und ${BandSong.values().size} Lieder " +
            "auf einzelnen Spuren, alle unter Lizenzen, die eine Weitergabe erlauben. Sie sind " +
            "im Handbuch aufgeführt, unter ${ABOUT_TITLE.de}. Was man kostenlos herunterladen darf, " +
            "darf man noch lange nicht weitergeben, darum sind es nicht mehr. Musik, die du " +
            "hinzufügst, bleibt auf deinem Gerät und wird nirgendwohin geschickt.",
    )

    val WARRANTY_NOTICE = Words(
        "Provided as is, without warranty of any kind. It is a training aid, not a " +
            "measurement instrument, and should not be relied upon for compliance, " +
            "certification or any decision where an error would matter.",
        "Die App wird ohne jede Gewährleistung bereitgestellt. Sie ist eine Übungshilfe und kein " +
            "Messgerät. Verlass dich nicht auf sie, wenn es um Vorschriften, Zertifizierungen " +
            "oder Entscheidungen geht, bei denen ein Fehler Folgen hätte.",
    )
}
