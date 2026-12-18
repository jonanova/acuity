package com.upmixtrainer.dsp

/** Filter steepness expressed the way mixing engineers speak about it. */
enum class FilterSlope(val decibelsPerOctave: Int, val order: Int) {
    SLOPE_12(12, 2),
    SLOPE_24(24, 4),
    SLOPE_48(48, 8);

    companion object {
        fun ofDecibelsPerOctave(value: Int): FilterSlope =
            entries.firstOrNull { it.decibelsPerOctave == value }
                ?: throw IllegalArgumentException("Unsupported slope: $value dB/oct")
    }
}

enum class FilterKind { LOWPASS, HIGHPASS }

/**
 * Butterworth low-pass or high-pass built from cascaded biquad sections.
 *
 * Both channels get their own state so that a stereo signal stays a stereo
 * signal; sharing state would collapse the image and give the listener a cue
 * that has nothing to do with the trained parameter.
 */
class CascadedFilterEffect(
    private val kind: FilterKind,
    cutoffHz: Double,
    slope: FilterSlope,
) : StereoEffect, MagnitudeResponse {

    override val name: String =
        "${kind.name.lowercase()}-${cutoffHz.toInt()}Hz-${slope.decibelsPerOctave}dB"

    var cutoffHz: Double = cutoffHz
        private set

    var slope: FilterSlope = slope
        private set

    private var sampleRate: Int = 0
    private var left: Array<Biquad> = emptyArray()
    private var right: Array<Biquad> = emptyArray()

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        val sections = BiquadDesign.butterworthSectionQs(slope.order)
        left = Array(sections.size) { Biquad() }
        right = Array(sections.size) { Biquad() }
        designCoefficients(sections)
    }

    /**
     * Retune without reallocating. Only safe between render blocks; the render
     * core ducks the output while swapping so any transient is inaudible.
     */
    fun retune(cutoffHz: Double, slope: FilterSlope) {
        val sectionCountChanged = slope.order != this.slope.order
        this.cutoffHz = cutoffHz
        this.slope = slope
        if (sectionCountChanged) {
            prepare(sampleRate)
        } else {
            designCoefficients(BiquadDesign.butterworthSectionQs(slope.order))
        }
    }

    private fun designCoefficients(sectionQs: DoubleArray) {
        if (sampleRate <= 0) return
        for (i in sectionQs.indices) {
            val coefficients = when (kind) {
                FilterKind.LOWPASS -> BiquadDesign.lowpass(cutoffHz, sampleRate, sectionQs[i])
                FilterKind.HIGHPASS -> BiquadDesign.highpass(cutoffHz, sampleRate, sectionQs[i])
            }
            left[i].coefficients = coefficients
            right[i].coefficients = coefficients
        }
    }

    /** Linear magnitude of the whole cascade at [frequencyHz]. */
    fun magnitudeAt(frequencyHz: Double): Double {
        var magnitude = 1.0
        for (section in left) {
            magnitude *= section.coefficients.magnitudeAt(frequencyHz, sampleRate)
        }
        return magnitude
    }

    override fun magnitudeDbAt(frequencyHz: Double): Double =
        linearToDecibels(magnitudeAt(frequencyHz))

    override fun process(buffer: FloatArray, frames: Int) {
        var i = 0
        while (i < frames * 2) {
            var l = buffer[i].toDouble()
            var r = buffer[i + 1].toDouble()
            for (s in left.indices) {
                l = left[s].process(l)
                r = right[s].process(r)
            }
            buffer[i] = l.toFloat()
            buffer[i + 1] = r.toFloat()
            i += 2
        }
    }

    override fun reset() {
        left.forEach { it.reset() }
        right.forEach { it.reset() }
    }
}

/** Single peaking (bell) EQ band: category 3 and 4. */
class PeakingEqEffect(
    frequencyHz: Double,
    q: Double,
    gainDb: Double,
) : StereoEffect, MagnitudeResponse {

    override val name: String = "peak-${frequencyHz.toInt()}Hz-Q$q-${gainDb}dB"

    var frequencyHz: Double = frequencyHz
        private set
    var q: Double = q
        private set
    var gainDb: Double = gainDb
        private set

    private var sampleRate = 0
    private val left = Biquad()
    private val right = Biquad()

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        design()
    }

    fun retune(frequencyHz: Double, q: Double, gainDb: Double) {
        this.frequencyHz = frequencyHz
        this.q = q
        this.gainDb = gainDb
        design()
    }

    private fun design() {
        if (sampleRate <= 0) return
        val coefficients = BiquadDesign.peaking(frequencyHz, sampleRate, q, gainDb)
        left.coefficients = coefficients
        right.coefficients = coefficients
    }

    fun magnitudeAt(frequencyHz: Double): Double =
        left.coefficients.magnitudeAt(frequencyHz, sampleRate)

    override fun magnitudeDbAt(frequencyHz: Double): Double =
        linearToDecibels(magnitudeAt(frequencyHz))

    override fun process(buffer: FloatArray, frames: Int) {
        var i = 0
        while (i < frames * 2) {
            buffer[i] = left.process(buffer[i].toDouble()).toFloat()
            buffer[i + 1] = right.process(buffer[i + 1].toDouble()).toFloat()
            i += 2
        }
    }

    override fun reset() {
        left.reset()
        right.reset()
    }
}

enum class ShelfKind { LOW, HIGH }

/** Low or high shelf: category 5, spectral tilt. */
class ShelfEffect(
    private val kind: ShelfKind,
    cornerHz: Double,
    gainDb: Double,
) : StereoEffect, MagnitudeResponse {

    override val name: String = "${kind.name.lowercase()}shelf-${cornerHz.toInt()}Hz-${gainDb}dB"

    var cornerHz: Double = cornerHz
        private set
    var gainDb: Double = gainDb
        private set

    private var sampleRate = 0
    private val left = Biquad()
    private val right = Biquad()

    override fun prepare(sampleRate: Int) {
        this.sampleRate = sampleRate
        design()
    }

    fun retune(cornerHz: Double, gainDb: Double) {
        this.cornerHz = cornerHz
        this.gainDb = gainDb
        design()
    }

    private fun design() {
        if (sampleRate <= 0) return
        val coefficients = when (kind) {
            ShelfKind.LOW -> BiquadDesign.lowShelf(cornerHz, sampleRate, gainDb)
            ShelfKind.HIGH -> BiquadDesign.highShelf(cornerHz, sampleRate, gainDb)
        }
        left.coefficients = coefficients
        right.coefficients = coefficients
    }

    fun magnitudeAt(frequencyHz: Double): Double =
        left.coefficients.magnitudeAt(frequencyHz, sampleRate)

    override fun magnitudeDbAt(frequencyHz: Double): Double =
        linearToDecibels(magnitudeAt(frequencyHz))

    override fun process(buffer: FloatArray, frames: Int) {
        var i = 0
        while (i < frames * 2) {
            buffer[i] = left.process(buffer[i].toDouble()).toFloat()
            buffer[i + 1] = right.process(buffer[i + 1].toDouble()).toFloat()
            i += 2
        }
    }

    override fun reset() {
        left.reset()
        right.reset()
    }
}
