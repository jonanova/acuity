package com.upmixtrainer.training

import com.upmixtrainer.dsp.Loudness
import com.upmixtrainer.dsp.LoopBuffer
import com.upmixtrainer.dsp.PinkNoise
import com.upmixtrainer.dsp.ProgrammeLoudness
import com.upmixtrainer.dsp.StereoEffect
import com.upmixtrainer.media.BandPassage
import com.upmixtrainer.media.BandRecording
import com.upmixtrainer.media.BandSong
import com.upmixtrainer.media.MaterialPool
import com.upmixtrainer.media.MaterialReference
import com.upmixtrainer.media.ProgramMaterial
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Does the sound do what the right answer says, and none of the other answers?
 *
 * The answer is read as the listener reads it, from the words on the button.
 * The sound is measured from outside, without asking the effect for its own
 * setting: a test that compares a setting with itself passes whatever is heard.
 */
class AnswerIsTrueTest {

    /** What the words on a button promise, and what a sound does, on one scale. */
    private class Claim(val read: (String) -> Double, val measure: (StereoEffect) -> Double)

    private val claims: Map<String, Claim> = mapOf(
        "cat01-lowpass" to Claim({ ln(hertz(it)) }) { ln(edgeHz(it, fromTop = true)) },
        "cat02-highpass" to Claim({ ln(hertz(it)) }) { ln(edgeHz(it, fromTop = false)) },
        "cat03-band-id" to Claim({ signedBand(hertz(it), it.endsWith("boost")) }) { effect ->
            val response = responseDb(effect)
            val flat = response.values.sorted()[response.size / 2]
            val (hz, db) = response.maxByOrNull { abs(it.value - flat) }!!
            signedBand(hz, db > flat)
        },
        "cat06-interchannel-level" to Claim({ number(it) * if (it.startsWith("R")) 1 else -1 }) { effect ->
            val (left, right) = levelsDb(play(effect, noise()))
            val (leftBefore, rightBefore) = levelsDb(noise())
            (right - rightBefore) - (left - leftBefore)
        },
        "cat07-interchannel-delay" to Claim({
            number(it) * (if (it.endsWith("ms")) 1000 else 1) * if (it.startsWith("R")) 1 else -1
        }) { rightLagUs(it) },
        "cat08-width" to Claim({ if (it == "Mono") 0.0 else number(it) / 100 }) { effect ->
            sideToMid(play(effect, noise())) / sideToMid(noise())
        },
        "cat13-dynamics" to Claim({ ln(number(it)) }) { effect ->
            // 10 dB more in, and how much more comes out?
            val out = listOf(0.1, 0.1 * sqrt(10.0)).map { peak(play(effect, sine(it)).takeLast(RATE)) }
            ln(10 / (20 * log10(out[1] / out[0])))
        },
        "attr-bright-dull" to Claim({ if (it == "Brighter") 1.0 else -1.0 }) { effect ->
            val response = responseDb(effect)
            if (response.getValue(12_000.0) > response.getValue(1000.0)) 1.0 else -1.0
        },
        "attr-full-thin" to Claim({ if (it == "Fuller") 1.0 else -1.0 }) { effect ->
            val response = responseDb(effect)
            if (response.getValue(60.0) > response.getValue(1000.0)) 1.0 else -1.0
        },
        "attr-coloured" to Claim(::number) { effect ->
            val response = responseDb(effect)
            response.values.max() - response.values.sorted()[response.size / 2]
        },
        // The first thing to arrive is the dry sound; what is missing from it is the wet share.
        "attr-reverberant" to Claim(::number) { effect -> 100 * (1 - impulse(effect)[0]) },
        "attr-noisy" to Claim(::number) { -addedDb(it) },
        "attr-hum" to Claim(::number) { -addedDb(it) },
        "live-room-modes" to Claim({ ln(hertz(it)) }) { effect ->
            ln(responseDb(effect).maxByOrNull { it.value }!!.key)
        },
        "live-stage-wash" to Claim(::number) { arrivals(it).toDouble() },
        "dyn-distortion" to Claim(::number) { clippedDb(it) },
        "dyn-level-match" to Claim({ number(it) * if (it.startsWith("+")) 1 else -1 }) { effect ->
            levelsDb(play(effect, noise())).first - levelsDb(noise()).first
        },
    )

    @Test fun `the sound does what the right answer says, and no other answer on offer fits better`() {
        val wrong = mutableListOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            val claim = claims[exercise.id] ?: continue
            for (level in exercise.levels) {
                val measured = HashMap<String, Double>()
                for (question in everyAnswer(exercise, level)) {
                    val right = question.correctOption.label.en
                    val sound = measured.getOrPut(right) { claim.measure(question.effect!!) }
                    val best = question.options.minByOrNull { abs(claim.read(it.label.en) - sound) }!!.label.en
                    if (best != right) wrong += "${exercise.id} level ${level.level}: \"$right\" sounds like \"$best\""
                }
            }
        }
        assertTrue("The answer that counts is not the one you hear:\n" + wrong.distinct().joinToString("\n"), wrong.isEmpty())
    }

    @Test fun `playing any answer after the question plays that answer, not the right one`() {
        val track = MaterialReference("test", "1", "Noise")
        val wrong = mutableListOf<String>()
        for (exercise in CategoryRegistry.availableExercises) {
            val claim = claims[exercise.id] ?: continue
            val session = TrainingSessionController(exercise, MaterialPool(listOf(track), Random(1)), SessionConfig(compensateLevel = false))
            val shown = runBlocking {
                session.nextQuestion { ProgramMaterial(materialOf(BandSong.MIX_TAPE), LoopBuffer(noise(), RATE)) }
            }!!
            for (option in shown.question.options) {
                val sound = claim.measure(session.auditionEffectFor(option.value, shown.question, shown.level))
                val best = shown.question.options.minByOrNull { abs(claim.read(it.label.en) - sound) }!!.label.en
                if (best != option.label.en) wrong += "${exercise.id}: \"${option.label.en}\" plays \"$best\""
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun `every exercise with answers to choose from is measured`() {
        val chosen = CategoryRegistry.availableExercises.filter { exercise ->
            !exercise.suppliesOwnComparison && exercise.levels.any { exercise.taskTypeFor(it) == TaskType.IDENTIFY }
        }
        assertEquals(chosen.map { it.id }.toSet(), claims.keys)
    }

    /** Mix check mixes the band itself, so its parts are weighed one by one in what is played. */
    @Test fun `the part that moved in the mix is the one the right answer names`() {
        val exercise = MixCheckExercise()
        val names = mapOf("Vocals" to 0, "Instruments" to 1, "Drums" to 2)
        val bands = BandPassage.values().map { partsOf(it) }
        for (level in exercise.levels) {
            val questions = everyAnswer(exercise, level)
            val comparison = exercise.renderComparison(questions.first(), level, RATE, Random(level.level))!!
            val balanced = samples(comparison.reference.loop)
            val band = bands.filter { it[0].size == balanced.size }.minByOrNull { weigh(balanced, it).last() }!!
            val before = weigh(balanced, band)
            for (question in questions) {
                val answer = question.correctOption.label.en
                val asked = samples(comparison.version(question.correctValue!!))
                assertEquals("level ${level.level}, $answer: loudness", ProgrammeLoudness.lkfs(balanced), ProgrammeLoudness.lkfs(asked), 0.1)
                val moved = weigh(asked, band).mapIndexed { part, db -> db - before[part] }
                // Against the other parts: raising one lowers them all together.
                val away = moved.mapIndexed { part, db -> db - (moved.sum() - db) / (moved.size - 1) }
                val most = away.indices.maxByOrNull { abs(away[it]) }!!
                val heard = "level ${level.level}, $answer, but heard: $moved"
                assertEquals(heard, names[answer.substringBefore(" too")] ?: 3, most)
                assertEquals(heard, answer.endsWith("loud") || answer.startsWith("Too much"), away[most] > 0)
            }
        }
    }

    private fun samples(loop: LoopBuffer) = FloatArray(loop.loopFrames * 2).also { loop.seek(0); loop.read(it, loop.loopFrames) }

    /** The band's recorded channels as singers, instruments and drums. */
    private fun partsOf(passage: BandPassage): List<FloatArray> {
        val channels = BandRecording.load(passage)
        return listOf(setOf("Lead vocal", "Backing vocals"), setOf("Bass", "Guitar"), setOf("Kick", "Snare", "Cymbals")).map { names ->
            val out = FloatArray(channels.minOf { it.samples.size } * 2)
            for (channel in channels.filter { it.name in names }) {
                val gain = Math.pow(10.0, channel.balancedLevelDb / 20)
                val angle = (channel.pan + 1) * PI / 4
                for (i in 0 until out.size / 2) {
                    out[i * 2] += (channel.samples[i] * cos(angle) * gain).toFloat()
                    out[i * 2 + 1] += (channel.right[i] * sin(angle) * gain).toFloat()
                }
            }
            out
        }
    }

    /** How loud each part is in [mix], in dB, and last what no part explains: the reverb. */
    private fun weigh(mix: FloatArray, parts: List<FloatArray>): List<Double> {
        fun dot(a: FloatArray, b: FloatArray): Double { var sum = 0.0; for (i in a.indices) sum += a[i].toDouble() * b[i]; return sum }
        // Least squares: the three amounts that leave the least over.
        val rows = Array(3) { r -> DoubleArray(4) { c -> dot(parts[r], if (c < 3) parts[c] else mix) } }
        for (p in 0 until 3) for (r in 0 until 3) if (r != p) {
            val factor = rows[r][p] / rows[p][p]
            for (c in 0 until 4) rows[r][c] -= factor * rows[p][c]
        }
        val amounts = DoubleArray(3) { rows[it][3] / rows[it][it] }
        var left = 0.0
        for (i in mix.indices) left += (mix[i] - (0 until 3).sumOf { amounts[it] * parts[it][i] }).let { it * it }
        return amounts.map { 20 * log10(it.coerceAtLeast(1e-6)) } + 10 * log10(left)
    }

    /** One question for each answer that can be right at [level], as the session asks them. */
    private fun everyAnswer(exercise: Exercise, level: LevelDefinition): List<Question> {
        if (exercise.taskTypeFor(level) != TaskType.IDENTIFY) return emptyList()
        val found = LinkedHashMap<Double, Question>()
        val random = Random(level.level)
        var index = 0
        while (found.size < level.optionValues.size && index < 2000) {
            val question = exercise.nextQuestion(index++, level, TaskType.IDENTIFY, exercise.levelCompensationAvailable, random)
            found.putIfAbsent(question.correctValue!!, question)
        }
        assertEquals("${exercise.id} level ${level.level}: every answer is right at some point", level.optionValues.toSet(), found.keys)
        return found.values.toList()
    }

    private fun number(label: String): Double = Regex("""\d+([.,]\d+)?""").find(label)!!.value.replace(',', '.').toDouble()

    private fun hertz(label: String): Double = number(label) * if ("kHz" in label) 1000 else 1

    /** Bands as steps up from 20 Hz, boosts above zero and cuts below. */
    private fun signedBand(hz: Double, boost: Boolean): Double = ln(hz / 20) * if (boost) 1 else -1

    private fun play(effect: StereoEffect, input: FloatArray): FloatArray {
        val out = input.copyOf()
        effect.prepare(RATE)
        effect.reset()
        effect.process(out, out.size / 2)
        return out
    }

    private fun noise() = PinkNoise.stereoBuffer(RATE * 2, leftSeed = 12, rightSeed = 13).also { Loudness.normaliseInPlace(it) }

    private fun sine(amplitude: Double) = FloatArray(RATE * 6) { (amplitude * sin(2 * PI * 1000 * (it / 2) / RATE)).toFloat() }

    private fun peak(samples: List<Float>): Double = samples.maxOf { abs(it) }.toDouble()

    private fun levelsDb(stereo: FloatArray): Pair<Double, Double> {
        val power = DoubleArray(2)
        for (i in stereo.indices) power[i % 2] += stereo[i].toDouble() * stereo[i]
        return 10 * log10(power[0]) to 10 * log10(power[1])
    }

    private fun sideToMid(stereo: FloatArray): Double {
        var side = 0.0
        var mid = 0.0
        for (i in stereo.indices step 2) {
            side += (stereo[i] - stereo[i + 1]).toDouble().let { it * it }
            mid += (stereo[i] + stereo[i + 1]).toDouble().let { it * it }
        }
        return sqrt(side / mid)
    }

    /** What was added to the programme, against the programme. */
    private fun addedDb(effect: StereoEffect): Double {
        val input = noise()
        val added = play(effect, input).let { out -> FloatArray(out.size) { out[it] - input[it] } }
        return levelsDb(added).first - levelsDb(input).first
    }

    private fun impulse(effect: StereoEffect): DoubleArray {
        val out = play(effect, FloatArray(IMPULSE * 2).also { it[0] = 1f; it[1] = 1f })
        return DoubleArray(IMPULSE) { out[it * 2].toDouble() }
    }

    /** Level at frequencies 1/24 octave apart, and at the ones asked for by name. */
    private fun responseDb(effect: StereoEffect): Map<Double, Double> {
        val re = impulse(effect)
        val im = DoubleArray(IMPULSE)
        transform(re, im)
        val grid = generateSequence(25.0) { it * Math.pow(2.0, 1 / 24.0) }.takeWhile { it < 18_000 } + sequenceOf(60.0, 1000.0, 12_000.0)
        return grid.associateWith { hz ->
            val k = (hz * IMPULSE / RATE).toInt()
            20 * log10(hypot(re[k], im[k]).coerceAtLeast(1e-9))
        }
    }

    /** Where a filter has taken 3 dB off, coming from the side it lets through. */
    private fun edgeHz(effect: StereoEffect, fromTop: Boolean): Double {
        val response = responseDb(effect).toSortedMap()
        val passing = response.values.max()
        val kept = response.filterValues { it > passing - 3 }.keys
        return if (fromTop) kept.max() else kept.min()
    }

    private fun rightLagUs(effect: StereoEffect): Double {
        val mono = PinkNoise(5).let { generator -> FloatArray(RATE) { generator.next().toFloat() * 0.1f } }
        val out = play(effect, FloatArray(RATE * 2) { mono[it / 2] })
        fun match(lag: Int): Double {
            var sum = 0.0
            for (i in 6000 until 6000 + 8192) sum += out[(i - maxOf(0, lag)) * 2].toDouble() * out[(i - maxOf(0, -lag)) * 2 + 1]
            return sum
        }
        // A lag of the right channel: what the left plays now, the right plays later.
        return (-5200..5200).maxByOrNull { match(it) }!! * 1_000_000.0 / RATE
    }

    /** Separate arrivals of one short click. */
    private fun arrivals(effect: StereoEffect): Int {
        val out = impulse(effect)
        val first = abs(out[0])
        var count = 0
        var quietUntil = 0
        for (i in out.indices) if (i >= quietUntil && abs(out[i]) > first * 0.05) {
            count++
            quietUntil = i + 12
        }
        return count
    }

    /** How far a sine is cut below its own peak, from the share of time it spends at the ceiling. */
    private fun clippedDb(effect: StereoEffect): Double {
        val end = play(effect, sine(0.5)).takeLast(RATE / 5)
        val ceiling = peak(end) * 0.995
        val share = end.count { abs(it) >= ceiling }.toDouble() / end.size
        return -20 * log10(sin(PI / 2 * (1 - share)))
    }

    private companion object {
        const val RATE = REFERENCE_SAMPLE_RATE
        const val IMPULSE = 1 shl 17
    }
}
