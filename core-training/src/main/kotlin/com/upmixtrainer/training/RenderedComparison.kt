package com.upmixtrainer.training

import com.upmixtrainer.dsp.ComparisonPath
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.media.ProgramMaterial
import java.util.concurrent.ConcurrentHashMap

/**
 * A question whose two versions the exercise renders itself.
 *
 * Only the reference is rendered up front. A version costs about 4 MB, so each
 * is rendered the first time it is asked for and kept, which also means that
 * hearing an answer again plays the same audio.
 */
class RenderedComparison(
    val reference: ProgramMaterial,
    val referenceWithheld: Boolean,
    private val render: (Double) -> LoopBuffer,
) {
    // Lazy values, so two threads asking for the same option render it once
    // while different options can still render side by side.
    private val versions = ConcurrentHashMap<Double, Lazy<LoopBuffer>>()

    /** The version carrying this option. Rendered once, then reused; safe to call from any thread. */
    fun version(value: Double): LoopBuffer =
        versions.computeIfAbsent(value) { lazy { render(value) } }.value

    /** Whether a path may be played yet. Only a withheld reference before the answer may not. */
    fun canHear(path: ComparisonPath, answered: Boolean): Boolean =
        path != ComparisonPath.A || answered || !referenceWithheld
}
