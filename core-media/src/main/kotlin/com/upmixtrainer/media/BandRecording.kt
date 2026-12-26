package com.upmixtrainer.media

import com.upmixtrainer.dsp.StemMixSource
import kotlin.random.Random

/** One channel of the band: its name on the fader, where it sits, and how loud it is in the band's own mix. */
class BandChannel(val name: String, val file: String, val pan: Double, val levelDb: Double)

/** Eight bars of the song that loop in time, cut where the singer takes a breath. */
enum class BandPassage(val file: String, val channelNames: List<String>) {
    // The backing singers have only a word or two here.
    VERSE("verse", BandRecording.CHANNELS.map { it.name } - "Backing vocals"),
    CHORUS("chorus", BandRecording.CHANNELS.map { it.name }),
    LAST_CHORUS("last-chorus", BandRecording.CHANNELS.map { it.name });

    companion object {
        private var last: Pair<Random, BandPassage>? = null

        /** Draws one of [among], but not the one [random] drew before: the same bars twice in a row tire the ear. */
        @Synchronized
        fun draw(random: Random, among: List<BandPassage> = values().toList()): BandPassage {
            val before = last?.takeIf { it.first === random }?.second
            return among.filter { it != before }.ifEmpty { among }.random(random).also { last = random to it }
        }
    }
}

/**
 * A real band with every channel in a file of its own, for the exercises that
 * have to move one of them: a finished stereo track cannot give a channel back.
 *
 * Every file has the same average level, so [BandChannel.levelDb] is how loud
 * the channel is within the mix. These levels come from the band's own mix of
 * the song: the balance of the channels that comes closest to its spectrum over
 * time, which misses it by 1.6 dB on average.
 */
object BandRecording {
    const val TITLE = "Mix tape"
    const val ARTIST = "Jim's Big Ego"
    const val LICENCE = "CC BY-SA 1.0"
    const val LICENCE_URL = "https://creativecommons.org/licenses/by-sa/1.0/"
    const val SOURCE_URL = "https://zenodo.org/records/4064926"
    const val SAMPLE_RATE = 48_000

    /** In the order the faders appear: what is easiest to tell apart comes first. */
    val CHANNELS: List<BandChannel> = listOf(
        BandChannel("Kick", "kick", 0.0, -5.5),
        BandChannel("Snare", "snare", 0.0, -12.1),
        BandChannel("Bass", "bass", 0.0, -5.2),
        BandChannel("Lead vocal", "lead-vocal", 0.0, -7.4),
        BandChannel("Guitar", "guitar", 0.45, -8.7),
        // The two microphones above the drum kit, in stereo.
        BandChannel("Cymbals", "cymbals", 0.0, -16.3),
        BandChannel("Backing vocals", "backing-vocals", 0.0, -18.1),
    )

    /** Reads [channels] of [passage] from the app. Takes a moment, so not on a UI thread. */
    fun load(
        passage: BandPassage,
        channels: List<BandChannel> = CHANNELS.filter { it.name in passage.channelNames },
    ): List<StemMixSource.Stem> = channels.map { channel ->
        val wav = readChannel("${passage.file}-${channel.file}.wav")
        val frames = wav.samples.size / 2
        val left = FloatArray(frames) { wav.samples[it * 2] }
        val right = if (wav.channels == 2) FloatArray(frames) { wav.samples[it * 2 + 1] } else left
        StemMixSource.Stem(channel.name, left, channel.pan, channel.levelDb, right)
    }

    private fun readChannel(file: String): Wav = try {
        // The class path, so the same line works in the desktop jar and in the APK.
        readWav(BandRecording::class.java.getResourceAsStream("/multitrack/$file")!!.use { it.readBytes() })
    } catch (e: Exception) {
        throw UnsupportedMaterialException(
            "The built-in recording \"$TITLE\" is missing or damaged. Reinstalling the app should restore it.",
            e,
        )
    }
}
