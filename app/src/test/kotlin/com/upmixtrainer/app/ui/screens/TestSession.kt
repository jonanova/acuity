package com.upmixtrainer.app.ui.screens

import com.upmixtrainer.app.audio.AudioEngine
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.language.Words
import com.upmixtrainer.media.MaterialCapability
import com.upmixtrainer.media.MaterialCatalog
import com.upmixtrainer.media.MaterialDifficulty
import com.upmixtrainer.media.MaterialKind
import com.upmixtrainer.media.MaterialMetadata
import com.upmixtrainer.media.MaterialProvider
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import com.upmixtrainer.training.FocusPlan
import com.upmixtrainer.training.SessionSummary
import com.upmixtrainer.training.TrainingStatistics
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * A [TrainingViewModel] in use, without a phone: everything is real except the
 * sound device, and what would come out of that can be measured.
 */
class TestSession private constructor(scope: CoroutineScope) {

    private val engine = SilentEngine()
    private val tracks = Tracks()
    val model = TrainingViewModel(engine, MaterialCatalog(listOf(tracks)), scope)
    val state: TrainingUiState get() = model.state.value

    /** What was handed over to be saved, one entry for each time. */
    val recorded = mutableListOf<List<SessionSummary>>()

    /** Starts a session of ten questions at [level]. The first one is still loading then. */
    fun begin(categoryId: String, level: Int = 1) = model.startSession(
        plan = FocusPlan(categoryId),
        materials = listOf(tracks.reference),
        questionCount = 10,
        statistics = TrainingStatistics().recordLevel(categoryId, level),
        onSessionRecorded = { recorded += it },
    )

    /** Starts a session and waits for the first question. */
    suspend fun start(categoryId: String, level: Int = 1) {
        begin(categoryId, level)
        await { it.trial == 1 }
    }

    /** Leaves the only track there is unreadable. */
    fun breakTrack() {
        tracks.broken = true
    }

    /** Selects and confirms answer [index]. */
    fun answer(index: Int) {
        model.select(index)
        model.submit()
    }

    /** Asks for the next question and waits for it. */
    suspend fun next() {
        val trial = state.trial
        model.nextQuestion()
        await { it.trial == trial + 1 }
    }

    suspend fun await(ready: (TrainingUiState) -> Boolean) {
        withTimeout(10_000) { model.state.first(ready) }
    }

    /** Gives everything that is under way more time than it needs. */
    suspend fun settle() = delay(300)

    val isPlaying: Boolean get() = engine.isRunning

    /** How much louder than the track itself is what plays now, in dB. */
    fun heardDb(): Double = engine.heardDb(tracks.material)

    /** What plays during the next second, as samples of the left channel. */
    fun heardSecond(): FloatArray = engine.heardSecond()

    companion object {
        /**
         * Runs [block] on one thread, which stands in for Android's main
         * thread. In the app's own coroutines time passes [speed] times faster.
         */
        fun use(speed: Int = 1, block: suspend TestSession.() -> Unit): Unit = runBlocking {
            val main = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            val scope = CoroutineScope(coroutineContext + SupervisorJob() + FastClock(main, speed))
            try {
                TestSession(scope).block()
            } finally {
                scope.cancel()
            }
        }
    }
}

/** [main], but with every delay cut to a part of its length. */
@OptIn(InternalCoroutinesApi::class)
private class FastClock(private val main: CoroutineDispatcher, private val speed: Int) :
    CoroutineDispatcher(), Delay {

    override fun dispatch(context: CoroutineContext, block: Runnable) = main.dispatch(context, block)

    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) =
        (main as Delay).scheduleResumeAfterDelay(timeMillis / speed, continuation)
}

/** An engine that renders on demand instead of opening the sound device. */
private class SilentEngine : AudioEngine() {

    override var isRunning = false
        private set

    override fun start(sampleRate: Int) {
        this.sampleRate = sampleRate
        renderCore.prepare(sampleRate)
        isRunning = true
    }

    override fun stop() {
        isRunning = false
    }

    fun heardDb(material: ProgramMaterial): Double {
        val block = FloatArray(DEFAULT_BLOCK_FRAMES * 2)
        // Every fade is over after a few blocks.
        repeat(8) { renderCore.render(block, DEFAULT_BLOCK_FRAMES) }
        // Once round the loop, so that it does not matter where it stands.
        val loop = material.loop.another()
        val heard = FloatArray(loop.loopFrames * 2)
        for (start in heard.indices step block.size) {
            val size = minOf(block.size, heard.size - start)
            renderCore.render(block, size / 2)
            block.copyInto(heard, start, 0, size)
        }
        val track = FloatArray(heard.size).also { loop.read(it, loop.loopFrames) }
        return 20 * log10(rms(heard) / rms(track))
    }

    fun heardSecond(): FloatArray {
        val block = FloatArray(DEFAULT_BLOCK_FRAMES * 2)
        repeat(8) { renderCore.render(block, DEFAULT_BLOCK_FRAMES) }
        return FloatArray(sampleRate).also { left ->
            for (i in left.indices) {
                val frame = i % DEFAULT_BLOCK_FRAMES
                if (frame == 0) renderCore.render(block, DEFAULT_BLOCK_FRAMES)
                left[i] = block[frame * 2]
            }
        }
    }
}

fun rms(samples: FloatArray) = sqrt(samples.sumOf { it.toDouble() * it } / samples.size)

/** One track, quiet enough that nothing done to it reaches the limiter. */
private class Tracks : MaterialProvider {

    override val id = "test"
    override val displayName = Words.same("Test")
    override val capability = MaterialCapability.FULL_DSP

    var broken = false

    val reference = MaterialReference(id, "noise", "Noise")
    val material = ProgramMaterial(
        metadata = MaterialMetadata(
            id = "noise",
            title = Words.same("Noise"),
            source = "test",
            licence = "test",
            kind = MaterialKind.USER_IMPORT,
            difficulty = MaterialDifficulty.MEDIUM,
            durationMs = 1000,
            sampleRate = RATE,
            channelCount = 2,
        ),
        loop = LoopBuffer(
            PinkNoise.stereoBuffer(RATE).also { for (i in it.indices) it[i] *= 0.2f },
            RATE,
        ),
    )

    override suspend fun list(query: String?) = listOf(reference)
    override suspend fun load(reference: MaterialReference, targetSampleRate: Int) =
        if (broken) throw IOException("gone") else material

    private companion object {
        const val RATE = 48_000
    }
}
