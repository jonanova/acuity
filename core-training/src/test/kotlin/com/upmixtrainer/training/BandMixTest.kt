package com.upmixtrainer.training

import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.ProgrammeLoudness
import com.upmixtrainer.dsp.StemMixSource
import com.upmixtrainer.media.BandPassage
import com.upmixtrainer.media.BandRecording
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.stream.Collectors
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/** Mix check and Mix balance on the real band: what is asked about has to be heard. */
class BandMixTest {

    /** The smaller change of the two kinds of speakers. */
    private fun change(a: Hearing.Sound, b: Hearing.Sound) =
        min(Hearing.changeDb(a.full, b.full), Hearing.changeDb(a.small, b.small))

    @Test
    fun `every wrong mix differs audibly from the balanced one and from every other answer`() {
        val exercise = MixCheckExercise()
        // One seed for each passage.
        val seeds = BandPassage.values().map { p -> (0..99).first { BandPassage.values().random(Random(it)) == p } }
        // A few at a time: each holds a dozen mixes in memory.
        val missed = seeds.chunked(3).flatMap { some -> some.parallelStream().map { seed ->
            exercise.levels.distinctBy { l -> l.optionValues.size to exercise.faultDb(MIX_PARTS.first(), l) }.flatMap { level ->
                val question = exercise.nextQuestion(0, level, TaskType.IDENTIFY, true, Random(1))
                val comparison = exercise.renderComparison(question, level, REFERENCE_SAMPLE_RATE, Random(seed))!!
                val sounds = listOf("balanced" to Hearing.analyse(samples(comparison.reference.loop))) +
                    level.optionValues.map { exercise.formatValue(it) to Hearing.analyse(samples(comparison.version(it))) }
                sounds.indices.flatMap { a -> (0 until a).map { b -> sounds[a] to sounds[b] } }
                    .map { (a, b) -> "level ${level.level}, ${BandPassage.values()[seeds.indexOf(seed)]}: ${a.first} / ${b.first}" to change(a.second, b.second) }
                    .filter { it.second < Hearing.AUDIBLE_DB }
            }
        }.collect(Collectors.toList()).flatten() }
        assertTrue(missed.joinToString("\n") { "${it.first}: %.1f dB".format(it.second) }, missed.isEmpty())
    }

    @Test
    fun `every channel is missed when its fader is as little out as it ever starts`() {
        val exercise = MixBalanceExercise()
        val missed = BandPassage.values().flatMap { passage ->
            val all = BandRecording.load(passage)
            exercise.levels.filter { passage in exercise.passagesFor(it) }.parallelStream().flatMap { level ->
            val channels = exercise.channelsFor(level, passage)
            val source = StemMixSource(all.take(channels.size), REFERENCE_SAMPLE_RATE)
            source.setLoudness(-20.0)
            fun heard(): Hearing.Sound {
                val out = FloatArray(source.loopFrames * 2)
                // Once to let the faders arrive.
                repeat(2) { source.seek(0); source.read(out, source.loopFrames) }
                return Hearing.analyse(out)
            }
            val balanced = heard()
            val spread = level.parameter!!
            channels.indices.flatMap { i ->
                listOf(-0.45 * spread, maxOf(0.27 * spread, exercise.toleranceDbFor(level) + 0.5)).mapNotNull { db ->
                    source.setOffsetDb(i, db)
                    val change = change(balanced, heard())
                    source.setOffsetDb(i, 0.0)
                    if (change >= Hearing.AUDIBLE_DB) null
                    else "level ${level.level}, $passage: ${channels[i].name} by %.1f dB changes %.1f dB".format(db, change)
                }
            }.stream()
            }.collect(Collectors.toList())
        }
        assertTrue(missed.joinToString("\n"), missed.isEmpty())
    }

    @Test
    fun `every mix to balance plays at the loudness of the others, and stays below the limiter`() {
        val exercise = MixBalanceExercise()
        for (seed in 0 until 12) {
            val setup = exercise.buildSetup(exercise.levels[seed % 8], Random(seed), REFERENCE_SAMPLE_RATE)
            setup.applyReference()
            val out = FloatArray(setup.source.loopFrames * 2)
            repeat(2) { setup.source.seek(0); setup.source.read(out, setup.source.loopFrames) }
            assertEquals("seed $seed", -20.0, ProgrammeLoudness.lkfs(out, REFERENCE_SAMPLE_RATE), 0.2)
            assertTrue("seed $seed peaks at ${out.maxOf { abs(it) }}", out.maxOf { abs(it) } < 0.89f)
            assertEquals("Kick", setup.channelNames[setup.anchorChannel].en)
            assertTrue(setup.title.en, BandSong.values().any { setup.title.en == "${it.title}, ${it.artist}" })
        }
    }

    @Test
    fun `the song that is named is the one that plays`() {
        // No two songs have loops of the same length.
        val songs = BandPassage.values().groupBy({ BandRecording.load(it, it.channels.take(1)).first().samples.size }, { it.song })
        assertTrue(songs.toString(), songs.values.all { it.distinct().size == 1 })
        fun titleOf(frames: Int) = songs.getValue(frames).first().let { "${it.title}, ${it.artist}" }

        val check = MixCheckExercise()
        val balance = MixBalanceExercise()
        val random = Random(1)
        val named = (0 until 12).map { i ->
            val level = check.levels[i % check.levels.size]
            val question = check.nextQuestion(0, level, TaskType.IDENTIFY, true, Random(1))
            val reference = check.renderComparison(question, level, REFERENCE_SAMPLE_RATE, random)!!.reference
            assertEquals(titleOf(reference.loop.loopFrames), reference.metadata.title.en)
            val setup = balance.buildSetup(balance.levels[i % balance.levels.size], random, REFERENCE_SAMPLE_RATE)
            assertEquals(titleOf(setup.source.loopFrames), setup.title.en)
            setup.title
        }
        assertEquals("$named", BandSong.values().size, named.distinct().size)
    }

    @Test
    fun `mix balance starts wrong and loads none of the listener's songs`() = runBlocking {
        val exercise = MixBalanceExercise()
        for (level in exercise.levels) for (seed in 0 until 5) {
            val setup = exercise.buildSetup(level, Random(seed), REFERENCE_SAMPLE_RATE)
            assertTrue("level ${level.level}, seed $seed", setup.worstErrorDb(setup.startingOffsetsDb) > setup.toleranceDb)
        }
        val pool = MaterialPool(listOf(MaterialReference("test", "1", "A song")), Random(1))
        val shown = TrainingSessionController(exercise, pool, SessionConfig(questionCount = 10))
            .nextQuestion { error("the user's song was loaded") }!!
        assertEquals(BandRecording.SAMPLE_RATE, shown.material.metadata.sampleRate)
    }

    private fun samples(loop: LoopBuffer) = FloatArray(loop.loopFrames * 2).also { loop.seek(0); loop.read(it, loop.loopFrames) }

    private companion object {
        val MIX_PARTS = com.upmixtrainer.dsp.MixPart.values()
    }
}
