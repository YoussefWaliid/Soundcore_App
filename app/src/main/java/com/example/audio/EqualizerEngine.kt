package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqualizerBandSpec(
    val index: Int,
    val frequencyLabel: String,
    val minLevelMb: Int,
    val maxLevelMb: Int
)

data class EqualizerEngineStatus(
    val isHardwareAttached: Boolean = false,
    val bands: List<EqualizerBandSpec> = defaultBandSpecs(),
    val statusMessage: String = "Initializing global audio session..."
) {
    companion object {
        fun defaultBandSpecs(): List<EqualizerBandSpec> = listOf(
            EqualizerBandSpec(0, "60 Hz", -1500, 1500),
            EqualizerBandSpec(1, "230 Hz", -1500, 1500),
            EqualizerBandSpec(2, "910 Hz", -1500, 1500),
            EqualizerBandSpec(3, "3.6 kHz", -1500, 1500),
            EqualizerBandSpec(4, "14 kHz", -1500, 1500)
        )
    }
}

class EqualizerEngine {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _engineStatus = MutableStateFlow(EqualizerEngineStatus())
    val engineStatus: StateFlow<EqualizerEngineStatus> = _engineStatus.asStateFlow()

    @Synchronized
    fun ensureInitialized() {
        if (equalizer != null) return

        val eqResult = runCatching {
            Equalizer(0, GLOBAL_AUDIO_SESSION_ID)
        }
        val bassResult = runCatching {
            BassBoost(0, GLOBAL_AUDIO_SESSION_ID)
        }

        val eq = eqResult.getOrNull()
        val bass = bassResult.getOrNull()

        if (eq != null) {
            equalizer = eq
            bassBoost = bass
            val numBands = runCatching { eq.numberOfBands.toInt() }.getOrDefault(5).coerceAtLeast(1)
            val range = runCatching { eq.bandLevelRange }.getOrNull()
            val minMb = range?.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range?.getOrNull(1)?.toInt() ?: 1500

            val specs = (0 until minOf(5, numBands)).map { idx ->
                val centerMilliHz = runCatching { eq.getCenterFreq(idx.toShort()) }.getOrDefault(0)
                val hz = centerMilliHz / 1000
                val label = when {
                    hz >= 1000 -> String.format("%.1f kHz", hz / 1000f).replace(".0 ", " ")
                    hz > 0 -> "$hz Hz"
                    else -> EqualizerEngineStatus.defaultBandSpecs()[idx].frequencyLabel
                }
                EqualizerBandSpec(idx, label, minMb, maxMb)
            }
            val paddedSpecs = if (specs.size == 5) {
                specs
            } else {
                specs + EqualizerEngineStatus.defaultBandSpecs().drop(specs.size)
            }

            _engineStatus.value = EqualizerEngineStatus(
                isHardwareAttached = true,
                bands = paddedSpecs,
                statusMessage = "Attached to global audio mix (Session 0)"
            )
        } else {
            val err = eqResult.exceptionOrNull()?.localizedMessage ?: "AudioEffect restricted on this device"
            _engineStatus.value = EqualizerEngineStatus(
                isHardwareAttached = false,
                bands = EqualizerEngineStatus.defaultBandSpecs(),
                statusMessage = "Session 0 virtual preview ($err)"
            )
        }
    }

    @Synchronized
    fun applySettings(enabled: Boolean, bandLevelsMb: List<Int>, bassBoostStrength: Int) {
        ensureInitialized()
        val eq = equalizer
        val bass = bassBoost

        if (eq != null) {
            runCatching {
                eq.enabled = enabled
                val count = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (i in 0 until minOf(count, bandLevelsMb.size)) {
                    val clamped = bandLevelsMb[i].coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(i.toShort(), clamped)
                }
            }
        }

        if (bass != null) {
            runCatching {
                bass.enabled = enabled && bassBoostStrength > 0
                if (bass.strengthSupported) {
                    bass.setStrength(bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    @Synchronized
    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    companion object {
        private const val GLOBAL_AUDIO_SESSION_ID = 0
    }
}
