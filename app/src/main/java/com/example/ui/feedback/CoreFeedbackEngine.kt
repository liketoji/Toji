package com.example.ui.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.view.HapticFeedbackConstants
import android.view.View
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight synthesized audio & haptic feedback strictly for the barebone shell controls.
 * Feature-specific sounds and animations belong inside their respective parent modules.
 */
object CoreFeedbackEngine {
    private const val SAMPLE_RATE = 24_000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun isAudioAllowed(context: Context): Boolean {
        val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        return audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    fun performTap(context: Context, view: View?) {
        view?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (!isAudioAllowed(context)) return
        playToneAsync(
            listOf(
                ToneSegment(startHz = 560.0, endHz = 780.0, durationMs = 28, amplitude = 0.16)
            )
        )
    }

    fun performFetchStart(context: Context, view: View?) {
        view?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        if (!isAudioAllowed(context)) return
        playToneAsync(
            listOf(
                ToneSegment(startHz = 480.0, endHz = 640.0, durationMs = 42, amplitude = 0.18)
            )
        )
    }

    fun performSuccess(context: Context, view: View?) {
        view?.performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
        )
        if (!isAudioAllowed(context)) return
        playToneAsync(
            listOf(
                ToneSegment(startHz = 587.33, endHz = 587.33, durationMs = 55, amplitude = 0.16),
                ToneSegment(startHz = 880.0, endHz = 880.0, durationMs = 95, amplitude = 0.18)
            )
        )
    }

    fun performSoftWarning(context: Context, view: View?) {
        view?.performHapticFeedback(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
        )
        if (!isAudioAllowed(context)) return
        playToneAsync(
            listOf(
                ToneSegment(startHz = 340.0, endHz = 250.0, durationMs = 70, amplitude = 0.15)
            )
        )
    }

    private data class ToneSegment(
        val startHz: Double,
        val endHz: Double,
        val durationMs: Int,
        val amplitude: Double
    )

    private fun playToneAsync(segments: List<ToneSegment>) {
        scope.launch {
            runCatching {
                val totalSamples = segments.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@runCatching
                val pcm = ShortArray(totalSamples)
                var offset = 0
                var phase = 0.0

                for (seg in segments) {
                    val count = (SAMPLE_RATE * seg.durationMs) / 1000
                    for (i in 0 until count) {
                        val t = i.toDouble() / count.coerceAtLeast(1)
                        val freq = seg.startHz + (seg.endHz - seg.startHz) * t
                        phase += 2.0 * PI * freq / SAMPLE_RATE
                        // Crisp fast attack + exponential decay envelope to prevent clicks
                        val attack = (i / (SAMPLE_RATE * 0.004)).coerceIn(0.0, 1.0)
                        val decay = exp(-4.5 * t)
                        val sample = sin(phase) * seg.amplitude * attack * decay
                        pcm[offset++] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }

                val bufferBytes = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val totalDurationMs = segments.sumOf { it.durationMs } + 60L
                kotlinx.coroutines.delay(totalDurationMs)
                track.stop()
                track.release()
            }
        }
    }
}
