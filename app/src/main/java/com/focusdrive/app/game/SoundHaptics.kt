package com.focusdrive.app.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundHaptics(context: Context) {
    @Volatile var soundEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true

    private val audioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "focusdrive-audio").apply { isDaemon = true }
    }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private fun playTone(freqHz: Double, durationMs: Int, volume: Double = 0.22) {
        if (!soundEnabled || audioExecutor.isShutdown) return
        audioExecutor.execute {
            if (!soundEnabled) return@execute
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(120)
                val buffer = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 14.0)
                    val sample = sin(2.0 * PI * freqHz * t) * env * volume
                    buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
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
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                try {
                    track.write(buffer, 0, buffer.size)
                    track.play()
                    Thread.sleep(durationMs.toLong() + 20L)
                    track.stop()
                } finally {
                    track.release()
                }
            } catch (_: Throwable) {
                // Ignore transient audio device errors
            }
        }
    }

    private fun vibrate(ms: Long, amplitude: Int = 140) {
        if (!hapticsEnabled || vibrator == null || !vibrator.hasVibrator()) return
        try {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, amplitude))
        } catch (_: Throwable) {
            // Safe no-op on restricted devices
        }
    }

    fun playSteer() {
        playTone(300.0, 45, 0.08)
        vibrate(10, 70)
    }

    fun playTargetHit(streak: Int) {
        val base = 520.0 + (streak.coerceAtMost(8) * 35.0)
        playTone(base, 110, 0.22)
        vibrate(18, 130)
    }

    fun playTapHit() {
        playTone(760.0, 110, 0.24)
        vibrate(22, 160)
    }

    fun playFalseAlarm() {
        playTone(210.0, 160, 0.24)
        vibrate(32, 180)
    }

    fun playNoGoError() {
        playTone(155.0, 210, 0.28)
        vibrate(55, 220)
    }

    fun playCollision() {
        playTone(110.0, 230, 0.30)
        vibrate(70, 255)
    }

    fun playRuleSwitch() {
        playTone(440.0, 90, 0.20)
        playTone(660.0, 140, 0.20)
        vibrate(28, 150)
    }

    fun playPromptAppear(isNoGo: Boolean) {
        playTone(if (isNoGo) 240.0 else 640.0, 85, 0.16)
    }

    fun playSessionComplete() {
        playTone(523.25, 140, 0.22)
        playTone(659.25, 180, 0.22)
    }

    fun release() {
        audioExecutor.shutdownNow()
    }
}
