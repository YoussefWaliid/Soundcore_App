package com.example.data

import com.example.util.Constants

enum class EqPreset(val displayName: String, val bandsMb: List<Int>, val defaultBassStrength: Int) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0), 0),
    BASS_BOOST("Bass", listOf(750, 500, 100, -100, 150), 750),
    PODCAST("Vocal", listOf(-300, 150, 650, 500, 150), 100),
    TREBLE_BOOST("Treble", listOf(-100, 0, 250, 650, 850), 200),
    CUSTOM("Custom", listOf(0, 0, 0, 0, 0), 350)
}

enum class ShortcutAction(val displayName: String, val description: String) {
    TOGGLE_FLASHLIGHT("Toggle Flashlight", "Turns the camera LED torch on or off"),
    LAUNCH_APP("Launch App", "Opens your chosen companion or music app"),
    LOG_ONLY("Log Event Only", "Records media button presses for diagnostics")
}

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage(val languageTag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    ARABIC("ar")
}

data class CompanionSettings(
    val eqEnabled: Boolean = true,
    val eqPreset: EqPreset = EqPreset.BASS_BOOST,
    val bandLevelsMb: List<Int> = EqPreset.BASS_BOOST.bandsMb,
    val bassBoostStrength: Int = 550,
    val backgroundServiceEnabled: Boolean = false,
    val shortcutAction: ShortcutAction = ShortcutAction.TOGGLE_FLASHLIGHT,
    val targetAppPackage: String = "",
    val targetAppLabel: String = "",
    val githubOwner: String = Constants.DEFAULT_GITHUB_OWNER,
    val githubRepo: String = Constants.DEFAULT_GITHUB_REPO,
    val preferredDeviceAddress: String = "",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val dynamicColorEnabled: Boolean = true
)

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class BatteryTelemetry(
    val leftLevel: Int? = null,
    val rightLevel: Int? = null,
    val caseLevel: Int? = null,
    val overallLevel: Int? = null,
    val isLeftCharging: Boolean = false,
    val isRightCharging: Boolean = false,
    val isCaseCharging: Boolean = false,
    val source: String = "Unavailable"
) {
    val hasUntetheredStats: Boolean
        get() = leftLevel != null || rightLevel != null || caseLevel != null

    val hasAnyBatteryData: Boolean
        get() = hasUntetheredStats || overallLevel != null
}

data class PairedAudioDevice(
    val name: String,
    val address: String,
    val isConnected: Boolean
)

data class BluetoothDeviceState(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val deviceName: String = "",
    val deviceAddress: String = "",
    val battery: BatteryTelemetry = BatteryTelemetry(),
    val codecInfo: String = "Standby",
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val pairedDevices: List<PairedAudioDevice> = emptyList()
)

data class MediaEventLog(
    val id: Long,
    val timestampLabel: String,
    val keyEventName: String,
    val actionTaken: String,
    val resultDetail: String
)

data class LaunchableAppInfo(
    val packageName: String,
    val label: String
)
