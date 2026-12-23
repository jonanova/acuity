package com.upmixtrainer.dsp

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessedVersionSwapTest {
    private fun constant(value: Float) = LoopBuffer(FloatArray(96_000) { value }, 48_000, crossfadeMs = 0.0)
    private val core = RenderCore(512).apply { prepare(48_000); selectedPath = ComparisonPath.B }
    private val heard = mutableListOf<Float>()
    private fun play(blocks: Int) {
        val out = FloatArray(1_024)
        repeat(blocks) { core.render(out, 512); for (i in 0 until 512) heard += out[i * 2] }
    }

    @Test fun `the new version fades in instead of clicking`() {
        core.setSourcePair(constant(0f), constant(0.5f))
        play(4)
        core.setProcessedSource(constant(-0.5f))
        play(6)
        assertEquals(-0.5f, heard.last(), 1e-3f)
        assertTrue(heard.zipWithNext { a, b -> abs(b - a) }.max() < 0.01f)
    }

    @Test fun `the next question does not inherit a queued version`() {
        core.setSourcePair(constant(0f), constant(0.5f))
        play(4)
        core.setProcessedSource(constant(-0.5f))
        core.setSource(constant(0.25f))
        play(8)
        assertEquals(0.25f, heard.last(), 1e-3f)
    }

    @Test fun `clearing the queue during the fade-out still brings the path back`() {
        core.setSourcePair(constant(0f), constant(0.5f))
        play(4)
        core.setProcessedSource(constant(-0.5f))
        play(1) // fade-out is now running
        core.setSourcePair(constant(0f), constant(0.25f))
        play(8)
        assertEquals(0.25f, heard.last(), 1e-3f)
        assertTrue(!core.isSwapping)
    }

    @Test fun `a queued effect and a queued version are applied by one fade`() {
        core.setSourcePair(constant(0f), constant(0.5f))
        play(4)
        core.setProcessedSource(constant(-0.5f))
        core.setEffect(BypassEffect)
        play(6)
        assertEquals(-0.5f, heard.last(), 1e-3f)
        assertTrue(!core.isSwapping)
    }

    @Test fun `a new question during a running fade-out plays at full level`() {
        core.setSourcePair(constant(0f), constant(0.5f))
        play(4)
        core.setProcessedSource(constant(-0.5f))
        play(1)
        core.setSource(constant(0.25f))
        play(8)
        assertEquals(0.25f, heard.last(), 1e-3f)
        assertTrue(!core.isSwapping)
    }

    @Test fun `two versions queued in a row end on the second`() {
        core.setSourcePair(constant(0f), constant(0.5f))
        play(4)
        core.setProcessedSource(constant(-0.5f))
        core.setProcessedSource(constant(0.1f))
        play(8)
        assertEquals(0.1f, heard.last(), 1e-3f)
    }
}
