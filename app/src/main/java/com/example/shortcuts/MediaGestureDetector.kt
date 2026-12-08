package com.example.shortcuts

import android.view.InputDevice
import android.view.KeyEvent
import com.example.data.EarbudChannel
import com.example.data.GestureTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Classifies incoming headset / Bluetooth AVRCP KeyEvents into:
 * - Target channel (`LEFT`, `RIGHT`, or `ANY`) via InputDevice metadata
 * - Gesture trigger (`DOUBLE_TAP`, `TRIPLE_TAP`, `LONG_PRESS`) via keycodes & click-timing windows
 */
class MediaGestureDetector(
    private val scope: CoroutineScope,
    private val onGestureDetected: (channel: EarbudChannel, trigger: GestureTrigger, keyLabel: String) -> Boolean,
    private val onSingleTapFallback: () -> Unit
) {

    private var tapCount = 0
    private var pendingChannel = EarbudChannel.ANY
    private var pendingKeyLabel = "HEADSETHOOK"
    private var tapWindowJob: Job? = null
    private var longPressHandledForDown = false

    fun onKeyEvent(event: KeyEvent): Boolean {
        val label = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
        val channel = detectChannelFromDevice(event.deviceId)

        // Direct multi-tap / assistant keycodes sent by TWS AVRCP firmware
        when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    return onGestureDetected(channel, GestureTrigger.DOUBLE_TAP, label)
                }
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    return onGestureDetected(channel, GestureTrigger.TRIPLE_TAP, label)
                }
                return true
            }
            KeyEvent.KEYCODE_VOICE_ASSIST,
            KeyEvent.KEYCODE_ASSIST -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    return onGestureDetected(channel, GestureTrigger.LONG_PRESS, label)
                }
                return true
            }
        }

        // Multi-click & hold detection for primary button (HEADSETHOOK / PLAY / PAUSE / PLAY_PAUSE)
        val isPrimaryMediaKey = event.keyCode == KeyEvent.KEYCODE_HEADSETHOOK ||
            event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY ||
            event.keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE ||
            event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE

        if (!isPrimaryMediaKey) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.isLongPress || event.repeatCount > 0) {
                if (!longPressHandledForDown) {
                    longPressHandledForDown = true
                    resetTapWindow()
                    onGestureDetected(channel, GestureTrigger.LONG_PRESS, label)
                }
                return true
            }
            longPressHandledForDown = false
            return true
        }

        if (event.action == KeyEvent.ACTION_UP) {
            if (longPressHandledForDown) {
                longPressHandledForDown = false
                return true
            }
            val pressDuration = event.eventTime - event.downTime
            if (pressDuration >= LONG_PRESS_THRESHOLD_MS) {
                resetTapWindow()
                onGestureDetected(channel, GestureTrigger.LONG_PRESS, label)
                return true
            }

            // Record rapid tap and wait briefly for 2x or 3x press
            tapCount += 1
            pendingChannel = channel
            pendingKeyLabel = label
            tapWindowJob?.cancel()

            if (tapCount >= 3) {
                val c = pendingChannel
                val lbl = pendingKeyLabel
                tapCount = 0
                onGestureDetected(c, GestureTrigger.TRIPLE_TAP, lbl)
            } else {
                tapWindowJob = scope.launch {
                    delay(MULTI_TAP_TIMEOUT_MS)
                    val count = tapCount
                    val c = pendingChannel
                    val lbl = pendingKeyLabel
                    tapCount = 0
                    when (count) {
                        2 -> onGestureDetected(c, GestureTrigger.DOUBLE_TAP, lbl)
                        1 -> onSingleTapFallback()
                    }
                }
            }
            return true
        }

        return false
    }

    private fun resetTapWindow() {
        tapWindowJob?.cancel()
        tapWindowJob = null
        tapCount = 0
    }

    private fun detectChannelFromDevice(deviceId: Int): EarbudChannel {
        if (deviceId <= 0) return EarbudChannel.ANY
        val device = InputDevice.getDevice(deviceId) ?: return EarbudChannel.ANY
        val combined = "${device.name.orEmpty()} ${device.descriptor.orEmpty()}".lowercase()
        return when {
            combined.contains("left") || combined.contains("(l)") || combined.contains("_l") -> EarbudChannel.LEFT
            combined.contains("right") || combined.contains("(r)") || combined.contains("_r") -> EarbudChannel.RIGHT
            else -> EarbudChannel.ANY
        }
    }

    companion object {
        private const val LONG_PRESS_THRESHOLD_MS = 600L
        private const val MULTI_TAP_TIMEOUT_MS = 480L
    }
}
