package com.upmixtrainer.dsp

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the window hands to the audio thread, and what may come out of it. */
class EffectHandoverTest {

    private class Marked(private val id: Int, private val heard: AtomicInteger) : StereoEffect {
        override val name = "marked-$id"
        override fun prepare(sampleRate: Int) = Unit
        override fun process(buffer: FloatArray, frames: Int) = heard.set(id)
        override fun reset() = Unit
    }

    private object Broken : StereoEffect {
        override val name = "broken"
        override fun prepare(sampleRate: Int) = Unit
        override fun process(buffer: FloatArray, frames: Int) = buffer.fill(Float.NaN)
        override fun reset() = Unit
    }

    private fun core(blockFrames: Int) = RenderCore(blockFrames).apply {
        prepare(48_000)
        setSource(LoopBuffer(FloatArray(9_600) { 0.25f }, 48_000))
        selectedPath = ComparisonPath.B
    }

    @Test
    fun `an effect that is not a number is silent`() {
        val core = core(512)
        core.setEffect(Broken)
        val out = FloatArray(1_024)
        for (path in listOf(ComparisonPath.B, ComparisonPath.A)) {
            core.selectedPath = path
            repeat(8) {
                core.render(out, 512)
                assertTrue("$path passes on NaN", out.none { it.isNaN() })
            }
        }

        // It leaves nothing behind either.
        core.setEffect(BypassEffect)
        repeat(8) { core.render(out, 512) }
        assertEquals(0.25f, out.last(), 1e-3f)
    }

    /**
     * Two effects set one right after the other, while the audio thread takes
     * them over: the later one has to be the one that stays. Blocks of a single
     * frame make the audio thread take over as often as it can.
     */
    @Test
    fun `no effect is lost between the window and the audio thread`() {
        val core = core(1)
        val heard = AtomicInteger(-1)
        val blocks = AtomicLong()
        val running = AtomicBoolean(true)
        val audio = thread {
            val out = FloatArray(2)
            while (running.get()) {
                core.render(out, 1)
                blocks.incrementAndGet()
            }
        }

        val random = Random(3)
        var lost = 0
        var tries = 0
        val end = System.nanoTime() + 3_000_000_000L
        while (System.nanoTime() < end) {
            core.setEffect(Marked(tries * 2, heard))
            repeat(random.nextInt(60)) { Thread.onSpinWait() }
            val last = tries * 2 + 1
            core.setEffect(Marked(last, heard))
            tries += 1

            val from = blocks.get()
            while (blocks.get() < from + 40) Thread.onSpinWait()
            if (heard.get() != last) lost += 1
        }
        running.set(false)
        audio.join()
        assertEquals("lost of $tries", 0, lost)
    }
}
