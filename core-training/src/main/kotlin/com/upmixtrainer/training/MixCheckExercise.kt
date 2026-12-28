package com.upmixtrainer.training

import com.upmixtrainer.dsp.BypassEffect
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.MixPart
import com.upmixtrainer.dsp.PartMix
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BandPassage
import com.upmixtrainer.media.BandRecording
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.ProgramMaterial
import kotlin.math.abs
import kotlin.random.Random

/** One wrong part and its direction. The code is what travels as an option value. */
data class MixFault(val part: MixPart, val tooMuch: Boolean) {
    /** Part ordinal + 1, negative for "too little". */
    val code: Double get() = (part.ordinal + 1).toDouble() * if (tooMuch) 1.0 else -1.0

    val label: Words
        get() = when {
            part == MixPart.REVERB ->
                if (tooMuch) Words("Too much reverb", "Zu viel Hall") else Words("Too little reverb", "Zu wenig Hall")
            else -> part.label + if (tooMuch) Words(" too loud", " zu laut") else Words(" too quiet", " zu leise")
        }

    companion object {
        fun of(code: Double): MixFault =
            MixFault(MixPart.values()[abs(code).toInt() - 1], code > 0.0)
    }
}

/** What plays in the two exercises that mix a band themselves. */
internal fun materialOf(song: BandSong) = MaterialMetadata(
    id = "band-${song.folder}",
    title = Words.same("${song.title}, ${song.artist}"),
    artist = song.artist,
    source = song.sourceUrl,
    licence = "${song.licence}, ${song.licenceUrl}",
    kind = MaterialKind.FULL_BAND,
    difficulty = MaterialDifficulty.MEDIUM,
    durationMs = 15_000,
    sampleRate = BandRecording.SAMPLE_RATE,
    channelCount = 2,
)

/**
 * Mix check: one part of a four-part mix is too loud or too quiet; say which.
 *
 * The mix is a real band, one of four songs, mixed here from its separate channels.
 *
 * The listener compares a balanced mix with one in which a part is too loud or
 * too quiet. Every version is matched in loudness, so the balance is the only
 * clue. That has a price: raising one part lowers all the others, and with the
 * vocals too loud "drums too quiet" is just as true. The answers to a question
 * therefore all go the same way, too loud or too quiet, and only one fits.
 *
 * On the last two levels the balanced mix stays hidden until they have
 * answered, as it would in real mixing.
 */
class MixCheckExercise : Exercise {

    override val id: String = ID
    override val titleKey: String = "category_mix_check_title"
    override val instructionKey: String = "instruction_mix_check"
    override val referenceLabel: Words = Words("Balanced", "Ausgewogen")
    override val processedLabel: Words = Words.same("Mix")
    override val taskTypes: Set<TaskType> = setOf(TaskType.IDENTIFY)
    override val scoringRule: ScoringRule = ScoringRule()

    // Both versions are rendered from the parts, not derived by an effect.
    override val suppliesOwnComparison: Boolean = true

    // These answers have no distance: right or wrong.
    override val errorUnit: String = ""

    /** Fault size for vocals, instruments and drums, for reverb, and whether the balanced mix is hidden. */
    private data class Rung(val name: Words, val partDb: Double, val reverbDb: Double, val tooMuchOnly: Boolean, val hidden: Boolean)

    private val rungs = listOf(
        Rung(Words("One part too loud", "Ein Teil zu laut"), 9.0, 12.0, tooMuchOnly = true, hidden = false),
        Rung(Words("Too loud or too quiet", "Zu laut oder zu leise"), 9.0, 12.0, tooMuchOnly = false, hidden = false),
        Rung(Words("Moderate faults", "Mittlere Fehler"), 7.0, 10.0, tooMuchOnly = false, hidden = false),
        Rung(Words("Small faults", "Kleine Fehler"), 5.0, 9.0, tooMuchOnly = false, hidden = false),
        Rung(Words("Fine faults", "Sehr kleine Fehler"), 3.5, 7.0, tooMuchOnly = false, hidden = false),
        Rung(Words("No reference", "Ohne Vergleich"), 7.0, 10.0, tooMuchOnly = false, hidden = true),
        Rung(Words("No reference, small faults", "Ohne Vergleich, kleine Fehler"), 5.0, 9.0, tooMuchOnly = false, hidden = true),
    )

    override val levels: List<LevelDefinition> = rungs.mapIndexed { index, rung ->
        val faults = MixPart.values().flatMap { part ->
            if (rung.tooMuchOnly) listOf(MixFault(part, true)) else listOf(MixFault(part, true), MixFault(part, false))
        }
        LevelDefinition(
            level = index + 1,
            optionValues = faults.map { it.code },
            materialDifficulty = MaterialDifficulty.MEDIUM,
            title = rung.name,
        )
    }

    private fun rungFor(level: LevelDefinition): Rung = rungs.getOrElse(level.level - 1) { rungs.first() }

    /** How far the faulty part is moved, in dB. Always positive. */
    fun faultDb(part: MixPart, level: LevelDefinition): Double =
        rungFor(level).let { if (part == MixPart.REVERB) it.reverbDb else it.partDb }

    fun hidesReference(level: LevelDefinition): Boolean = rungFor(level).hidden

    override fun formatValue(value: Double): Words = MixFault.of(value).label

    override fun subjectOf(value: Double): Double = abs(value)

    override fun nextQuestion(
        index: Int,
        level: LevelDefinition,
        taskType: TaskType,
        compensateLevel: Boolean,
        random: Random,
    ): Question {
        val tooMuch = level.optionValues.random(random) > 0.0
        val sameWay = level.copy(optionValues = level.optionValues.filter { (it > 0.0) == tooMuch })
        return super.nextQuestion(index, sameWay, taskType, compensateLevel, random)
    }

    override fun error(chosen: Double, correct: Double): Double = if (chosen == correct) 0.0 else 1.0

    override fun createEffect(value: Double, level: LevelDefinition, compensateLevel: Boolean): StereoEffect = BypassEffect

    override fun renderComparison(question: Question, level: LevelDefinition, sampleRate: Int, random: Random): RenderedComparison? {
        require(sampleRate == BandRecording.SAMPLE_RATE) { "the band is recorded at ${BandRecording.SAMPLE_RATE} Hz" }
        val passage = BandPassage.draw(random)
        val mix = PartMix.create(BandRecording.load(passage), sampleRate)
        val reference = ProgramMaterial(materialOf(passage.song), loopOf(mix.render(), sampleRate))
        return RenderedComparison(reference, hidesReference(level)) { code ->
            val fault = MixFault.of(code)
            val db = faultDb(fault.part, level) * if (fault.tooMuch) 1.0 else -1.0
            loopOf(mix.render(mapOf(fault.part to db)), sampleRate)
        }
    }

    // The passages loop as they are. A crossfade would shorten them and make the beat stumble.
    private fun loopOf(samples: FloatArray, sampleRate: Int) = LoopBuffer(samples, sampleRate, crossfadeMs = 0.0)

    companion object {
        const val ID = "live-mix-check"
    }
}
