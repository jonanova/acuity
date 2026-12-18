package com.upmixtrainer.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Feedback has to behave like feedback, not like an EQ boost.
 *
 * The distinguishing properties are that it *builds*, that it *sustains through
 * silence*, and that it settles at a definite pitch. A filter does none of
 * those, which is why the earlier implementation sounded wrong.
 */
class FeedbackRealismTest {

    private val sampleRate = 48_000

    private fun programme(frames: Int) =
        PinkNoise.stereoBuffer(frames, leftSeed = 11, rightSeed = 12)
            .also { Loudness.normaliseInPlace(it) }

    private fun windowRms(buffer: FloatArray, startFrame: Int, frames: Int): Double {
        var sum = 0.0
        for (frame in startFrame until startFrame + frames) {
            val l = buffer[frame * 2].toDouble()
            val r = buffer[frame * 2 + 1].toDouble()
            sum += l * l + r * r
        }
        return sqrt(sum / (frames * 2))
    }

    /** Level inside a narrow band around [centre], over one window. */
    private fun ringLevelDb(buffer: FloatArray, startFrame: Int, frames: Int, centre: Double): Double {
        val slice = FloatArray(frames * 2)
        System.arraycopy(buffer, startFrame * 2, slice, 0, frames * 2)
        val band = EffectChain(
            listOf(
                CascadedFilterEffect(FilterKind.HIGHPASS, centre * 0.9, FilterSlope.SLOPE_48),
                CascadedFilterEffect(FilterKind.LOWPASS, centre * 1.12, FilterSlope.SLOPE_48),
            ),
        )
        band.prepare(sampleRate)
        band.process(slice, frames)
        return Loudness.rmsDbfs(slice, frames)
    }

    /** Absolute level inside a narrow band around [centre]. */
    private fun bandLevel(buffer: FloatArray, frames: Int, centre: Double): Double {
        val band = buffer.copyOf()
        EffectChain(
            listOf(
                CascadedFilterEffect(FilterKind.HIGHPASS, centre * 0.85, FilterSlope.SLOPE_48),
                CascadedFilterEffect(FilterKind.LOWPASS, centre * 1.18, FilterSlope.SLOPE_48),
            ),
        ).apply { prepare(sampleRate) }.process(band, frames)
        return Loudness.rmsDbfs(band, frames)
    }

    /** Energy in a narrow band around [centre], relative to the whole signal. */
    private fun bandShare(buffer: FloatArray, frames: Int, centre: Double): Double {
        val band = buffer.copyOf()
        val filter = EffectChain(
            listOf(
                CascadedFilterEffect(FilterKind.HIGHPASS, centre * 0.85, FilterSlope.SLOPE_48),
                CascadedFilterEffect(FilterKind.LOWPASS, centre * 1.18, FilterSlope.SLOPE_48),
            ),
        )
        filter.prepare(sampleRate)
        filter.process(band, frames)
        val total = Loudness.rmsDbfs(buffer, frames)
        val inBand = Loudness.rmsDbfs(band, frames)
        return inBand - total
    }

    @Test
    fun `past unity gain the howl builds and takes over`() {
        // The severe case: the system is unstable and the tone compounds every
        // time round the loop until something limits it.
        val frames = sampleRate * 8
        val centre = 1000.0
        val buffer = programme(frames)
        FeedbackResonanceEffect(centre, loopGainDb = 1.0, ringMixDb = 0.0)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)

        val onset = ringLevelDb(buffer, 0, sampleRate / 8, centre)
        val settled = ringLevelDb(buffer, frames - sampleRate, sampleRate / 2, centre)

        assertTrue(
            "an unstable loop should take over: onset $onset dB, settled $settled dB",
            settled > onset + 6.0,
        )
    }

    @Test
    fun `a howl arrives fast, not over many seconds`() {
        // Real feedback rises quickly once it is past unity. A slow bloom would
        // be easy to catch and would not train anything useful.
        val frames = sampleRate * 8
        val centre = 1000.0
        val buffer = programme(frames)
        FeedbackResonanceEffect(centre, loopGainDb = 1.0, ringMixDb = 0.0)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)

        val settled = ringLevelDb(buffer, frames - sampleRate, sampleRate / 2, centre)
        val afterOneSecond = ringLevelDb(buffer, sampleRate, sampleRate / 2, centre)

        assertTrue(
            "the howl should be most of the way there within a second " +
                "($afterOneSecond dB vs $settled dB)",
            afterOneSecond > settled - 6.0,
        )
    }

    @Test
    fun `loop gain sets how long the ring lasts`() {
        // The perceptual signature of a ring is its decay, and that is what
        // the ladder moves: closer to unity rings longer.
        val longRing = FeedbackResonanceEffect(1000.0, loopGainDb = -0.2).ringDecaySeconds
        val shortRing = FeedbackResonanceEffect(1000.0, loopGainDb = -1.5).ringDecaySeconds

        assertTrue("a ring at -0.2 dB lasted only $longRing s", longRing > shortRing)
        assertTrue("a ring should last a fraction of a second at least", shortRing > 0.05)
    }

    @Test
    fun `a loop past unity never settles`() {
        val howling = FeedbackResonanceEffect(1000.0, loopGainDb = 1.0).ringDecaySeconds
        assertTrue("past unity the ring should not decay at all", howling.isInfinite())
    }

    @Test
    fun `a quieter rung really is quieter`() {
        val frames = sampleRate * 8
        val centre = 1000.0

        fun settledAt(ringMixDb: Double): Double {
            val buffer = programme(frames)
            FeedbackResonanceEffect(centre, loopGainDb = -0.4, ringMixDb = ringMixDb)
                .apply { prepare(sampleRate) }
                .process(buffer, frames)
            return ringLevelDb(buffer, frames - sampleRate, sampleRate / 2, centre)
        }

        val loud = settledAt(6.0)
        val quiet = settledAt(-12.0)
        assertTrue("a -12 dB ring ($quiet) should sit below a +6 dB one ($loud)", quiet < loud - 4.0)
    }

    @Test
    fun `below unity the ring follows the programme instead of becoming a tone`() {
        // The complaint that led here: a constant-level ring sounds like a sine
        // generator. A real one is excited by the music and decays between
        // excitations, so its level must vary with the programme.
        val frames = sampleRate * 8
        val centre = 1000.0
        val buffer = programme(frames)

        // Silence the middle third: a ring must die away there, a tone would not.
        for (frame in frames / 3 until frames * 2 / 3) {
            buffer[frame * 2] = 0f
            buffer[frame * 2 + 1] = 0f
        }

        FeedbackResonanceEffect(centre, loopGainDb = -0.5, ringMixDb = 0.0)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)

        val duringMusic = ringLevelDb(buffer, sampleRate / 4, sampleRate / 4, centre)
        val deepInSilence = ringLevelDb(buffer, frames * 3 / 5, sampleRate / 4, centre)

        assertTrue(
            "the ring did not decay in the gap ($duringMusic then $deepInSilence)",
            deepInSilence < duringMusic - 12.0,
        )
    }

    @Test
    fun `feedback keeps ringing after the programme stops`() {
        // The property a boost filter can never have, and the one an engineer
        // actually notices first.
        val frames = sampleRate * 6
        val buffer = programme(frames)
        // Silence the second half: only feedback can survive there.
        for (frame in frames / 2 until frames) {
            buffer[frame * 2] = 0f
            buffer[frame * 2 + 1] = 0f
        }

        val effect = FeedbackResonanceEffect(frequencyHz = 800.0, loopGainDb = 1.0)
        effect.prepare(sampleRate)
        effect.process(buffer, frames)

        val duringSilence = windowRms(buffer, frames - sampleRate, sampleRate / 2)
        assertTrue(
            "nothing was left howling once the music stopped ($duringSilence)",
            duringSilence > 1e-3,
        )
    }

    @Test
    fun `the howl settles on the frequency that is feeding back`() {
        val frames = sampleRate * 6
        val buffer = programme(frames)
        val target = 1000.0
        val effect = FeedbackResonanceEffect(frequencyHz = target, loopGainDb = 1.0)
        effect.prepare(sampleRate)
        effect.process(buffer, frames)

        val onTarget = bandShare(buffer, frames, target)
        val elsewhere = bandShare(buffer, frames, target * 4)

        assertTrue(
            "the ring is not concentrated at $target Hz (on target $onTarget, elsewhere $elsewhere)",
            onTarget > elsewhere + 12.0,
        )
    }

    @Test
    fun `a loop below unity gain does not run away`() {
        val frames = sampleRate * 4
        val buffer = programme(frames)
        val effect = FeedbackResonanceEffect(frequencyHz = 2000.0, loopGainDb = -3.0)
        effect.prepare(sampleRate)
        effect.process(buffer, frames)

        val early = windowRms(buffer, 0, sampleRate / 2)
        val late = windowRms(buffer, frames - sampleRate, sampleRate / 2)
        assertTrue("a stable loop should not build: $early then $late", late < early * 2.0)
    }

    @Test
    fun `the howl is bounded so the exercise stays safe to listen to`() {
        val frames = sampleRate * 10
        val buffer = programme(frames)
        // Far beyond anything the ladder uses.
        val effect = FeedbackResonanceEffect(frequencyHz = 1250.0, loopGainDb = 3.0)
        effect.prepare(sampleRate)
        effect.process(buffer, frames)

        assertTrue("output must stay finite", buffer.all { it.isFinite() })
        assertTrue(
            "the howl reached ${Loudness.peakDbfs(buffer, frames)} dBFS",
            Loudness.peakDbfs(buffer, frames) < 6.0,
        )
    }

    @Test
    fun `a notch at the ringing frequency stops the howl`() {
        // This is what the listener hears when they audition a correct answer.
        val frames = sampleRate * 6
        val target = 1000.0

        val ringing = programme(frames)
        FeedbackResonanceEffect(target, loopGainDb = 1.0).apply { prepare(sampleRate) }
            .process(ringing, frames)

        val cured = programme(frames)
        EffectChain(
            listOf(
                FeedbackResonanceEffect(target, loopGainDb = 1.0),
                NotchFilterEffect(target, depthDb = 18.0, q = 60.0),
            ),
        ).apply { prepare(sampleRate) }.process(cured, frames)

        // Measured as an absolute band level, not as a share of the whole
        // signal. The share is misleading here: killing the ring also drops
        // total energy by about 6 dB, so a 17 dB cure only looks like 10 dB
        // once it is expressed as a proportion.
        val ringingBand = bandLevel(ringing, frames, target)
        val curedBand = bandLevel(cured, frames, target)

        assertTrue(
            "the notch did not remove the ring ($ringingBand then $curedBand)",
            curedBand < ringingBand - 12.0,
        )
    }

    @Test
    fun `a notch in the wrong place leaves the system howling`() {
        // The lesson behind "Hear yours": a notch on the wrong band does not
        // help, exactly as on a real console.
        val frames = sampleRate * 6
        val target = 1000.0

        val wrongNotch = programme(frames)
        EffectChain(
            listOf(
                FeedbackResonanceEffect(target, loopGainDb = 1.0),
                NotchFilterEffect(250.0, depthDb = 18.0, q = 60.0),
            ),
        ).apply { prepare(sampleRate) }.process(wrongNotch, frames)

        assertTrue(
            "the ring should survive a notch on the wrong band",
            bandShare(wrongNotch, frames, target) > -6.0,
        )
    }

    @Test
    fun `feedback works at every frequency the ladder can ask for`() {
        val frames = sampleRate * 3
        for (frequency in listOf(63.0, 125.0, 500.0, 2000.0, 8000.0, 16000.0)) {
            val buffer = programme(frames)
            val effect = FeedbackResonanceEffect(frequency, loopGainDb = 1.0)
            effect.prepare(sampleRate)
            effect.process(buffer, frames)
            assertTrue(
                "feedback at $frequency Hz produced non-finite output",
                buffer.all { it.isFinite() },
            )
            assertTrue(
                "feedback at $frequency Hz did not ring",
                windowRms(buffer, frames - sampleRate, sampleRate / 2) > 1e-4,
            )
        }
    }

    @Test
    fun `the howl is not a pure tone`() {
        // The complaint that drove this model: a single resonator is a sine
        // oscillator. Real feedback carries the room with it, so there has to
        // be measurable energy at frequencies other than the one ringing.
        val frames = sampleRate * 6
        val target = 1000.0
        val buffer = programme(frames)
        FeedbackResonanceEffect(target, loopGainDb = 1.0)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)

        // Take out the dominant mode; whatever is left is the room.
        val residue = buffer.copyOf()
        EffectChain(listOf(NotchFilterEffect(target, depthDb = 30.0, q = 40.0)))
            .apply { prepare(sampleRate) }
            .process(residue, frames)

        val dominant = bandLevel(buffer, frames, target)
        val secondary = bandLevel(residue, frames, target * 1.5713)

        assertTrue(
            "no secondary modes: dominant $dominant, secondary $secondary",
            secondary > dominant - 30.0,
        )
    }

    @Test
    fun `the ring level moves rather than sitting still`() {
        // A steady tone holds one level. Real feedback swells and dips as the
        // acoustic path changes, and that movement is most of what makes it
        // sound live rather than generated.
        val frames = sampleRate * 8
        val target = 1000.0
        val buffer = programme(frames)
        FeedbackResonanceEffect(target, loopGainDb = 1.0)
            .apply { prepare(sampleRate) }
            .process(buffer, frames)

        // Windows taken after the howl has established, so this measures
        // movement rather than the initial build-up.
        val window = sampleRate / 2
        val levels = (8 until 16).map { ringLevelDb(buffer, it * window, window, target) }
        val swing = levels.max() - levels.min()

        assertTrue("the ring is static (swing ${"%.2f".format(swing)} dB)", swing > 0.5)
    }
}
