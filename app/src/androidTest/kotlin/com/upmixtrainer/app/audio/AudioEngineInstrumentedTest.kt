package com.upmixtrainer.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Instrumented tests for AudioEngine.
 * Requires a physical device for accurate latency measurements.
 */
@RunWith(AndroidJUnit4::class)
class AudioEngineInstrumentedTest {

    private lateinit var context: Context
    private lateinit var audioEngine: AudioEngine
    private lateinit var audioManager: AudioManager
    private lateinit var powerManager: PowerManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        audioEngine = AudioEngine(context)
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    @Test
    fun testAudioEngineStartStop() = runBlocking {
        val sampleRate = 48000
        audioEngine.start(sampleRate)

        assertTrue("AudioEngine should be running", audioEngine.isRunning)
        assertEquals("Sample rate should match", sampleRate, audioEngine.sampleRate)

        // Wait a bit for audio to settle
        kotlinx.coroutines.delay(100)

        audioEngine.stop()
        assertTrue("AudioEngine should be stopped", !audioEngine.isRunning)
    }

    @Test
    fun testAudioEngineSetSource() = runBlocking {
        audioEngine.start(48000)

        // Create a simple test signal (1 second of 1kHz sine)
        val durationFrames = 48000
        val signal = FloatArray(durationFrames * 2) // Stereo
        for (i in 0 until durationFrames) {
            val phase = 2.0 * Math.PI * 1000.0 * i / 48000.0
            val sample = Math.sin(phase).toFloat() * 0.1f
            signal[i * 2] = sample
            signal[i * 2 + 1] = sample
        }

        audioEngine.setSource(signal)
        kotlinx.coroutines.delay(200)

        audioEngine.stop()
    }

    @Test
    fun testAudioFocusGain() = runBlocking {
        audioEngine.start(48000)

        // Request audio focus
        val focusRequest = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).run {
            setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build())
            setAcceptsDelayedFocusGain(false)
            setWillPauseWhenDucked(false)
            build()
        }

        val result = audioManager.requestAudioFocus(focusRequest)
        assertEquals("Should gain audio focus", AudioManager.AUDIOFOCUS_REQUEST_GRANTED, result)

        audioEngine.stop()
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    @Test
    fun testAudioFocusTransientLoss() = runBlocking {
        audioEngine.start(48000)

        // Simulate transient focus loss (e.g., notification sound)
        val focusRequest = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).run {
            setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build())
            setAcceptsDelayedFocusGain(true)
            setWillPauseWhenDucked(false)
            build()
        }

        val result = audioManager.requestAudioFocus(focusRequest)
        assertEquals("Should gain transient audio focus", AudioManager.AUDIOFOCUS_REQUEST_GRANTED, result)

        kotlinx.coroutines.delay(500)

        audioEngine.stop()
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    @Test
    fun testWakeLockAcquired() = runBlocking {
        // Verify we can acquire a wake lock
        val wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Acuity::TestWakeLock")
        wakeLock.acquire()
        assertTrue("Wake lock should be held", wakeLock.isHeld)
        wakeLock.release()
    }

    @Test
    fun testAudioTrackLowLatencyMode() = runBlocking {
        // Verify AudioTrack can be created in LOW_LATENCY mode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build())
                .setAudioFormat(AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(48000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()

            assertNotNull("AudioTrack should be created in LOW_LATENCY mode", audioTrack)
            audioTrack.release()
        }
    }

    @Test
    fun testRoundTripLatency() = runBlocking {
        /**
         * Measures approximate round-trip latency by playing a click and recording.
         * Requires physical device with loopback cable or known microphone.
         * This is a placeholder - actual implementation needs hardware loopback.
         */
        audioEngine.start(48000)

        // Play a sharp click
        val clickFrames = 480 // 10ms
        val click = FloatArray(clickFrames * 2)
        click[0] = 1.0f
        click[1] = 1.0f

        audioEngine.setSource(click)
        kotlinx.coroutines.delay(50)

        // In a real test, we'd record from microphone and cross-correlate
        // For now, just verify the engine runs without errors
        assertTrue("AudioEngine running after click", audioEngine.isRunning)

        audioEngine.stop()
    }

    @Test
    fun testMultipleStartStopCycles() = runBlocking {
        repeat(5) {
            audioEngine.start(48000)
            assertTrue("AudioEngine running on cycle $it", audioEngine.isRunning)
            kotlinx.coroutines.delay(50)
            audioEngine.stop()
            assertTrue("AudioEngine stopped on cycle $it", !audioEngine.isRunning)
        }
    }

    @Test
    fun testSampleRateSwitch() = runBlocking {
        // Test switching between common sample rates
        val sampleRates = arrayOf(44100, 48000, 88200, 96000)

        for (rate in sampleRates) {
            audioEngine.start(rate)
            assertEquals("Sample rate should be $rate", rate, audioEngine.sampleRate)
            kotlinx.coroutines.delay(50)
            audioEngine.stop()
        }
    }

    @Test
    fun testAudioEngineSetEffect() = runBlocking {
        audioEngine.start(48000)

        // Test with a simple bypass effect
        audioEngine.setEffect(com.upmixtrainer.dsp.BypassEffect)
        kotlinx.coroutines.delay(100)

        audioEngine.stop()
    }

    @Test
    fun testAudioEnginePauseResume() = runBlocking {
        audioEngine.start(48000)

        // Create test signal
        val signal = FloatArray(48000 * 2)
        for (i in 0 until 48000) {
            signal[i * 2] = 0.1f
            signal[i * 2 + 1] = 0.1f
        }
        audioEngine.setSource(signal)
        kotlinx.coroutines.delay(100)

        audioEngine.isPaused = true
        kotlinx.coroutines.delay(100)

        audioEngine.isPaused = false
        kotlinx.coroutines.delay(100)

        audioEngine.stop()
    }

    @Test
    fun testOutputTrim() = runBlocking {
        audioEngine.start(48000)

        // Test output trim adjustment
        audioEngine.outputTrimDb = -6.0
        kotlinx.coroutines.delay(50)
        audioEngine.outputTrimDb = 0.0
        kotlinx.coroutines.delay(50)

        audioEngine.stop()
    }
}