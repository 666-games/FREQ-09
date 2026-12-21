package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Процедурный синтез звуков рации и тактильный виброотклик (ноль внешних MP3).
 */
class RadioAudioHaptics(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    private val vibrator: Vibrator? = run {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun playSquelch(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) vibratePattern(longArrayOf(0, 18), intArrayOf(0, 90))
        if (soundEnabled) playPcm {
            val samples = (sampleRate * 0.08).toInt()
            ShortArray(samples) { i ->
                val env = 1f - (i.toFloat() / samples)
                val tone = sin(2 * PI * 1480.0 * i / sampleRate) * 0.25
                val noise = (Random.nextDouble(-1.0, 1.0)) * 0.35
                ((tone + noise) * env * Short.MAX_VALUE * 0.45).toInt().toShort()
            }
        }
    }

    fun playIncomingRadio(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) vibratePattern(longArrayOf(0, 14), intArrayOf(0, 60))
        if (soundEnabled) playPcm {
            val samples = (sampleRate * 0.11).toInt()
            ShortArray(samples) { i ->
                val freq = if (i < samples / 2) 1120.0 else 1380.0
                val env = if (i < 120) i / 120f else (1f - i.toFloat() / samples)
                (sin(2 * PI * freq * i / sampleRate) * env * Short.MAX_VALUE * 0.24).toInt().toShort()
            }
        }
    }

    fun playHazardAlert(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) vibratePattern(longArrayOf(0, 55, 50, 85), intArrayOf(0, 180, 0, 230))
        if (soundEnabled) playPcm {
            val samples = (sampleRate * 0.30).toInt()
            ShortArray(samples) { i ->
                val phase = (i / (sampleRate * 0.075).toInt()) % 2
                val freq = if (phase == 0) 880.0 else 660.0
                val env = 1f - (i.toFloat() / samples) * 0.4f
                val sq = if (sin(2 * PI * freq * i / sampleRate) >= 0) 0.5 else -0.5
                (sq * env * Short.MAX_VALUE * 0.22).toInt().toShort()
            }
        }
    }

    fun playDeathFlatline(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) vibratePattern(longArrayOf(0, 420), intArrayOf(0, 255))
        if (soundEnabled) playPcm {
            val samples = (sampleRate * 0.65).toInt()
            ShortArray(samples) { i ->
                val env = if (i > samples * 0.85) (samples - i) / (samples * 0.15f) else 1f
                (sin(2 * PI * 980.0 * i / sampleRate) * env * Short.MAX_VALUE * 0.28).toInt().toShort()
            }
        }
    }

    fun playOrderSent(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) vibratePattern(longArrayOf(0, 22, 24, 22), intArrayOf(0, 120, 0, 140))
        if (soundEnabled) playPcm {
            val samples = (sampleRate * 0.14).toInt()
            ShortArray(samples) { i ->
                val freq = if (i < samples * 0.45) 720.0 else 1080.0
                val noise = Random.nextDouble(-1.0, 1.0) * 0.14
                val env = 1f - (i.toFloat() / samples) * 0.5f
                ((sin(2 * PI * freq * i / sampleRate) * 0.35 + noise) * env * Short.MAX_VALUE * 0.35)
                    .toInt().toShort()
            }
        }
    }

    private fun playPcm(generator: () -> ShortArray) {
        scope.launch {
            runCatching {
                val pcm = generator()
                val byteSize = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteSize.coerceAtLeast(4096))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(((pcm.size * 1000L) / sampleRate) + 80L)
                track.stop()
                track.release()
            }
        }
    }

    private fun vibratePattern(timings: LongArray, amplitudes: IntArray) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(timings, -1)
            }
        }
    }
}
