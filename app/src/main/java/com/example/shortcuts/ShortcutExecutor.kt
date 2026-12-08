package com.example.shortcuts

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.speech.RecognizerIntent
import android.view.KeyEvent
import com.example.data.CompanionSettings
import com.example.data.EarbudChannel
import com.example.data.GestureTrigger
import com.example.data.LaunchableAppInfo
import com.example.data.ShortcutAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ShortcutExecutor(private val context: Context) {

    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    @Volatile
    var lastSyntheticMediaKeyTimeMs: Long = 0L
        private set

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                cameraManager?.registerTorchCallback(
                    object : CameraManager.TorchCallback() {
                        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                            _isTorchOn.value = enabled
                        }
                    },
                    null
                )
            }
        }
    }

    /**
     * Executes the action configured for ([channel], [trigger]) with fallback to (ANY, [trigger]).
     * Returns true if a custom action was executed, or false if the gesture is mapped to NONE.
     */
    fun executeGesture(
        channel: EarbudChannel,
        trigger: GestureTrigger,
        keyLabel: String,
        settings: CompanionSettings,
        onToggleBassBoost: (() -> String)? = null,
        logIfNone: Boolean = false
    ): Boolean {
        val action = settings.resolveAction(channel, trigger)
        val gestureTag = "${channel.name}:${trigger.name} ($keyLabel)"

        if (action == ShortcutAction.NONE) {
            if (logIfNone) {
                MediaButtonLogStore.append(
                    keyEventName = gestureTag,
                    actionTaken = "Default Behavior",
                    resultDetail = "No custom override assigned"
                )
            }
            return false
        }

        val (actionTitle, detail) = when (action) {
            ShortcutAction.TOGGLE_FLASHLIGHT -> "Toggle Flashlight" to toggleFlashlight()
            ShortcutAction.LAUNCH_APP -> {
                val appTitle = settings.targetAppLabel.ifBlank { "App" }
                "Launch $appTitle" to launchApp(settings.targetAppPackage, settings.targetAppLabel)
            }
            ShortcutAction.PLAY_PAUSE_MEDIA -> "Play / Pause" to dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            ShortcutAction.NEXT_TRACK -> "Next Track" to dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            ShortcutAction.PREVIOUS_TRACK -> "Previous Track" to dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            ShortcutAction.VOLUME_UP -> "Volume Up" to adjustVolume(AudioManager.ADJUST_RAISE)
            ShortcutAction.VOLUME_DOWN -> "Volume Down" to adjustVolume(AudioManager.ADJUST_LOWER)
            ShortcutAction.TRIGGER_ASSISTANT -> "Google Assistant" to triggerAssistant()
            ShortcutAction.TOGGLE_EQ_BASS_BOOST -> {
                val boostDetail = onToggleBassBoost?.invoke() ?: "Bass boost toggled"
                "Toggle EQ Bass Boost" to boostDetail
            }
            ShortcutAction.NONE -> "Default Behavior" to "None"
        }

        MediaButtonLogStore.append(
            keyEventName = gestureTag,
            actionTaken = actionTitle,
            resultDetail = detail
        )
        return true
    }

    fun dispatchSinglePlayPauseFallback() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun toggleFlashlight(): String {
        val manager = cameraManager ?: return "CameraManager unavailable"
        return runCatching {
            val flashCameraId = manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "No camera flash hardware found"

            val nextState = !_isTorchOn.value
            manager.setTorchMode(flashCameraId, nextState)
            _isTorchOn.value = nextState
            if (nextState) "Flashlight turned ON" else "Flashlight turned OFF"
        }.getOrElse { error ->
            "Torch failed: ${error.localizedMessage ?: "Unavailable"}"
        }
    }

    private fun dispatchMediaKey(keyCode: Int): String {
        val am = audioManager ?: return "AudioManager unavailable"
        return runCatching {
            val now = SystemClock.uptimeMillis()
            lastSyntheticMediaKeyTimeMs = now
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            "Dispatched ${KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")}"
        }.getOrElse { error ->
            "Media key failed: ${error.localizedMessage ?: "Error"}"
        }
    }

    private fun adjustVolume(direction: Int): String {
        val am = audioManager ?: return "AudioManager unavailable"
        return runCatching {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (direction == AudioManager.ADJUST_RAISE) "Volume Up ($current/$max)"
            else "Volume Down ($current/$max)"
        }.getOrElse { error ->
            "Volume adjust failed: ${error.localizedMessage ?: "Error"}"
        }
    }

    private fun triggerAssistant(): String {
        return runCatching {
            val voiceIntent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (voiceIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(voiceIntent)
                "Assistant launched"
            } else {
                val fallback = Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                "Voice search launched"
            }
        }.getOrElse { error ->
            "Assistant unavailable: ${error.localizedMessage ?: "No handler"}"
        }
    }

    private fun launchApp(packageName: String, label: String): String {
        if (packageName.isBlank()) {
            return "No target app selected"
        }
        return runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                "Launched $label"
            } else {
                "$label cannot be launched"
            }
        }.getOrElse { error ->
            "Launch error: ${error.localizedMessage ?: "Failed"}"
        }
    }

    fun queryLaunchableApps(): List<LaunchableAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                LaunchableAppInfo(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}
