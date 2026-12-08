package com.example.shortcuts

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import com.example.data.CompanionSettings
import com.example.data.LaunchableAppInfo
import com.example.data.ShortcutAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ShortcutExecutor(private val context: Context) {

    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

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

    fun execute(keyLabel: String, settings: CompanionSettings) {
        when (settings.shortcutAction) {
            ShortcutAction.TOGGLE_FLASHLIGHT -> {
                val result = toggleFlashlight()
                MediaButtonLogStore.append(
                    keyEventName = keyLabel,
                    actionTaken = "Toggle Flashlight",
                    resultDetail = result
                )
            }
            ShortcutAction.LAUNCH_APP -> {
                val result = launchApp(settings.targetAppPackage, settings.targetAppLabel)
                MediaButtonLogStore.append(
                    keyEventName = keyLabel,
                    actionTaken = "Launch ${settings.targetAppLabel}",
                    resultDetail = result
                )
            }
            ShortcutAction.LOG_ONLY -> {
                MediaButtonLogStore.append(
                    keyEventName = keyLabel,
                    actionTaken = "Diagnostic Log",
                    resultDetail = "Intercepted cleanly"
                )
            }
        }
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
