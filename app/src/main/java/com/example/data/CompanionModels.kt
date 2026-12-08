package com.example.data

import com.example.util.Constants

enum class EqPreset(val displayName: String, val bandsMb: List<Int>, val defaultBassStrength: Int) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0), 0),
    BASS_BOOST("Bass", listOf(750, 500, 100, -100, 150), 750),
    PODCAST("Vocal", listOf(-300, 150, 650, 500, 150), 100),
    TREBLE_BOOST("Treble", listOf(-100, 0, 250, 650, 850), 200),
    CUSTOM("Custom", listOf(0, 0, 0, 0, 0), 350)
}

enum class BatteryDisplayMode {
    TWS_THREE_SLOT,
    SINGLE_UNIT
}

enum class EarbudChannel {
    ANY,
    LEFT,
    RIGHT
}

enum class GestureTrigger {
    DOUBLE_TAP,
    TRIPLE_TAP,
    LONG_PRESS
}

enum class ShortcutAction {
    NONE,
    TOGGLE_FLASHLIGHT,
    LAUNCH_APP,
    PLAY_PAUSE_MEDIA,
    NEXT_TRACK,
    PREVIOUS_TRACK,
    VOLUME_UP,
    VOLUME_DOWN,
    TRIGGER_ASSISTANT,
    TOGGLE_EQ_BASS_BOOST
}

data class GestureSlot(
    val channel: EarbudChannel,
    val trigger: GestureTrigger
)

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
    val gestureMappings: Map<GestureSlot, ShortcutAction> = mapOf(
        GestureSlot(EarbudChannel.ANY, GestureTrigger.DOUBLE_TAP) to ShortcutAction.TOGGLE_FLASHLIGHT
    ),
    val targetAppPackage: String = "",
    val targetAppLabel: String = "",
    val githubOwner: String = Constants.DEFAULT_GITHUB_OWNER,
    val githubRepo: String = Constants.DEFAULT_GITHUB_REPO,
    val preferredDeviceAddress: String = "",
    val batteryDisplayMode: BatteryDisplayMode = BatteryDisplayMode.TWS_THREE_SLOT,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val dynamicColorEnabled: Boolean = true
) {
    fun actionFor(channel: EarbudChannel, trigger: GestureTrigger): ShortcutAction {
        return gestureMappings[GestureSlot(channel, trigger)] ?: ShortcutAction.NONE
    }

    fun resolveAction(channel: EarbudChannel, trigger: GestureTrigger): ShortcutAction {
        if (channel != EarbudChannel.ANY) {
            val specific = gestureMappings[GestureSlot(channel, trigger)]
            if (specific != null && specific != ShortcutAction.NONE) {
                return specific
            }
        }
        return gestureMappings[GestureSlot(EarbudChannel.ANY, trigger)] ?: ShortcutAction.NONE
    }

    fun activeMappings(): List<Pair<GestureSlot, ShortcutAction>> {
        return gestureMappings.entries
            .filter { it.value != ShortcutAction.NONE }
            .sortedWith(
                compareBy<Map.Entry<GestureSlot, ShortcutAction>> { it.key.channel.ordinal }
                    .thenBy { it.key.trigger.ordinal }
            )
            .map { it.key to it.value }
    }
}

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
    val isCaseLastSeen: Boolean = false,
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
