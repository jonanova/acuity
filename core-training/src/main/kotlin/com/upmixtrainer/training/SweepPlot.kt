package com.upmixtrainer.training

import com.upmixtrainer.dsp.FeedbackResonanceEffect
import com.upmixtrainer.dsp.NotchFilterEffect
import com.upmixtrainer.dsp.ResponseCurve
import com.upmixtrainer.language.Words

/** The curves beside a question. Both apps ask here, so that neither shows what the other has learned to leave out. */
object SweepPlot {

    /**
     * What a new question shows: its settings to pick from, or the listener's
     * notch at [notchHz]. Nothing where there is no curve to pick, because the
     * answers are "First" and "Second" or the positions of faders.
     */
    fun of(exercise: Exercise, question: Question, level: LevelDefinition, notchHz: Double?): List<ResponseCurve> = when {
        question.isDiscrimination -> emptyList()
        notchHz != null -> curves(notchHz)
        question.isMatch -> emptyList()
        else -> runCatching { exercise.responseCurves(level) }.getOrDefault(emptyList())
    }

    /**
     * The listener's own notch and, once the answer is in, the ringing beside
     * it. Before that nothing else is drawn: it would give the answer away.
     */
    fun curves(notchHz: Double, ringHz: Double? = null): List<ResponseCurve> {
        val notch = NotchFilterEffect(notchHz, depthDb = 15.0, q = DRAWN_Q)
        notch.prepare(SAMPLE_RATE)
        val curves = listOf(ResponseCurve.sample(notch, Words("Notch", "Kerbe"), floorDb = FLOOR_DB))
        if (ringHz == null) return curves

        val ring = FeedbackResonanceEffect(ringHz, ringMixDb = 0.0, q = DRAWN_Q)
        ring.prepare(SAMPLE_RATE)
        return curves + ResponseCurve.sample(ring, Words("Ring", "Pfeifton"), floorDb = FLOOR_DB)
    }

    /**
     * Wider than what is heard: at a Q of 60 the notch would be a line one
     * pixel wide. The plot shows where it points, not how it measures.
     */
    private const val DRAWN_Q = 8.0
    private const val FLOOR_DB = -18.0
    private const val SAMPLE_RATE = 48_000
}
