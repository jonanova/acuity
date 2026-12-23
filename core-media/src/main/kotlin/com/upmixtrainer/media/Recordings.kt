package com.upmixtrainer.media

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
    val title: String,
    val artist: String,
    val kind: MaterialKind,
    val difficulty: MaterialDifficulty,
    val licence: String,
    val licenceUrl: String,
    val sourceUrl: String,
)

private const val CC0 = "https://creativecommons.org/publicdomain/zero/1.0/"
private const val PUBLIC_DOMAIN = "https://creativecommons.org/publicdomain/mark/1.0/"
private const val CC_BY_3 = "https://creativecommons.org/licenses/by/3.0/"
private const val CC_BY_4 = "https://creativecommons.org/licenses/by/4.0/"
private const val FMA = "https://freemusicarchive.org/music"

/**
 * The bundled recordings, easiest first. The only place they are described: the
 * provider and the credits both read from here.
 */
val RECORDINGS: List<Recording> = listOf(
    Recording(
        externalId = BuiltInSignalProvider.SOLO_INSTRUMENT,
        file = "goldberg-variation-1.wav",
        channels = 2,
        durationMs = 28_610,
        title = "Piano: Goldberg Variation 1 (Bach)",
        artist = "Kimiko Ishizaka",
        kind = MaterialKind.SOLO_INSTRUMENT,
        difficulty = MaterialDifficulty.EASY,
        licence = "CC0 1.0",
        licenceUrl = CC0,
        sourceUrl = "$FMA/Kimiko_Ishizaka/The_Open_Goldberg_Variations/" +
            "KIMIKO_ISHIZAKA_-_Goldberg_Variations_BWV_988_-_02_-_Variatio_1_a_1_Clav__44k-24b/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.SPEECH,
        file = "psalm-23.wav",
        channels = 1,
        durationMs = 21_050,
        title = "Speech: Psalm 23 (World English Bible)",
        artist = "Stefan Schmelz, LibriVox",
        kind = MaterialKind.SPEECH,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "Public domain",
        licenceUrl = PUBLIC_DOMAIN,
        sourceUrl = "https://archive.org/details/psalms_selections_librivox",
    ),
    Recording(
        externalId = BuiltInSignalProvider.CHOIR,
        file = "agnus-dei-ii.wav",
        channels = 2,
        durationMs = 25_850,
        title = "Choir: Agnus Dei II (Animuccia)",
        artist = "The Tudor Consort",
        kind = MaterialKind.CHOIR,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "CC BY 3.0",
        licenceUrl = CC_BY_3,
        sourceUrl = "$FMA/The_Tudor_Consort/Giovanni_Animuccia_Missa_Victimae_Paschali_Laudes/" +
            "20_Agnus_Dei_II/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.FULL_BAND,
        file = "ready-for-the-king.wav",
        channels = 2,
        durationMs = 19_720,
        title = "Band: Ready For the King",
        artist = "Troy Sustarsic",
        kind = MaterialKind.FULL_BAND,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/troy-sustarsic/lord-youre-amazing/ready-for-the-king/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.FULL_BAND_2,
        file = "in-your-hands.wav",
        channels = 2,
        durationMs = 24_020,
        title = "Band: In Your Hands",
        artist = "Lee Wastler",
        kind = MaterialKind.FULL_BAND,
        difficulty = MaterialDifficulty.MEDIUM,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/lee-wastler/come-to-jesus/in-your-hands/",
    ),
    Recording(
        externalId = BuiltInSignalProvider.DENSE_MIX,
        file = "shout-of-praise.wav",
        channels = 2,
        durationMs = 17_350,
        title = "Dense mix: Shout Of Praise",
        artist = "Troy Sustarsic",
        kind = MaterialKind.DENSE_MIX,
        difficulty = MaterialDifficulty.HARD,
        licence = "CC BY 4.0",
        licenceUrl = CC_BY_4,
        sourceUrl = "$FMA/troy-sustarsic/lord-youre-amazing/shout-of-praise/",
    ),
)
