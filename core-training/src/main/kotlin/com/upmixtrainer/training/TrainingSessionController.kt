package com.upmixtrainer.training

import com.upmixtrainer.dsp.EffectChain
import com.upmixtrainer.dsp.GainEffect
import com.upmixtrainer.dsp.LevelCompensation
import com.upmixtrainer.dsp.MaterialPreference
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import com.upmixtrainer.media.ProgramMaterialCache
import kotlin.random.Random

/**
 * Everything that changes when a new question is presented.
 *
 * The controller hands this to whichever front-end is driving it, so the
 * Windows harness and the Android app stay in step without sharing UI code.
 */
data class QuestionPresentation(
    val question: Question,
    val level: LevelDefinition,
    val exercise: Exercise,
    val categoryId: String,
    val categoryTitle: Words,
    /** True on the first question of a new category block. */
    val categoryChanged: Boolean,
    val material: ProgramMaterial,
    val materialChanged: Boolean,
    val trial: Int,
    val totalTrials: Int,
    val progress: SessionProgress,
    /** Seconds allowed for this question, or null for no limit. */
    val timeLimitSeconds: Int? = null,
    /**
     * Both versions of the question, when the exercise renders them itself.
     * [material] is then the comparison's reference, never the user's own track.
     */
    val comparison: RenderedComparison? = null,
)

/**
 * Sequences a session over a rotating pool of programme material, and
 * optionally over several training categories.
 *
 * Every category keeps its own [SessionEngine], so difficulty in one does not
 * leak into another: being promoted in Band ID must not make the pan exercise
 * harder. The controller owns only the global question count and the order in
 * which categories appear.
 *
 * Splitting this out of the front-ends is what lets both the desktop harness
 * and the Android app exercise identical behaviour, and lets it all be unit
 * tested without an emulator.
 */
class TrainingSessionController(
    private val plan: SessionPlan,
    private val pool: MaterialPool,
    private val config: SessionConfig = SessionConfig(),
    private val cache: ProgramMaterialCache = ProgramMaterialCache(),
    /** Level to resume each category at, usually from saved statistics. */
    private val startLevels: Map<String, Int> = emptyMap(),
    /** Narrows frequency ladders to what this setup can reproduce. */
    private val profile: ListeningProfile? = null,
    private val random: Random = Random.Default,
) {

    /** Convenience for a single-category session. */
    constructor(
        exercise: Exercise,
        pool: MaterialPool,
        config: SessionConfig = SessionConfig(),
        cache: ProgramMaterialCache = ProgramMaterialCache(),
    ) : this(FocusPlan(exercise.id), pool, config, cache)

    private val engines = mutableMapOf<String, SessionEngine>()
    private var loadedReference: MaterialReference? = null
    private var lastCategoryId: String? = null

    /** Questions answered across every category. */
    private var answeredCount = 0
    private var issuedCount = 0

    val mode: RotationMode get() = plan.mode

    val totalTrials: Int get() = config.questionCount

    val isComplete: Boolean get() = answeredCount >= config.questionCount

    /** The category the current question belongs to. */
    var currentCategoryId: String? = null
        private set

    val currentExercise: Exercise?
        get() = currentCategoryId?.let { CategoryRegistry.exercise(it) }

    /** Kept for callers that only ever use a single category. */
    val exercise: Exercise
        get() = currentExercise ?: CategoryRegistry.exercise(plan.categoryIds.first())

    private fun engineFor(categoryId: String): SessionEngine = engines.getOrPut(categoryId) {
        SessionEngine(
            exercise = CategoryRegistry.exercise(categoryId),
            // Each sub-engine is given the whole session length as its capacity
            // so it never finishes early; the controller owns when to stop.
            config = config.copy(startLevel = startLevels[categoryId] ?: config.startLevel),
            random = random,
        )
    }

    /** Aggregated progress for the session as a whole. */
    fun progress(): SessionProgress {
        val category = currentCategoryId
        val engine = category?.let { engines[it] }
        val categoryProgress = engine?.progress()
        return SessionProgress(
            answered = answeredCount,
            total = config.questionCount,
            correct = engines.values.sumOf { it.progress().correct },
            currentLevel = categoryProgress?.currentLevel ?: 1,
            correctStreak = categoryProgress?.correctStreak ?: 0,
            correctToAdvance = categoryProgress?.correctToAdvance ?: 3,
            wrongToRegress = categoryProgress?.wrongToRegress ?: 2,
            atTopLevel = categoryProgress?.atTopLevel ?: false,
        )
    }

    /** Progress within the category currently being trained. */
    fun categoryProgress(categoryId: String): SessionProgress? =
        engines[categoryId]?.progress()

    /**
     * Advances to the next question, rotating material and, in a mixed
     * session, categories.
     *
     * @param load decodes a track. Called only on a cache miss, so a pool of
     *   ten files is decoded at most once each per session.
     * @return the next presentation, or null when the session is finished.
     */
    suspend fun nextQuestion(
        load: suspend (MaterialReference) -> ProgramMaterial,
    ): QuestionPresentation? {
        if (isComplete) return null

        val categoryId = plan.categoryAt(issuedCount)
        val engine = engineFor(categoryId)
        var question = engine.nextQuestion() ?: return null
        issuedCount += 1

        val categoryChanged = categoryId != lastCategoryId
        lastCategoryId = categoryId
        currentCategoryId = categoryId

        val exercise = CategoryRegistry.exercise(categoryId)

        // Off the calling thread, deliberately.
        //
        // Both front ends call this from their UI dispatcher, and the work
        // below is heavy: decoding a file, or synthesising a whole multi-part
        // mix sample by sample. On Android that blocked the main thread long
        // enough for the system to raise "Acuity is not responding"; on the
        // desktop it froze the window for the same reason, which merely looked
        // like slow loading.
        //
        // Placing the switch here rather than in each front end means no
        // caller can get it wrong, and a future one cannot reintroduce the
        // fault by forgetting.
        val rawLevel = exercise.levels.first { it.level == question.level }
        val level = ProfileFilter.apply(rawLevel, exercise, profile)

        val prepared = withContext(Dispatchers.Default) {
            // An exercise that renders its own versions brings its own reference
            // too. It is drawn from the session's random source so that a seeded
            // session stays reproducible. The correct version is rendered here so
            // the front end never waits for it on its UI thread, and the
            // reference is not seeked: that would put it out of step with the
            // versions it is compared against.
            val comparison = exercise.renderComparison(question, level, REFERENCE_SAMPLE_RATE, random)
            if (comparison != null) {
                question.correctValue?.let { comparison.version(it) }
                return@withContext Triple(comparison.reference, null, comparison)
            }

            val (material, reference) = nextMaterial(exercise, load)
            question = question.copy(effect = matched(question.effect, exercise, question))
            Triple(material, reference, null)
        }
        val material = prepared.first
        val reference = prepared.second
        val comparison = prepared.third
        val materialChanged = reference != null && reference != loadedReference
        if (reference != null) loadedReference = reference

        return QuestionPresentation(
            question = question,
            level = level,
            exercise = exercise,
            categoryId = categoryId,
            categoryTitle = CategoryRegistry.entry(categoryId).workingTitle,
            categoryChanged = categoryChanged,
            material = material,
            materialChanged = materialChanged,
            trial = answeredCount + 1,
            totalTrials = config.questionCount,
            progress = engine.progress(),
            timeLimitSeconds = exercise.timeLimitSecondsFor(level),
            comparison = comparison,
        )
    }

    fun answer(chosenIndex: Int, responseTimeMs: Long): AnswerResult {
        val categoryId = requireNotNull(currentCategoryId) { "No question in flight" }
        val result = engineFor(categoryId).answer(chosenIndex, responseTimeMs)
        answeredCount += 1
        return result
    }

    /**
     * What the listener will hear, read before the player takes it over. A short
     * loop is read whole and from its beginning, so that the same recording is
     * always matched by the same amount, wherever it starts to play.
     */
    private var excerpt: FloatArray? = null

    private fun excerptOf(material: ProgramMaterial): FloatArray {
        val start = material.loop.position
        val frames = minOf(material.loop.loopFrames, EXCERPT_SECONDS * REFERENCE_SAMPLE_RATE)
        val samples = FloatArray(frames * 2)
        if (frames == material.loop.loopFrames) material.loop.seek(0)
        material.loop.read(samples, frames)
        material.loop.seek(start)
        return samples
    }

    /**
     * [effect] as loud as the recording it is compared with, so that a question
     * cannot be answered by which version is louder.
     */
    private fun matched(effect: StereoEffect, exercise: Exercise, question: Question): StereoEffect {
        val heard = excerpt
        if (!config.compensateLevel || exercise.asksAboutLoudness || question.isMatch || heard == null) return effect
        return EffectChain(listOf(effect, GainEffect(LevelCompensation.matchingGainDb(effect, heard, REFERENCE_SAMPLE_RATE))))
    }

    private fun nextTrack(exercise: Exercise): MaterialReference =
        pool.next { MaterialChoice.accepts(exercise, it) }

    /** What [exercise] plays next, at a passage that suits it, and the track it comes from if it is one. */
    private suspend fun nextMaterial(
        exercise: Exercise,
        load: suspend (MaterialReference) -> ProgramMaterial,
    ): Pair<ProgramMaterial, MaterialReference?> {
        // Some exercises supply their own material because the user's music
        // cannot carry the question; see Exercise.buildMaterial.
        val generated = exercise.buildMaterial(REFERENCE_SAMPLE_RATE, random)
        val reference = if (generated == null) nextTrack(exercise) else null
        val kept = generated ?: cache.getOrLoad(reference!!) { load(it) }
        // The same track may be playing at this moment. Sharing its position
        // would make it jump, and measure the loudness on a torn excerpt.
        val material = ProgramMaterial(kept.metadata, kept.loop.another(), kept.analysis)

        // Start somewhere the exercise can actually be heard. A blind random
        // offset prevents memorisation but can land on a passage where the
        // effect is inaudible, which makes the question impossible rather than
        // hard. Choosing at random from a shortlist of suitable passages keeps
        // both properties (FR-14).
        seekForExercise(material, exercise)
        excerpt = excerptOf(material)
        return material to reference
    }

    /**
     * Positions [material] at a passage that suits [exercise].
     *
     * Falls back to a plain random offset when the file has not been analysed
     * or the exercise has no preference, so an unanalysed source still works.
     */
    private fun seekForExercise(material: ProgramMaterial, exercise: Exercise) {
        val preference = exercise.materialPreference
        val analysis = material.analysis

        if (analysis == null || preference == MaterialPreference.ANY) {
            material.loop.seekRandom(random)
            return
        }

        val candidates = analysis.bestStarts(preference)
        if (candidates.isEmpty()) {
            material.loop.seekRandom(random)
            return
        }

        val start = candidates[random.nextInt(candidates.size)]
        material.loop.seek(start)
    }

    /** How many times the listener asked for different programme material. */
    var takeChanges: Int = 0
        private set

    /**
     * Swaps the programme under the question already in flight.
     *
     * The question, its answer and its level are untouched: only the carrier
     * changes. That distinction is the whole point. Material that cannot
     * express the thing being asked — a passage with no voice in it for a
     * stage-wash question, a sustained pad for a compression question — makes
     * the trial a measurement of luck rather than of listening. Swapping it is
     * a repair. Being able to reroll the *answer* would be cheating, and this
     * deliberately cannot do that.
     *
     * An exercise that supplies its own comparison has no carrier to swap: its
     * versions are rendered together, and the user's own track must not replace
     * them. It gets null, as it does when no question is in flight.
     */
    suspend fun differentTake(
        load: suspend (MaterialReference) -> ProgramMaterial,
    ): ProgramMaterial? {
        val categoryId = currentCategoryId ?: return null
        val exercise = CategoryRegistry.exercise(categoryId)
        if (exercise.suppliesOwnComparison) return null

        // Same reasoning as nextQuestion: this synthesises or decodes a whole
        // new piece of material and must not run on the caller's UI thread.
        val material = withContext(Dispatchers.Default) {
            val (loaded, reference) = nextMaterial(exercise, load)
            if (reference != null) loadedReference = reference
            loaded
        }
        takeChanges += 1
        return material
    }

    fun answerMatch(value: Double, responseTimeMs: Long): AnswerResult {
        val categoryId = requireNotNull(currentCategoryId) { "No question in flight" }
        val result = engineFor(categoryId).answerMatch(value, responseTimeMs)
        answeredCount += 1
        return result
    }

    /** Live processing while the listener moves a match control. */
    fun matchEffectFor(value: Double, level: LevelDefinition, question: Question): StereoEffect {
        val exercise = currentExercise ?: exercise
        return exercise.createMatchEffect(
            value,
            level,
            question,
            compensateLevel = config.compensateLevel && exercise.levelCompensationAvailable,
        )
    }

    /**
     * Effect for auditioning an answer to [question] after the reveal (FR-5):
     * the correct one or the listener's own.
     *
     * The question comes along because in some categories the answer is a
     * correction, and the interesting thing to hear is whether it worked on the
     * actual fault. In a two-interval question the answer is the number of a
     * presentation. Taken as a setting it was a compression ratio of 0, or noise
     * as loud as the programme, so there it is always the version asked about.
     *
     * Pass the [exercise] of the question on screen where the next question may
     * already be loading, or may have failed to: the current one is then ahead.
     */
    fun auditionEffectFor(
        value: Double,
        question: Question,
        level: LevelDefinition,
        exercise: Exercise = this.exercise,
    ): StereoEffect {
        val compensateLevel = config.compensateLevel && exercise.levelCompensationAvailable
        // Built anew, although the question has one: the audio thread is using that.
        val effect = if (question.isDiscrimination) {
            exercise.createEffect(exercise.intervalValue(level), level, compensateLevel)
        } else {
            exercise.createAuditionEffect(value, question.correctValue ?: value, level, compensateLevel)
        }
        return matched(effect, exercise, question)
    }

    /** One summary per category that was actually trained. */
    fun summaries(): List<SessionSummary> =
        engines.values.map { it.summary() }.filter { it.questionCount > 0 }

    /**
     * Single summary, for callers that ran a focus session. Returns the only
     * category's summary, or an empty one if nothing was answered.
     */
    fun summary(): SessionSummary =
        summaries().firstOrNull()
            ?: SessionSummary(
                exerciseId = plan.categoryIds.first(),
                mode = config.mode,
                answers = emptyList(),
                startLevel = 1,
                endLevel = 1,
                highestLevel = 1,
            )

    private companion object {
        const val EXCERPT_SECONDS = 30
    }
}
