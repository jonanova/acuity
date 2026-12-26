package com.upmixtrainer.training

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
    const val TAGLINE = "Keenness of hearing"

    /**
     * Semantic version, and the only place it is written: the build reads it
     * from this line for the packages. CHANGELOG.md tells what each one brought.
     *
     * New features raise the minor number, bug fixes alone the last one. Major
     * changes when saved statistics or settings stop being readable by
     * an older build, because that is the change a user actually feels.
     */
    const val VERSION = "1.5.0"

    const val AUTHOR = "Valentin Schmidtke"

    /** Shown wherever there is room for one line. */
    const val CREDIT = "Designed by Valentin Schmidtke"

    val title: String get() = "$NAME $VERSION"

    /**
     * Every notice, in the order they should be read.
     *
     * Collected here so a new notice appears wherever notices are shown
     * without anyone having to remember a second place to add it.
     */
    val notices: List<String>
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
    const val INDEPENDENCE_NOTICE =
        "This is an independent implementation, written from functional descriptions and " +
            "from standard audio engineering practice. It contains no code, audio, artwork, " +
            "screen layouts or scoring formulas from any other product, and it is not " +
            "affiliated with, endorsed by or derived from any other trainer."

    /**
     * The hearing-safety notice.
     *
     * A critical-listening tool encourages long sessions at a fixed level with
     * headphones on, which is precisely the exposure pattern that causes
     * permanent damage. It would be negligent to ship one without saying so.
     */
    const val HEARING_SAFETY_NOTICE =
        "Listen at a moderate level. This application can produce continuous tones, noise " +
            "and resonances, and training sessions encourage long periods of concentrated " +
            "listening on headphones. Prolonged exposure to loud sound causes permanent " +
            "hearing damage. Set a comfortable level during calibration, take a break every " +
            "twenty minutes or so, and turn it down if anything is uncomfortable."

    /** The limits of what the results mean. */
    const val ACCURACY_NOTICE =
        "Scores describe how you did on this material, through this signal path, on this " +
            "day. The calibration measures what your setup and your ears can reach together " +
            "and cannot separate the two, so it is not a hearing test and is no substitute " +
            "for an audiological examination. If you suspect hearing loss, see an audiologist."

    /** What the built-in tracks are, for every text that lists them. */
    const val BUILT_IN_SET =
        "speech, voice and guitar, a funk groove, two bands, an electronic track and a dense mix"

    /** Under "Music" in the preferences. */
    const val MUSIC_HINT =
        "The tracks training plays. Use material you know well \u2014 the skill transfers through real mixes, not through test tones."

    /** Under "Compensate loudness" in the preferences. */
    const val LOUDNESS_HINT = "Train on timbre and space, not on which version is louder."

    /** The licence of a track the listener has added. */
    const val OWN_FILE_LICENCE = "User-supplied file; rights are the user's responsibility"

    /** Material and licensing position. */
    val MATERIAL_NOTICE =
        "The built-in set is ${RECORDINGS.size} short excerpts of real recordings, and ${BandSong.values().size} songs " +
            "recorded on separate channels, all under licences that allow redistribution. They are credited in the manual, under About and disclaimer. A " +
            "track being free to download does not make it free to redistribute, which is why " +
            "no others are bundled. Any audio you load stays on your own machine and is never " +
            "transmitted anywhere."

    const val WARRANTY_NOTICE =
        "Provided as is, without warranty of any kind. It is a training aid, not a " +
            "measurement instrument, and should not be relied upon for compliance, " +
            "certification or any decision where an error would matter."
}
