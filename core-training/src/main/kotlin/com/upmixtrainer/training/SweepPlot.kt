package com.upmixtrainer.training

import com.upmixtrainer.dsp.FeedbackResonanceEffect
import com.upmixtrainer.dsp.NotchFilterEffect
import com.upmixtrainer.dsp.ResponseCurve

/** What a question that is answered with a notch shows as its plot. */
object SweepPlot {

    /**
     * The listener's own notch and, once the answer is in, the ringing beside
     * it. Before that nothing else is drawn: it would give the answer away.
     */
    fun curves(notchHz: Double, ringHz: Double? = null): List<ResponseCurve> {
        val notch = NotchFilterEffect(notchHz, depthDb = 15.0, q = DRAWN_Q)
        notch.prepare(SAMPLE_RATE)
        val curves = listOf(ResponseCurve.sample(notch, "Notch", floorDb = FLOOR_DB))
        if (ringHz == null) return curves

        val ring = FeedbackResonanceEffect(ringHz, ringMixDb = 0.0, q = DRAWN_Q)
        ring.prepare(SAMPLE_RATE)
        return curves + ResponseCurve.sample(ring, "Ring", floorDb = FLOOR_DB)
    }

    /**
     * Wider than what is heard: at a Q of 60 the notch would be a line one
     * pixel wide. The plot shows where it points, not how it measures.
     */
    private const val DRAWN_Q = 8.0
    private const val FLOOR_DB = -18.0
    private const val SAMPLE_RATE = 48_000
}
