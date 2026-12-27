package com.upmixtrainer.training

import com.upmixtrainer.dsp.BypassEffect
import com.upmixtrainer.dsp.FeedbackResonanceEffect
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.NotchFilterEffect
import com.upmixtrainer.dsp.PartMix
import com.upmixtrainer.dsp.StemMixSource
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.dsp.ThirdOctave
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.BandChannel
import com.upmixtrainer.media.BandPassage
import com.upmixtrainer.media.BandRecording
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.ProgramMaterial
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/**
 * A live system the listener can sweep.
 *
 * [chain] is what plays; [notch] is the control they turn. Keeping them
 * together lets the caller retune without rebuilding anything.
 *
 * The notch cuts nothing until it is first turned. It waits in the middle of
 * the range, and if that is where the system rings, there would be no ringing
 * to look for.
 */
class SweepableSystem(
    val chain: StereoEffect,
    private val notch: NotchFilterEffect,
    private val notchDepthDb: Double,
) {
    var notchFrequencyHz: Double
        get() = notch.frequencyHz
        set(value) {
            notch.depthDb = notchDepthDb
            notch.frequencyHz = value
        }
}

/**
 * Ring-out training: find the frequency that is feeding back and notch it out.
 *
 * This is the one live-sound skill where speed matters more than precision.
 * The engineer has seconds before the audience notices, and doing it reliably
 * is almost entirely a matter of having heard each frequency ring before.
 *
 * The task is a *match*, not a multiple choice, because that is what sitting
 * at a console actually involves: you sweep a filter until the ringing stops.
 * Picking from a list of frequencies would train recognition of a written
 * number rather than the loop between ear, hand and result. The listener hears
 * their notch take effect as they move it, and the ring dies away when they
 * land on it.
 *
 * Levels 1 and 2 present a system that is genuinely past unity gain and howls
 * within a second. From level 3 the loop sits just below unity, where it does
 * not howl at all but rings on the programme, colouring a voice without ever
 * announcing itself. That second case is far more common in real work and much
 * harder to catch.
 */
class FeedbackNotchExercise : Exercise {

    override val id: String = "live-feedback-notch"
    override val titleKey: String = "category_feedback_title"
    override val instructionKey: String = "instruction_feedback"
    override val referenceLabel: Words = Words("Bypass", "Ohne Rückkopplung")
    override val processedLabel: Words = Words("Live system", "Live-Anlage")
    override val taskTypes: Set<TaskType> = setOf(TaskType.MATCH)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = THIRD_OCTAVES
    override val optionsAreFrequencies: Boolean = true

    /**
     * Ringing out is the one place where speed is the skill.
     *
     * The allowance tightens with the ladder: generous while the system is
     * howling and obvious, brisk once it is only ringing.
     */
    override fun timeLimitSecondsFor(level: LevelDefinition): Int = when {
        level.level <= 2 -> 45
        level.level <= 4 -> 35
        level.level <= 6 -> 30
        else -> 25
    }

    // Feedback can occur anywhere the system has gain, so the exercise needs
    // material with energy across the range to excite the resonance.
    override val materialPreference: MaterialPreference = MaterialPreference.BROADBAND

    override fun taskTypeFor(level: LevelDefinition): TaskType = TaskType.MATCH

    /**
     * Loop gain, ring level, Q and how close the notch has to land.
     *
     * Positive loop gain howls; negative rings and decays. Difficulty comes
     * from moving below unity, from making the ring quieter, and from
     * demanding a tighter notch.
     */
    private data class Rung(
        val loopGainDb: Double,
        val ringMixDb: Double,
        val q: Double,
        val toleranceSteps: Double,
        val range: ClosedFloatingPointRange<Double>,
        val description: Words,
    )

    private val rungs = listOf(
        Rung(1.2, 6.0, 40.0, 2.0, 125.0..8000.0, Words("Howling, wide tolerance", "Lautes Pfeifen, ungefähr genügt")),
        Rung(0.8, 4.0, 50.0, 1.5, 125.0..8000.0, Words("Howling, 1/2 octave", "Lautes Pfeifen, 1/2 Oktave genau")),
        Rung(-0.2, 3.0, 60.0, 1.5, 100.0..10000.0, Words("Ringing, 1/2 octave", "Nachklingen, 1/2 Oktave genau")),
        Rung(-0.4, 1.0, 70.0, 1.0, 100.0..10000.0, Words("Ringing, 1/3 octave", "Nachklingen, 1/3 Oktave genau")),
        Rung(-0.6, 0.0, 80.0, 1.0, 80.0..12500.0, Words("Shorter ring", "Kürzeres Nachklingen")),
        Rung(-0.8, -3.0, 90.0, 1.0, 80.0..12500.0, Words("Quiet ring", "Leises Nachklingen")),
        Rung(-1.0, -5.0, 100.0, 1.0, 63.0..16000.0, Words("Full range", "Ganzer Bereich")),
        Rung(-1.3, -7.0, 120.0, 1.0, 63.0..16000.0, Words("Barely colouring the voice", "Färbt die Stimme kaum")),
    )

    override val levels: List<LevelDefinition> = rungs.mapIndexed { index, rung ->
        LevelDefinition(
            level = index + 1,
            // Candidate ring frequencies. Not shown to the listener in a match
            // task, but the ladder still needs somewhere to draw them from.
            optionValues = ThirdOctave.centresIn(rung.range),
            materialDifficulty = when {
                index < 3 -> MaterialDifficulty.EASY
                index < 6 -> MaterialDifficulty.MEDIUM
                else -> MaterialDifficulty.HARD
            },
            parameter = rung.loopGainDb,
            name = rung.description,
        )
    }

    private fun rungFor(level: LevelDefinition): Rung =
        rungs.getOrElse(level.level - 1) { rungs.first() }

    override fun formatValue(value: Double): Words = ThirdOctave.format(value)

    override fun error(chosen: Double, correct: Double): Double =
        abs(ThirdOctave.stepsBetween(correct, chosen))

    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val rung = rungFor(level)
        return FeedbackResonanceEffect(
            frequencyHz = value,
            loopGainDb = rung.loopGainDb,
            q = rung.q,
            ringMixDb = rung.ringMixDb,
        )
    }

    /**
     * A match question: the system rings at a hidden frequency and the
     * listener sweeps a notch to kill it.
     */
    override fun nextQuestion(
        index: Int,
        level: LevelDefinition,
        taskType: TaskType,
        compensateLevel: Boolean,
        random: Random,
    ): Question {
        val rung = rungFor(level)
        val candidates = level.optionValues
        val target = candidates[random.nextInt(candidates.size)]

        return Question(
            index = index,
            taskType = TaskType.MATCH,
            options = emptyList(),
            correctIndex = 0,
            effect = createEffect(target, level, compensateLevel),
            level = level.level,
            materialDifficulty = level.materialDifficulty,
            matchTarget = target,
            matchRange = rung.range,
            matchTolerance = rung.toleranceSteps,
        )
    }

    /**
     * Builds the live chain once per question and hands back the notch so the
     * caller can turn it.
     *
     * Returning the notch rather than rebuilding the chain on every slider
     * movement is the whole difference between a usable sweep and a stream of
     * artefacts: the feedback loop keeps its state, the render core never has
     * to swap effects, and turning the control behaves like turning a knob.
     */
    fun createSweepableSystem(level: LevelDefinition, question: Question): SweepableSystem {
        val rung = rungFor(level)
        val target = question.matchTarget ?: 1000.0
        val notch = NotchFilterEffect(
            frequencyHz = question.matchRange?.let { r ->
                kotlin.math.sqrt(r.start * r.endInclusive)
            } ?: 1000.0,
            depthDb = 0.0,
            q = rung.q,
        )
        // The notch goes inside the loop, where a console EQ sits. In front of
        // it a howl would go on feeding itself, wherever the notch stands.
        val chain = FeedbackResonanceEffect(
            frequencyHz = target,
            loopGainDb = rung.loopGainDb,
            q = rung.q,
            ringMixDb = rung.ringMixDb,
            insert = notch,
        )
        return SweepableSystem(chain, notch, NOTCH_DEPTH_DB)
    }

    /**
     * The system ringing at [frequencyHz], with nothing in the way.
     *
     * Auditioning an answer here is not "does my notch work" but "what does
     * the frequency I named actually sound like". Hearing your own guess ring
     * on its own, straight after the one that was really there, is what
     * teaches the pitch — a notch that simply fails to help teaches only that
     * it failed, which the score already said.
     */
    fun createRingAt(frequencyHz: Double, level: LevelDefinition): StereoEffect {
        val rung = rungFor(level)
        return FeedbackResonanceEffect(
            frequencyHz = frequencyHz,
            loopGainDb = rung.loopGainDb,
            q = rung.q,
            ringMixDb = rung.ringMixDb,
        )
    }

    override fun createAuditionEffect(
        chosenValue: Double,
        correctValue: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect {
        val rung = rungFor(level)
        return FeedbackResonanceEffect(
            frequencyHz = correctValue,
            loopGainDb = rung.loopGainDb,
            q = rung.q,
            ringMixDb = rung.ringMixDb,
            insert = NotchFilterEffect(chosenValue, NOTCH_DEPTH_DB, rung.q),
        )
    }

    private companion object {
        /** Deep enough to pull the loop back below unity gain. */
        const val NOTCH_DEPTH_DB = 15.0
    }
}
/**
 * A question's worth of mix: the channels, and how far each is from balanced.
 */
class MixSetup(
    val source: StemMixSource,
    /** Fader offset each channel starts at, in dB. Zero means already right. */
    val startingOffsetsDb: List<Double>,
    val toleranceDb: Double,
    /** The channel everything else is judged against. */
    val anchorChannel: Int,
    /**
     * A random level applied to the whole balanced mix for this question.
     *
     * Without it the correct fader positions would be the same every time and
     * could be learned by rote rather than by ear. Because scoring is
     * gain-invariant this cancels out completely: it changes where the right
     * answer sits without changing what the right answer is.
     */
    val globalTrimDb: Double = 0.0,
    /** The song and who plays it, for the screen. */
    val title: Words = Words.NONE,
) {
    val channelNames: List<Words> get() = source.channelNames().map(BandChannel::labelOf)

    val anchorName: Words get() = channelNames.getOrElse(anchorChannel) { Words("the anchor", "Der Anker") }

    val misplacedChannels: List<Int> =
        startingOffsetsDb.indices.filter { abs(startingOffsetsDb[it] - globalTrimDb) > 0.01 }

    /**
     * Fader positions on an arbitrary scale, as a console would show them.
     *
     * Deliberately not decibels of error. Showing each channel's distance from
     * where it belongs put the answer on the screen: every fader read 0.0 when
     * the mix was right, so dragging them all to zero passed without listening
     * to anything. A unitless position carries no such hint — the correct
     * settings are an uneven set of numbers that mean nothing on their own.
     */
    fun positions(): List<Double> =
        startingOffsetsDb.indices.map { positionOf(source.absoluteLevelDb(it)) }

    /** Moves one channel's fader. Safe to call while playing. */
    fun setPosition(index: Int, position: Double) {
        source.setOffsetDb(index, decibelsOf(position) - source.balancedLevelDb(index))
    }

    /**
     * Where each fader belongs, for the comparison after committing.
     *
     * [loudnessDb] is how much louder than the reference the listener has set
     * the whole mix, which is not judged. Without it a fader could stand on its
     * mark and still be called wrong.
     */
    fun referencePositions(loudnessDb: Double = globalTrimDb): List<Double> =
        startingOffsetsDb.indices.map { positionOf(source.balancedLevelDb(it) + loudnessDb) }

    /**
     * Fader positions with the overall level removed.
     *
     * A mix that is right but three decibels louder everywhere is a right mix.
     * Scoring absolute fader positions would mark it wrong, which teaches the
     * listener to chase a number instead of a balance — and balance is the
     * only thing a mix engineer actually controls, since the master fader
     * takes care of the rest.
     *
     * Everything is therefore expressed against one anchor channel, the way an
     * engineer builds a mix: the kick or the lead vocal goes where it belongs
     * first, and every other fader is set against it.
     */
    fun relativeToAnchor(offsetsDb: List<Double>): List<Double> {
        val anchor = offsetsDb.getOrElse(anchorChannel) { 0.0 }
        return startingOffsetsDb.indices.map { offsetsDb.getOrElse(it) { 0.0 } - anchor }
    }

    /**
     * True when the anchor is the channel that is out.
     *
     * Every other channel is then out by the same amount against it, although
     * it sits on its mark. So it is the anchor if most of the others agree on
     * a level away from it, and are closer to their marks than it is to its own.
     */
    fun anchorIsOut(offsetsDb: List<Double>): Boolean {
        val relative = relativeToAnchor(offsetsDb)
        val level = levelOfTheOthers(relative)
        val agreeing = relative.indices.count { it != anchorChannel && abs(relative[it] - level) <= toleranceDb }
        val anchorFromMark = offsetsDb.getOrElse(anchorChannel) { 0.0 } - globalTrimDb
        return abs(level) > toleranceDb &&
            agreeing * 2 > relative.size - 1 &&
            abs(anchorFromMark) > abs(anchorFromMark + level)
    }

    /**
     * How far each channel is out, in dB, as the listener is told.
     *
     * Measured against the anchor, or against the others if the anchor is the
     * one that is out. This only decides which channels are named. Whether the
     * mix is right is decided by [worstErrorDb].
     */
    fun deviationsDb(offsetsDb: List<Double>): List<Double> {
        val relative = relativeToAnchor(offsetsDb)
        val level = if (anchorIsOut(offsetsDb)) levelOfTheOthers(relative) else 0.0
        return relative.map { it - level }
    }

    /** The median, which is the level they share if more than half of them share one. */
    private fun levelOfTheOthers(relative: List<Double>): Double {
        val others = relative.filterIndexed { index, _ -> index != anchorChannel }.sorted()
        return others.getOrElse(others.size / 2) { 0.0 }
    }

    /** The offsets currently set on the source, which is what gets scored. */
    fun currentOffsetsDb(): List<Double> =
        startingOffsetsDb.indices.map { source.offsetDb(it) }

    /**
     * Mean balance error across the channels, in dB.
     *
     * The anchor is excluded because it is zero by definition and would only
     * dilute the average.
     */
    /**
     * How far the worst channel is from the reference balance, in dB.
     *
     * The worst channel, not the average. Averaging lets one badly buried
     * instrument hide behind five well-placed ones: on a six-channel mix a
     * channel nine decibels down — inaudible, in practice — came out as 1.8 dB
     * of mean error and passed. A mix is only as good as the part you cannot
     * hear, which is exactly what this exercise is about.
     *
     * The anchor is excluded because it is zero by definition.
     */
    fun worstErrorDb(offsetsDb: List<Double>): Double {
        val relative = relativeToAnchor(offsetsDb)
        val others = relative.indices.filter { it != anchorChannel }
        if (others.isEmpty()) return 0.0
        return others.maxOf { abs(relative[it]) }
    }

    /** Mean distance from the reference, reported alongside the worst channel. */
    fun meanErrorDb(offsetsDb: List<Double>): Double {
        val relative = relativeToAnchor(offsetsDb)
        val others = relative.indices.filter { it != anchorChannel }
        if (others.isEmpty()) return 0.0
        return others.sumOf { abs(relative[it]) } / others.size
    }

    /** Worst single channel, which is what a listener actually notices. */
    fun worstChannel(offsetsDb: List<Double>): Int {
        val deviations = deviationsDb(offsetsDb)
        return deviations.indices.maxByOrNull { abs(deviations[it]) } ?: anchorChannel
    }

    /** Restores every fader, giving the reference balance to compare against. */
    fun applyReference() {
        for (i in startingOffsetsDb.indices) source.setOffsetDb(i, globalTrimDb)
    }

    /** Puts the listener's own settings back. */
    fun applyListenerMix(offsetsDb: List<Double>) {
        for (i in startingOffsetsDb.indices) {
            source.setOffsetDb(i, offsetsDb.getOrElse(i) { 0.0 })
        }
    }

    companion object {
        /**
         * The range one fader covers, in dB.
         *
         * Shown to the listener as 0 to 100 with no unit. The bottom is far
         * enough down to bury a channel completely and the top leaves a little
         * room above the loudest part of a balanced mix.
         */
        private const val MIN_DB = -40.0
        private const val MAX_DB = 5.0

        fun positionOf(levelDb: Double): Double =
            ((levelDb - MIN_DB) / (MAX_DB - MIN_DB) * 100.0).coerceIn(0.0, 100.0)

        fun decibelsOf(position: Double): Double =
            MIN_DB + position.coerceIn(0.0, 100.0) / 100.0 * (MAX_DB - MIN_DB)
    }
}

/**
 * Mix balance: get every channel sitting where it belongs.
 *
 * Several channels start out of place, not one, and the listener balances all
 * of them. Naming a missing channel is a quiz; setting a balance is the job.
 *
 * The payoff is the comparison at the end. Once committed, the listener can
 * switch between their own mix and the reference balance and hear the
 * difference, with the per-channel errors shown. Being told "you were 4 dB out
 * on the cymbals" teaches far more than a score, because it connects a number to
 * something they just heard.
 *
 * It is a real band, and the reference is its own mix of the song. The channels
 * are mixed live, so moving a fader is heard immediately.
 */
class MixBalanceExercise : Exercise {

    override val id: String = "live-mix-balance"
    override val titleKey: String = "category_mix_balance_title"
    override val instructionKey: String = "instruction_mix_balance"
    override val referenceLabel: Words = Words("Your mix", "Dein Mix")
    override val processedLabel: Words = Words("Reference", "Vorlage")
    override val taskTypes: Set<TaskType> = setOf(TaskType.MATCH)
    override val scoringRule: ScoringRule = ScoringRule()
    override val errorUnit: String = "dB"

    // Both versions are assembled from channels rather than one being derived
    // from the other: a summed mix cannot give a channel back.
    override val suppliesOwnComparison: Boolean = true

    /** How many channels, how many are out, by how much, and how close counts. */
    private data class Rung(
        val channels: Int,
        val misplaced: Int,
        val spreadDb: Double,
        val toleranceDb: Double,
        val description: Words,
    )

    private val rungs = listOf(
        Rung(4, 1, 18.0, 4.0, Words("4 channels, one badly out", "4 Kanäle, einer liegt weit daneben")),
        Rung(4, 2, 14.0, 3.5, Words("4 channels, two out", "4 Kanäle, zwei liegen daneben")),
        Rung(5, 2, 12.0, 3.0, Words("5 channels", "5 Kanäle")),
        Rung(6, 3, 10.0, 3.0, Words("6 channels, three out", "6 Kanäle, drei liegen daneben")),
        Rung(6, 3, 9.0, 2.5, Words("6 channels, closer", "6 Kanäle, genauer")),
        // From here on the backing singers are in, where the judgement is
        // between voices rather than between a voice and a drum.
        Rung(7, 3, 8.0, 2.0, Words("Whole band", "Ganze Band")),
        Rung(7, 4, 7.0, 2.0, Words("Whole band, four out", "Ganze Band, vier liegen daneben")),
        Rung(7, 4, 5.0, 1.5, Words("Whole band, fine balance", "Ganze Band, sehr genau")),
    )

    override val levels: List<LevelDefinition> = rungs.mapIndexed { index, rung ->
        LevelDefinition(
            level = index + 1,
            optionValues = (0 until rung.channels).map { it.toDouble() },
            materialDifficulty = MaterialDifficulty.MEDIUM,
            parameter = rung.spreadDb,
            name = rung.description,
        )
    }

    private fun rungFor(level: LevelDefinition): Rung =
        rungs.getOrElse(level.level - 1) { rungs.first() }

    /** The passages in which enough channels play for [level], and in which its smallest error can be heard. */
    fun passagesFor(level: LevelDefinition): List<BandPassage> = BandPassage.values().filter {
        it.channels.size >= rungFor(level).channels &&
            // Bass and guitar cover a kick that is 2 dB out.
            !(it == BandPassage.AN_EVENING_TO_MYSELF_CHORUS && rungFor(level).spreadDb < 7.0)
    }

    fun channelsFor(level: LevelDefinition, passage: BandPassage): List<BandChannel> =
        passage.channels.take(rungFor(level).channels)

    fun toleranceDbFor(level: LevelDefinition): Double = rungFor(level).toleranceDb

    override fun taskTypeFor(level: LevelDefinition): TaskType = TaskType.MATCH

    override fun formatValue(value: Double): Words =
        Words.figure("${if (value > 0) "+" else ""}${"%.1f".format(Locale.ROOT, value)} dB")

    override fun error(chosen: Double, correct: Double): Double = abs(chosen - correct)

    /** Balancing is judgement, not reaction time. */
    override fun timeLimitSecondsFor(level: LevelDefinition): Int? = null

    /**
     * A match question whose target is "every fader at zero".
     *
     * The engine needs a target to score against; for this category the answer
     * is always a balanced mix, and the value scored is how far from it the
     * listener finished.
     */
    override fun nextQuestion(
        index: Int,
        level: LevelDefinition,
        taskType: TaskType,
        compensateLevel: Boolean,
        random: Random,
    ): Question = Question(
        index = index,
        taskType = TaskType.MATCH,
        options = emptyList(),
        correctIndex = 0,
        effect = BypassEffect,
        level = level.level,
        materialDifficulty = level.materialDifficulty,
        matchTarget = 0.0,
        matchRange = -30.0..12.0,
        matchTolerance = rungFor(level).toleranceDb,
    )

    /** Stands in for the band, so that no track of the listener's is loaded, nor its sample rate used. What plays, and its name, comes from [buildSetup]. */
    override fun buildMaterial(sampleRate: Int, random: Random): ProgramMaterial =
        ProgramMaterial(materialOf(BandSong.values().first()), LoopBuffer(FloatArray(2), BandRecording.SAMPLE_RATE))

    /** Loads a passage of the band and knocks several of its channels out of balance. */
    fun buildSetup(level: LevelDefinition, random: Random, sampleRate: Int): MixSetup {
        val rung = rungFor(level)
        val passage = BandPassage.draw(random, passagesFor(level))
        val available = channelsFor(level, passage)
        require(sampleRate == BandRecording.SAMPLE_RATE) { "the band is recorded at ${BandRecording.SAMPLE_RATE} Hz" }
        val names = available.map { it.name }
        val source = StemMixSource(BandRecording.load(passage, available), sampleRate)

        // A random level on the whole mix, so the correct fader positions are
        // different every question and cannot be learned as a picture. The
        // scoring is gain-invariant, so this changes where the answer sits
        // without changing what the answer is. The master takes it back, so
        // that every question plays at the same loudness.
        val trim = (random.nextDouble() * 2.0 - 1.0) * 6.0
        source.setLoudness(PartMix.TARGET_LKFS - trim)

        val offsets = MutableList(available.size) { trim }
        val chosen = available.indices.shuffled(random).take(rung.misplaced.coerceAtMost(available.size))

        for (index in chosen) {
            // Mostly pulled down, because that is the fault that hides a
            // channel; occasionally pushed up, so the listener cannot assume
            // every error is in one direction. Never by less than counts as right.
            val magnitude = rung.spreadDb * (0.45 + random.nextDouble() * 0.55)
            val offset = if (random.nextDouble() < 0.75) -magnitude else (magnitude * 0.6).coerceAtLeast(rung.toleranceDb + 0.5)
            offsets[index] = trim + offset
        }
        for (index in offsets.indices) source.setOffsetDb(index, offsets[index])

        // The kick anchors everything else: it is what a live engineer builds
        // a mix around.
        return MixSetup(source, offsets, rung.toleranceDb, names.indexOf("Kick"), trim, materialOf(passage.song).title)
    }

    /**
     * Not used: this category assembles its audio from channels rather than
     * processing a finished signal.
     */
    override fun createEffect(
        value: Double,
        level: LevelDefinition,
        compensateLevel: Boolean,
    ): StereoEffect = BypassEffect
}
