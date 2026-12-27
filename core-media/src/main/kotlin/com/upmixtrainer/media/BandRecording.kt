package com.upmixtrainer.media

import com.upmixtrainer.dsp.StemMixSource
import com.upmixtrainer.language.Words
import kotlin.random.Random

/** One channel of a band: its [name] in the code, where it sits, and how loud it is in the band's own mix. */
class BandChannel(val name: String, val file: String, val pan: Double, val levelDb: Double) {
    /** What stands beside its fader. */
    val label: Words get() = labelOf(name)

    companion object {
        /** Those not listed here have the same name in every language. */
        private val LABELS = listOf(
            Words("Lead vocal", "Gesang"),
            Words("Backing vocals", "Chor"),
            Words("Guitar", "Gitarre"),
            Words("Cymbals", "Becken"),
            Words("Organ", "Orgel"),
        ).associateBy { it.en }

        fun labelOf(name: String): Words = LABELS[name] ?: Words.same(name)
    }
}

/**
 * A song with every channel in a file of its own.
 *
 * Every channel has about the same average level in its files, so
 * [BandChannel.levelDb] is how loud it is within the mix.
 */
enum class BandSong(
    val title: String,
    val artist: String,
    val licence: String,
    val licenceUrl: String,
    val sourceUrl: String,
    val folder: String,
    /** In the order the faders appear: what is easiest to tell apart comes first. */
    val channels: List<BandChannel>,
) {
    /** The levels are the balance that comes closest to the band's finished mix, 1.6 dB off on average. */
    MIX_TAPE(
        "Mix tape", "Jim's Big Ego",
        "CC BY-SA 1.0", "https://creativecommons.org/licenses/by-sa/1.0/", "https://zenodo.org/records/4064926",
        "mix-tape",
        listOf(
            BandChannel("Kick", "kick", 0.0, -5.5),
            BandChannel("Snare", "snare", 0.0, -12.1),
            BandChannel("Bass", "bass", 0.0, -5.2),
            BandChannel("Lead vocal", "lead-vocal", 0.0, -7.4),
            BandChannel("Guitar", "guitar", 0.45, -8.7),
            // The two microphones above the drum kit, in stereo.
            BandChannel("Cymbals", "cymbals", 0.0, -16.3),
            BandChannel("Backing vocals", "backing-vocals", 0.0, -18.1),
        ),
    ),

    // The other three come as they sit in the band's own mix, without its reverb. Their levels are measured.
    EXTRAORDINARY(
        "Extraordinary", "Tom McKenzie",
        "CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/", "https://zenodo.org/records/19683001",
        "extraordinary",
        listOf(
            BandChannel("Kick", "kick", 0.0, -7.1),
            BandChannel("Snare", "snare", 0.0, -11.9),
            BandChannel("Bass", "bass", 0.0, -6.6),
            BandChannel("Lead vocal", "lead-vocal", 0.0, -4.7),
            BandChannel("Guitar", "guitar", 0.0, -9.4),
            BandChannel("Cymbals", "cymbals", 0.0, -18.8),
            BandChannel("Backing vocals", "backing-vocals", 0.0, -12.9),
        ),
    ),
    AN_EVENING_TO_MYSELF(
        "An Evening To Myself", "Tom McKenzie",
        "CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/", "https://zenodo.org/records/19683001",
        "an-evening-to-myself",
        listOf(
            BandChannel("Kick", "kick", 0.0, -8.3),
            BandChannel("Snare", "snare", 0.0, -13.5),
            BandChannel("Bass", "bass", 0.0, -5.7),
            BandChannel("Lead vocal", "lead-vocal", 0.0, -5.3),
            BandChannel("Guitar", "guitar", 0.0, -6.8),
            BandChannel("Cymbals", "cymbals", 0.0, -17.1),
            BandChannel("Organ", "organ", 0.0, -18.9),
        ),
    ),
    LET_THE_LIGHT_IN(
        "Let The Light In", "Tom McKenzie",
        "CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/", "https://zenodo.org/records/19683001",
        "let-the-light-in",
        listOf(
            BandChannel("Kick", "kick", 0.0, -5.6),
            BandChannel("Guitar", "guitar", 0.0, -9.1),
            BandChannel("Bass", "bass", 0.0, -7.8),
            BandChannel("Lead vocal", "lead-vocal", 0.0, -4.9),
            BandChannel("Backing vocals", "backing-vocals", 0.0, -10.2),
            // Rim clicks, shaker, tambourine and cymbals.
            BandChannel("Percussion", "percussion", 0.0, -17.4),
        ),
    ),
}

/** Eight bars of a song that loop in time, cut where the singers take a breath. */
enum class BandPassage(val song: BandSong, val file: String, without: String? = null) {
    // The backing singers have only a word or two here.
    MIX_TAPE_VERSE(BandSong.MIX_TAPE, "verse", without = "Backing vocals"),
    MIX_TAPE_CHORUS(BandSong.MIX_TAPE, "chorus"),
    MIX_TAPE_LAST_CHORUS(BandSong.MIX_TAPE, "last-chorus"),
    EXTRAORDINARY_VERSE(BandSong.EXTRAORDINARY, "verse"),
    EXTRAORDINARY_CHORUS(BandSong.EXTRAORDINARY, "chorus"),
    AN_EVENING_TO_MYSELF_VERSE(BandSong.AN_EVENING_TO_MYSELF, "verse", without = "Organ"),
    AN_EVENING_TO_MYSELF_CHORUS(BandSong.AN_EVENING_TO_MYSELF, "chorus"),
    LET_THE_LIGHT_IN_CHORUS(BandSong.LET_THE_LIGHT_IN, "chorus"),
    LET_THE_LIGHT_IN_LAST_CHORUS(BandSong.LET_THE_LIGHT_IN, "last-chorus");

    val channels: List<BandChannel> = song.channels.filter { it.name != without }

    companion object {
        private var last: Pair<Random, BandPassage>? = null

        /** Draws one of [among], but not from the song [random] drew before: the same song twice in a row tires the ear. */
        @Synchronized
        fun draw(random: Random, among: List<BandPassage> = values().toList()): BandPassage {
            val before = last?.takeIf { it.first === random }?.second
            return among.filter { it.song != before?.song }.ifEmpty { among }.random(random).also { last = random to it }
        }
    }
}

/**
 * Reads the channels of real bands, for the exercises that have to move one of
 * them: a finished stereo track cannot give a channel back.
 */
object BandRecording {
    const val SAMPLE_RATE = 48_000

    /** Reads [channels] of [passage] from the app. Takes a moment, so not on a UI thread. */
    fun load(passage: BandPassage, channels: List<BandChannel> = passage.channels): List<StemMixSource.Stem> = channels.map { channel ->
        val wav = readChannel(passage.song, "${passage.file}-${channel.file}.wav")
        val frames = wav.samples.size / 2
        val left = FloatArray(frames) { wav.samples[it * 2] }
        val right = if (wav.channels == 2) FloatArray(frames) { wav.samples[it * 2 + 1] } else left
        StemMixSource.Stem(channel.name, left, channel.pan, channel.levelDb, right)
    }

    private fun readChannel(song: BandSong, file: String): Wav = try {
        // The class path, so the same line works in the desktop jar and in the APK.
        readWav(BandRecording::class.java.getResourceAsStream("/multitrack/${song.folder}/$file")!!.use { it.readBytes() })
    } catch (e: Exception) {
        throw broken(Words.same(song.title), e)
    }
}
