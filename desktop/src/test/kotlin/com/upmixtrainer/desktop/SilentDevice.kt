package com.upmixtrainer.desktop

import com.upmixtrainer.desktop.audio.PcmEncoder
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.Line
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.Mixer
import javax.sound.sampled.SourceDataLine
import javax.sound.sampled.spi.MixerProvider
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A sound card that plays nothing, so that tests can run the real engine.
 *
 * Registered in `META-INF/services`. Call [use] before anything starts an
 * engine: it makes this the default output and checks that it really is.
 */
class SilentDevice : MixerProvider() {

    private object Info : Mixer.Info("Silent", "test", "test", "1")

    override fun getMixerInfo(): Array<Mixer.Info> = arrayOf(Info)

    override fun getMixer(info: Mixer.Info?): Mixer {
        require(info == null || info === Info)
        return fake("SilentMixer") { method, arguments ->
            when (method) {
                "getMixerInfo" -> Info
                "isLineSupported" -> (arguments[0] as Line.Info).lineClass == SourceDataLine::class.java
                "getLine" -> line()
                "getSourceLineInfo", "getTargetLineInfo" -> emptyArray<Line.Info>()
                else -> null
            }
        }
    }

    companion object {
        /** Sample rates at which the device cannot be opened. */
        val refusedRates: MutableSet<Int> = ConcurrentHashMap.newKeySet()

        /** The sample rate at which it was opened last. */
        @Volatile
        var openedAt = 0
            private set

        /** What opening it at one of the [refusedRates] throws. */
        @Volatile
        var refusal: () -> Exception = ::refused

        private fun refused() = LineUnavailableException("refused")

        /** Of each block: the level of the left and right channel and of what differs between them, and the highest peak. */
        private val blocks = LinkedBlockingQueue<List<Double>>(1_000)

        fun use() {
            refusedRates.clear()
            refusal = ::refused
            System.setProperty(SourceDataLine::class.java.name, SilentDevice::class.java.name)
            val format = AudioFormat(48_000f, 24, 2, true, false)
            val line = AudioSystem.getLine(DataLine.Info(SourceDataLine::class.java, format))
            check(line.toString() == "SilentLine") { "refusing to open a real device: $line" }
        }

        /** RMS level of what is playing now, over both channels. */
        fun level(): Double = sound().let { (left, right) -> sqrt((left * left + right * right) / 2) }

        /**
         * What is playing now: left, right, difference, peak. The first [skip]
         * blocks are left out, because a change made just before is still fading
         * in. The median of the next [listen] ignores the few blocks in which the
         * material fades over its loop point.
         */
        fun sound(skip: Int = 10, listen: Int = 15): List<Double> {
            blocks.clear()
            val heard = List(skip + listen) {
                checkNotNull(blocks.poll(5, TimeUnit.SECONDS)) { "nothing is playing" }
            }.drop(skip)
            return List(4) { part -> heard.map { it[part] }.sorted()[listen / 2] }
        }

        /**
         * [sound] of [writeSteadyTone] once everything has settled. Two seconds
         * are left out, because compressor and distortion need up to one, and then
         * it listens once round the tone, so that it does not matter where it starts.
         */
        fun settledSound(): List<Double> = sound(skip = 200, listen = 188)

        private fun line(): SourceDataLine {
            var bits = 0
            return fake("SilentLine") { method, arguments ->
                when (method) {
                    "open" -> {
                        val format = arguments[0] as AudioFormat
                        if (format.sampleRate.toInt() in refusedRates) throw refusal()
                        bits = format.sampleSizeInBits
                        openedAt = format.sampleRate.toInt()
                        null
                    }

                    "write" -> {
                        // A real line paces the render thread. This one lets it run while a test
                        // listens and rests once there is more than enough: on Windows even the
                        // shortest rest takes about 15 ms, too long to take one after every block.
                        if (!blocks.offer(measure(arguments[0] as ByteArray, bits))) LockSupport.parkNanos(100_000)
                        arguments[2]
                    }

                    else -> null
                }
            }
        }

        private fun measure(block: ByteArray, bits: Int): List<Double> {
            val frames = block.size / (bits / 8) / 2
            var left = 0.0
            var right = 0.0
            var difference = 0.0
            var peak = 0.0
            for (frame in 0 until frames) {
                val l = PcmEncoder.decodeSample(block, frame * 2, bits).toDouble()
                val r = PcmEncoder.decodeSample(block, frame * 2 + 1, bits).toDouble()
                left += l * l
                right += r * r
                difference += (l - r) * (l - r)
                peak = maxOf(peak, abs(l), abs(r))
            }
            return listOf(sqrt(left / frames), sqrt(right / frames), sqrt(difference / frames), peak)
        }

        private inline fun <reified T> fake(
            name: String,
            crossinline answer: (method: String, arguments: Array<Any?>) -> Any?,
        ): T = Proxy.newProxyInstance(
            SilentDevice::class.java.classLoader,
            arrayOf(T::class.java),
        ) { self, method, arguments ->
            when (method.name) {
                "toString" -> name
                "hashCode" -> System.identityHashCode(self)
                "equals" -> self === arguments[0]
                else -> answer(method.name, arguments ?: emptyArray())
            }
        } as T
    }
}

/**
 * Two seconds of a steady tone with whole cycles in every block, so that each
 * block has the same [SilentDevice.level].
 */
fun writeSteadyTone(file: File, sampleRate: Int = 48_000): File {
    val bytes = ByteArray(sampleRate * 2 * 4)
    for (i in 0 until bytes.size / 2) {
        val value = (8_000 * sin(2 * PI * 10 * (i / 2) / 512)).toInt()
        bytes[i * 2] = value.toByte()
        bytes[i * 2 + 1] = (value shr 8).toByte()
    }
    val format = AudioFormat(sampleRate.toFloat(), 16, 2, true, false)
    AudioSystem.write(AudioInputStream(bytes.inputStream(), format, bytes.size / 4L), AudioFileFormat.Type.WAVE, file)
    return file
}
