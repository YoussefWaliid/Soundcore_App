package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class FindEarbudsController(private val context: Context) {

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var chimeJob: Job? = null
    private var savedVolume: Int? = null

    private val _isRinging = MutableStateFlow(false)
    val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

    fun toggle() {
        if (_isRinging.value) stop() else start()
    }

    fun start() {
        if (_isRinging.value) return
        _isRinging.value = true

        audioManager?.let { am ->
            runCatching {
                if (savedVolume == null) {
                    savedVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                }
                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0)
            }
        }

        chimeJob = scope.launch {
            val sampleRate = 44100
            val pulseSamples = generateChimePulse(sampleRate)
            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pulseSamples.size * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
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
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null) {
                stop()
                return@launch
            }

            try {
                track.play()
                while (isActive && _isRinging.value) {
                    track.write(pulseSamples, 0, pulseSamples.size)
                    delay(240)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun stop() {
        _isRinging.value = false
        chimeJob?.cancel()
        chimeJob = null

        val previous = savedVolume
        savedVolume = null
        if (previous != null) {
            runCatching {
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
            }
        }
    }

    private fun generateChimePulse(sampleRate: Int): ShortArray {
        val durationMs = 360
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        val fadeSamples = (sampleRate * 20) / 1000

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            // Dual-harmonic 3.4 kHz + 3.95 kHz piercing locator ping
            val freq = if (i < count / 2) 3400.0 else 3950.0
            val envelope = when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                else -> 1.0
            }
            val wave = sin(2.0 * PI * freq * t)
            samples[i] = (wave * envelope * Short.MAX_VALUE * 0.92).toInt().toShort()
        }
        return samples
    }
}
