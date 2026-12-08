package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SettingsBluetooth
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.EqualizerEngineStatus
import com.example.data.BatteryDisplayMode
import com.example.data.BluetoothDeviceState
import com.example.data.CompanionSettings
import com.example.data.ConnectionStatus
import com.example.data.EarbudChannel
import com.example.data.EqPreset
import com.example.data.GestureTrigger
import com.example.data.PairedAudioDevice
import com.example.data.ShortcutAction
import com.example.ui.components.ChargingCaseBatteryGraphic
import com.example.ui.components.EarbudBatteryGraphic
import com.example.ui.components.SingleHeadphoneBatteryGraphic
import com.example.ui.components.batterySemanticColor
import com.example.ui.theme.LocalAudioMateColors

@Composable
fun AudioMateDashboard(
    bluetoothState: BluetoothDeviceState,
    settings: CompanionSettings,
    equalizerStatus: EqualizerEngineStatus,
    isFindEarbudsRinging: Boolean,
    isServiceRunning: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onSelectPreferredDevice: (String) -> Unit,
    onToggleBatteryDisplayMode: () -> Unit,
    onToggleFindEarbuds: () -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onOpenShortcutSheet: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onUpdateBand: (Int, Int) -> Unit,
    onUpdateBassBoost: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeviceSwitcher by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AnimatedVisibility(visible = !bluetoothState.hasPermissions) {
                PermissionCard(onGrantClick = onRequestPermissions)
            }
        }

        item {
            HeroDeviceCard(
                bluetoothState = bluetoothState,
                displayMode = settings.batteryDisplayMode,
                onOpenBluetoothSettings = onOpenBluetoothSettings,
                onOpenDeviceSwitcher = { showDeviceSwitcher = true },
                onToggleDisplayMode = onToggleBatteryDisplayMode
            )
        }

        item {
            QuickActionsRow(
                isFindEarbudsRinging = isFindEarbudsRinging,
                isShortcutServiceEnabled = settings.backgroundServiceEnabled,
                isServiceRunning = isServiceRunning,
                settings = settings,
                onToggleFindEarbuds = onToggleFindEarbuds,
                onToggleBackgroundService = onToggleBackgroundService,
                onOpenShortcutSheet = onOpenShortcutSheet
            )
        }

        item {
            CompactEqualizerCard(
                settings = settings,
                engineStatus = equalizerStatus,
                onToggleEq = onToggleEq,
                onSelectPreset = onSelectPreset,
                onUpdateBand = onUpdateBand,
                onUpdateBassBoost = onUpdateBassBoost
            )
        }
    }

    if (showDeviceSwitcher) {
        DeviceSwitcherDialog(
            devices = bluetoothState.pairedDevices,
            selectedAddress = settings.preferredDeviceAddress,
            onDismiss = { showDeviceSwitcher = false },
            onSelectDevice = { address ->
                onSelectPreferredDevice(address)
                showDeviceSwitcher = false
            }
        )
    }
}

@Composable
private fun PermissionCard(onGrantClick: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Bluetooth,
                contentDescription = stringResource(R.string.perm_bt_title),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.perm_bt_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.perm_bt_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
            Button(
                onClick = onGrantClick,
                modifier = Modifier.testTag("grant_bluetooth_permission_button")
            ) {
                Text(stringResource(R.string.action_allow))
            }
        }
    }
}

@Composable
private fun HeroDeviceCard(
    bluetoothState: BluetoothDeviceState,
    displayMode: BatteryDisplayMode,
    onOpenBluetoothSettings: () -> Unit,
    onOpenDeviceSwitcher: () -> Unit,
    onToggleDisplayMode: () -> Unit
) {
    val semanticColors = LocalAudioMateColors.current
    val isConnected = bluetoothState.status == ConnectionStatus.CONNECTED

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        if (!isConnected) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Headphones,
                        contentDescription = stringResource(R.string.no_device_connected),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = if (bluetoothState.isBluetoothEnabled) {
                        stringResource(R.string.no_device_connected)
                    } else {
                        stringResource(R.string.bluetooth_is_off)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.no_device_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onOpenBluetoothSettings,
                    modifier = Modifier.testTag("bluetooth_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SettingsBluetooth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.open_bluetooth_settings))
                }
            }
        } else {
            val battery = bluetoothState.battery
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = semanticColors.connected.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BluetoothConnected,
                                    contentDescription = stringResource(R.string.status_connected),
                                    tint = semanticColors.connected,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.status_connected),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.connected
                                )
                            }
                        }

                        Text(
                            text = bluetoothState.deviceName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${bluetoothState.codecInfo} · ${bluetoothState.deviceAddress}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (bluetoothState.pairedDevices.size > 1) {
                            IconButton(
                                onClick = onOpenDeviceSwitcher,
                                modifier = Modifier.testTag("switch_device_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Devices,
                                    contentDescription = stringResource(R.string.switch_device_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleDisplayMode,
                            modifier = Modifier.testTag("battery_mode_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = stringResource(R.string.cd_toggle_battery_mode),
                                tint = if (displayMode == BatteryDisplayMode.SINGLE_UNIT) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                if (displayMode == BatteryDisplayMode.TWS_THREE_SLOT) {
                    // Always show TWS 3-column layout: Left Earbud | Elevated Charging Case | Right Earbud
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        HardwareBatterySlot(
                            label = stringResource(R.string.battery_left),
                            level = battery.leftLevel,
                            isCharging = battery.isLeftCharging,
                            isElevated = false,
                            secondaryTag = null,
                            modifier = Modifier.weight(1f),
                            graphic = {
                                EarbudBatteryGraphic(
                                    level = battery.leftLevel,
                                    isCharging = battery.isLeftCharging,
                                    isLeft = true,
                                    modifier = Modifier.size(width = 48.dp, height = 66.dp)
                                )
                            }
                        )
                        HardwareBatterySlot(
                            label = stringResource(R.string.battery_case),
                            level = battery.caseLevel,
                            isCharging = battery.isCaseCharging,
                            isElevated = true,
                            secondaryTag = if (battery.caseLevel != null && battery.isCaseLastSeen) {
                                stringResource(R.string.battery_case_last_seen)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .weight(1.1f)
                                .offset(y = (-6).dp),
                            graphic = {
                                ChargingCaseBatteryGraphic(
                                    level = battery.caseLevel,
                                    isCharging = battery.isCaseCharging,
                                    modifier = Modifier.size(width = 64.dp, height = 78.dp)
                                )
                            }
                        )
                        HardwareBatterySlot(
                            label = stringResource(R.string.battery_right),
                            level = battery.rightLevel,
                            isCharging = battery.isRightCharging,
                            isElevated = false,
                            secondaryTag = null,
                            modifier = Modifier.weight(1f),
                            graphic = {
                                EarbudBatteryGraphic(
                                    level = battery.rightLevel,
                                    isCharging = battery.isRightCharging,
                                    isLeft = false,
                                    modifier = Modifier.size(width = 48.dp, height = 66.dp)
                                )
                            }
                        )
                    }
                } else {
                    // Single-unit Headphone / Speaker mode (manually toggled via ⇄)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SingleHeadphoneBatteryGraphic(
                                level = battery.overallLevel,
                                isCharging = false,
                                modifier = Modifier.size(width = 88.dp, height = 74.dp)
                            )
                            BatteryMetricCaption(
                                label = stringResource(R.string.battery_overall),
                                level = battery.overallLevel,
                                isCharging = false,
                                secondaryTag = stringResource(R.string.battery_mode_single)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            battery.hasUntetheredStats -> stringResource(R.string.battery_source_fmt, battery.source)
                            battery.overallLevel != null -> stringResource(
                                R.string.battery_single_unit_fmt,
                                battery.overallLevel,
                                battery.source
                            )
                            else -> stringResource(R.string.battery_not_reported)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenBluetoothSettings,
                        modifier = Modifier.testTag("bluetooth_settings_button")
                    ) {
                        Text(stringResource(R.string.bt_settings_short), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareBatterySlot(
    label: String,
    level: Int?,
    isCharging: Boolean,
    isElevated: Boolean,
    secondaryTag: String?,
    modifier: Modifier = Modifier,
    graphic: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isElevated) 3.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (isElevated) 14.dp else 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            graphic()
            BatteryMetricCaption(
                label = label,
                level = level,
                isCharging = isCharging,
                secondaryTag = secondaryTag
            )
        }
    }
}

@Composable
private fun BatteryMetricCaption(
    label: String,
    level: Int?,
    isCharging: Boolean,
    secondaryTag: String? = null
) {
    val accent = batterySemanticColor(level, isCharging)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = level?.let { "$it%" } ?: stringResource(R.string.battery_na),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (level != null) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isCharging) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "$label charging",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!secondaryTag.isNullOrBlank()) {
            Text(
                text = secondaryTag,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionsRow(
    isFindEarbudsRinging: Boolean,
    isShortcutServiceEnabled: Boolean,
    isServiceRunning: Boolean,
    settings: CompanionSettings,
    onToggleFindEarbuds: () -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onOpenShortcutSheet: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "find_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val activeMappings = settings.activeMappings()
    val mappingSummary = if (activeMappings.isEmpty()) {
        stringResource(R.string.tap_to_configure)
    } else {
        val parts = mutableListOf<String>()
        for ((slot, action) in activeMappings.take(2)) {
            val trigShort = when (slot.trigger) {
                GestureTrigger.DOUBLE_TAP -> stringResource(R.string.short_double_tap)
                GestureTrigger.TRIPLE_TAP -> stringResource(R.string.short_triple_tap)
                GestureTrigger.LONG_PRESS -> stringResource(R.string.short_long_press)
            }
            val chPrefix = when (slot.channel) {
                EarbudChannel.LEFT -> "L "
                EarbudChannel.RIGHT -> "R "
                EarbudChannel.ANY -> ""
            }
            parts.add("$chPrefix$trigShort: ${shortActionLabel(action)}")
        }
        val extra = if (activeMappings.size > 2) " (+${activeMappings.size - 2})" else ""
        parts.joinToString(" · ") + extra
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onToggleFindEarbuds)
                .testTag("find_earbuds_button"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = if (isFindEarbudsRinging) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isFindEarbudsRinging) MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFindEarbudsRinging) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = stringResource(R.string.find_earbuds),
                        tint = if (isFindEarbudsRinging) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(if (isFindEarbudsRinging) (22f * pulseScale).dp else 22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isFindEarbudsRinging) {
                            stringResource(R.string.stop_ringing)
                        } else {
                            stringResource(R.string.find_earbuds)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isFindEarbudsRinging) {
                            stringResource(R.string.playing_chime)
                        } else {
                            stringResource(R.string.tap_to_locate)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Card(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenShortcutSheet)
                .testTag("media_shortcut_card"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = stringResource(R.string.media_shortcut),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Switch(
                        checked = isShortcutServiceEnabled,
                        onCheckedChange = onToggleBackgroundService,
                        modifier = Modifier.testTag("background_service_switch")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.media_shortcut),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (isServiceRunning || activeMappings.isNotEmpty()) {
                            mappingSummary
                        } else {
                            stringResource(R.string.tap_to_configure)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun shortActionLabel(action: ShortcutAction): String {
    return when (action) {
        ShortcutAction.NONE -> stringResource(R.string.action_none_title)
        ShortcutAction.TOGGLE_FLASHLIGHT -> stringResource(R.string.shortcut_flashlight_title)
        ShortcutAction.LAUNCH_APP -> stringResource(R.string.shortcut_launch_app_title)
        ShortcutAction.PLAY_PAUSE_MEDIA -> stringResource(R.string.action_play_pause_title)
        ShortcutAction.NEXT_TRACK -> stringResource(R.string.action_next_track_title)
        ShortcutAction.PREVIOUS_TRACK -> stringResource(R.string.action_prev_track_title)
        ShortcutAction.VOLUME_UP -> stringResource(R.string.action_volume_up_title)
        ShortcutAction.VOLUME_DOWN -> stringResource(R.string.action_volume_down_title)
        ShortcutAction.TRIGGER_ASSISTANT -> stringResource(R.string.action_assistant_title)
        ShortcutAction.TOGGLE_EQ_BASS_BOOST -> stringResource(R.string.action_bass_boost_title)
    }
}

@Composable
private fun CompactEqualizerCard(
    settings: CompanionSettings,
    engineStatus: EqualizerEngineStatus,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onUpdateBand: (Int, Int) -> Unit,
    onUpdateBassBoost: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Equalizer,
                        contentDescription = stringResource(R.string.equalizer_title),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.equalizer_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (settings.eqEnabled) {
                                stringResource(R.string.eq_active_fmt, presetLabel(settings.eqPreset))
                            } else {
                                stringResource(R.string.eq_bypassed)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = settings.eqEnabled,
                    onCheckedChange = onToggleEq,
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = settings.eqPreset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(presetLabel(preset)) },
                        modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                engineStatus.bands.forEachIndexed { index, spec ->
                    val currentMb = settings.bandLevelsMb.getOrElse(index) { 0 }
                    val dbText = String.format("%+.0f", currentMb / 100f)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${dbText}dB",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (settings.eqEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        CompactVerticalSlider(
                            value = currentMb.toFloat(),
                            valueRange = spec.minLevelMb.toFloat()..spec.maxLevelMb.toFloat(),
                            enabled = settings.eqEnabled,
                            onValueChange = { onUpdateBand(index, it.toInt()) },
                            modifier = Modifier
                                .height(132.dp)
                                .testTag("eq_band_slider_$index")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = spec.frequencyLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.bass_boost),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${settings.bassBoostStrength / 10}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (settings.eqEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = settings.bassBoostStrength.toFloat(),
                    onValueChange = { onUpdateBassBoost(it.toInt()) },
                    valueRange = 0f..1000f,
                    enabled = settings.eqEnabled,
                    modifier = Modifier.testTag("bass_boost_slider")
                )
            }
        }
    }
}

@Composable
private fun presetLabel(preset: EqPreset): String {
    return when (preset) {
        EqPreset.FLAT -> stringResource(R.string.preset_flat)
        EqPreset.BASS_BOOST -> stringResource(R.string.preset_bass)
        EqPreset.PODCAST -> stringResource(R.string.preset_vocal)
        EqPreset.TREBLE_BOOST -> stringResource(R.string.preset_treble)
        EqPreset.CUSTOM -> stringResource(R.string.preset_custom)
    }
}

@Composable
private fun CompactVerticalSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        enabled = enabled,
        modifier = modifier
            .graphicsLayer { rotationZ = 270f }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxWidth
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(
                        x = -(placeable.width / 2 - placeable.height / 2),
                        y = -(placeable.height / 2 - placeable.width / 2)
                    )
                }
            }
    )
}

@Composable
private fun DeviceSwitcherDialog(
    devices: List<PairedAudioDevice>,
    selectedAddress: String,
    onDismiss: () -> Unit,
    onSelectDevice: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_active_device)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                devices.forEach { device ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onSelectDevice(device.address) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = device.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = device.address,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (device.isConnected) {
                            Text(
                                text = stringResource(R.string.status_connected),
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalAudioMateColors.current.connected
                            )
                        } else if (device.address == selectedAddress) {
                            Text(
                                text = stringResource(R.string.status_preferred),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
