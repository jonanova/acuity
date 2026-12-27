package com.upmixtrainer.media

import com.upmixtrainer.language.Words

/**
 * One recording that ships with the app, with everything its licence asks us to
 * say about it.
 *
 * [durationMs] and [channels] describe the bundled file, which a test holds
 * them to, so that listing the tracks does not mean reading them.
 */
data class Recording(
    val externalId: String,
    val file: String,
    val channels: Int,
    val durationMs: Long,
    val title: Words,
    val artist: String,
    val kind: MaterialKind,
    val difficulty: MaterialDifficulty,
    val licence: String,
    val licenceUrl: String,
    val sourceUrl: String,
)

private const val CC0 = "https://creativecommons.org/publicdomain/zero/1.0/"
private const val PUBLIC_DOMAIN = "https://creativecommons.org/publicdomain/mark/1.0/"
private const val CC_BY_4 = "https://creativecommons.org/licenses/by/4.0/"
private const val FMA = "https://freemusicarchive.org/music"

/**
 * The bundled recordings, easiest first. The only place they are described: the
 * provider and the credits both read from here.
 */
val RECORDINGS: List<Recording> = listOf(
    Recording(
        externalId = BuiltInSignalProvider.GROOVE,
        file = "fender-funk.wav",
        channels = 2,
        durationMs = 19_440,
        title = Words.same("Groove: Fender Funk"),
        artist = "Mr Smith",
        kind = MaterialKind.FULL_BAND,
        difficulty = MaterialDifficulty.EASY,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/mr-smith/fever-dreams-1/fender-funk/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.VOICE_AND_GUITAR,
        file = "aimless.wav",
        channels = 2,
        durationMs = 18_880,
        title = Words("Voice and guitar: Aimless", "Gesang und Gitarre: Aimless"),
        artist = "Josh Woodward",
        kind = MaterialKind.VOICE_AND_GUITAR,
        difficulty = MaterialDifficulty.EASY,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/Josh_Woodward/Addressed_to_the_Stars_1995/" +
            "JoshWoodward-AttS-11-Aimless_1497/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.SPEECH,
        file = "psalm-23.wav",
        channels = 1,
        durationMs = 21_050,
        title = Words("Speech: Psalm 23 (World English Bible)", "Sprache: Psalm 23 (World English Bible)"),
        artist = "Stefan Schmelz, LibriVox",
        kind = MaterialKind.SPEECH,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "Public domain",
        licenceUrl = PUBLIC_DOMAIN,
        sourceUrl = "https://archive.org/details/psalms_selections_librivox",
    ),
    Recording(
        externalId = BuiltInSignalProvider.FULL_BAND,
        file = "ready-for-the-king.wav",
        channels = 2,
        durationMs = 19_720,
        title = Words.same("Band: Ready For the King"),
        artist = "Troy Sustarsic",
        kind = MaterialKind.FULL_BAND,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/troy-sustarsic/lord-youre-amazing/ready-for-the-king/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.FULL_BAND_2,
        file = "love-and-grace.wav",
        channels = 2,
        durationMs = 20_050,
        title = Words.same("Band: Love and Grace"),
        artist = "PlayingOutside",
        kind = MaterialKind.FULL_BAND,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/playingoutside/i-will-rise/love-and-grace/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.ELECTRONIC,
        file = "macht-hoch-die-tur.wav",
        channels = 2,
        durationMs = 22_550,
        title = Words("Electronic: Macht Hoch die Tür", "Elektronisch: Macht Hoch die Tür"),
        artist = "Timo Versemann",
        kind = MaterialKind.ELECTRONIC,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "CC0 1.0",
        licenceUrl = CC0,
        sourceUrl = "$FMA/timoversemann/goodbye-golgatha/macht-hoch-die-tur/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.DENSE_MIX,
        file = "shout-of-praise.wav",
        channels = 2,
        durationMs = 17_350,
        title = Words("Dense mix: Shout Of Praise", "Dichter Mix: Shout Of Praise"),
        artist = "Troy Sustarsic",
        kind = MaterialKind.DENSE_MIX,
        difficulty = MaterialDifficulty.HARD,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/troy-sustarsic/lord-youre-amazing/shout-of-praise/",
    ),
)
