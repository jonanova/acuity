package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.ProgrammeLoudness
import com.upmixtrainer.dsp.RenderCore
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.dsp.decibelsToLinear
import com.upmixtrainer.media.BuiltInSignalProvider
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.ProgramMaterial
import java.util.stream.Collectors
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Can a question be answered by which version is louder, without hearing what
 * it asks about? Listens to what a session plays, on every recording it plays.
 */
class LoudnessIsNoClueTest {

    @Test fun `no version gives itself away by being louder`() {
        val found = played.filter { abs(it.louderDb) > CLUE_DB }.map { it.what + ": %+.1f dB".format(it.louderDb) }
        assertTrue("Told by loudness alone:\n" + found.joinToString("\n"), found.isEmpty())
    }

    /** The limiter cuts peaks off hard. At full level that crackles, and only in the version that is asked about. */
    @Test fun `no version crackles at the volume the app starts with`() {
        val found = played.filter { it.cutMs > CRACKLE_MS }.map { it.what + ": %.1f ms cut off".format(it.cutMs) }
        assertTrue("Runs into the limiter:\n" + found.joinToString("\n"), found.isEmpty())
    }

    private class Played(val what: String, val louderDb: Double, val cutMs: Double)

    /** Plays every question and every answer to it on every recording. */
    private fun everythingPlayed(): List<Played> {
        val ceiling = RenderCore.CEILING / decibelsToLinear(TrainerSettings().outputTrimDb)
        val provider = BuiltInSignalProvider()
        val exercises = CategoryRegistry.availableExercises.filter { exercise ->
            // In one exercise loudness is the question.
            !exercise.asksAboutLoudness && !exercise.suppliesOwnComparison &&
                exercise.levels.none { exercise.taskTypeFor(it) == TaskType.MATCH }
        }
        return BuiltInSignalProvider.SIGNALS.parallelStream().map { track ->
            val decoded = runBlocking { provider.load(track, REFERENCE_SAMPLE_RATE) }
            exercises.filter { track.externalId in MaterialChoice.builtInFor(it.id)!! }.flatMap { exercise ->
                exercise.levels.flatMap { level ->
                    val session = TrainingSessionController(
                        exercise,
                        MaterialPool(listOf(track), Random(1)),
                        SessionConfig(startLevel = level.level, compensateLevel = true),
                    )
                    val shown = runBlocking { session.nextQuestion { decoded } }!!
                    val dry = hear(shown.material)
                    val dryLkfs = ProgrammeLoudness.lkfs(dry)
                    fun play(what: String, effect: StereoEffect): Played {
                        val wet = dry.copyOf()
                        effect.prepare(REFERENCE_SAMPLE_RATE)
                        effect.reset()
                        effect.process(wet, wet.size / 2)
                        return Played(
                            "${exercise.id} level ${level.level} on ${track.externalId}, $what",
                            ProgrammeLoudness.lkfs(wet) - dryLkfs,
                            wet.count { abs(it) > ceiling } / 2 * 1000.0 / REFERENCE_SAMPLE_RATE,
                        )
                    }
                    val heardAgain = if (shown.question.isDiscrimination) emptyList() else level.optionValues.map {
                        play(exercise.formatValue(it).en, session.auditionEffectFor(it, shown.question, level))
                    }
                    heardAgain + play("asked", shown.question.effect)
                }
            }
        }.collect(Collectors.toList()).flatten()
    }

    /** The loop once round from here, without moving it. */
    private fun hear(material: ProgramMaterial): FloatArray {
        val loop: LoopBuffer = material.loop
        val start = loop.position
        return FloatArray(loop.loopFrames * 2).also { loop.read(it, loop.loopFrames); loop.seek(start) }
    }

    private val played: List<Played> get() = results ?: everythingPlayed().also { results = it }

    private companion object {
        private var results: List<Played>? = null

        /** About the smallest difference in loudness people notice in music. */
        const val CLUE_DB = 1.0

        /** In a loop of about 20 seconds. */
        const val CRACKLE_MS = 2.0
    }
}
