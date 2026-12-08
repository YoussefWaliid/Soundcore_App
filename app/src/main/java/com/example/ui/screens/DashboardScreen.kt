package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBluetooth
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BluetoothDeviceState
import com.example.data.CompanionSettings
import com.example.data.ConnectionStatus
import com.example.data.PairedAudioDevice
import com.example.ui.theme.LocalStudioColors

@Composable
fun DashboardScreen(
    bluetoothState: BluetoothDeviceState,
    settings: CompanionSettings,
    isFindEarbudsRinging: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRefreshBluetooth: () -> Unit,
    onSelectPreferredDevice: (String) -> Unit,
    onToggleFindEarbuds: () -> Unit,
    onNavigateToEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            AnimatedVisibility(visible = !bluetoothState.hasPermissions) {
                PermissionBannerCard(
                    onGrantClick = onRequestPermissions
                )
            }
        }

        item {
            HeroDeviceCard(
                bluetoothState = bluetoothState,
                onOpenBluetoothSettings = onOpenBluetoothSettings,
                onRefreshBluetooth = onRefreshBluetooth
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TelemetryTile(
                    title = "BATTERY",
                    value = bluetoothState.batteryLevel?.let { "$it%" } ?: "--",
                    subtitle = bluetoothState.batterySource,
                    accentColor = when {
                        (bluetoothState.batteryLevel ?: 100) <= 20 -> MaterialTheme.colorScheme.error
                        bluetoothState.status == ConnectionStatus.CONNECTED -> studioColors.emeraldActive
                        else -> MaterialTheme.colorScheme.primary
                    },
                    icon = Icons.Filled.BatteryChargingFull,
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    title = "AUDIO CODEC",
                    value = bluetoothState.codecInfo,
                    subtitle = if (bluetoothState.status == ConnectionStatus.CONNECTED) "Active A2DP Stream" else "No active link",
                    accentColor = MaterialTheme.colorScheme.secondary,
                    icon = Icons.Outlined.SurroundSound,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            FindMyEarbudsCard(
                isRinging = isFindEarbudsRinging,
                isConnected = bluetoothState.status == ConnectionStatus.CONNECTED,
                onToggle = onToggleFindEarbuds
            )
        }

        item {
            QuickEqSummaryCard(
                settings = settings,
                onOpenEqualizer = onNavigateToEqualizer
            )
        }

        if (bluetoothState.pairedDevices.isNotEmpty()) {
            item {
                Text(
                    text = "PAIRED AUDIO DEVICES",
                    style = MaterialTheme.typography.labelMedium,
                    color = studioColors.mutedText,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(bluetoothState.pairedDevices, key = { it.address }) { device ->
                PairedDeviceRow(
                    device = device,
                    isPinned = settings.preferredDeviceAddress == device.address,
                    onClick = { onSelectPreferredDevice(device.address) }
                )
            }
        }
    }
}

@Composable
private fun PermissionBannerCard(
    onGrantClick: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.medium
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
                contentDescription = "Bluetooth permissions needed",
                tint = studioColors.cyanGlow
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bluetooth Permission Required",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Grant Bluetooth Connect access to detect Soundcore Life P2i battery and codec telemetry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onGrantClick,
                modifier = Modifier.testTag("grant_bluetooth_permission_button")
            ) {
                Text("Grant")
            }
        }
    }
}

@Composable
private fun HeroDeviceCard(
    bluetoothState: BluetoothDeviceState,
    onOpenBluetoothSettings: () -> Unit,
    onRefreshBluetooth: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    val isConnected = bluetoothState.status == ConnectionStatus.CONNECTED
    val statusColor = if (isConnected) studioColors.emeraldActive else studioColors.mutedText

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, studioColors.cardBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_earbuds_hero_1796735532965),
                    contentDescription = "Anker Soundcore Life P2i studio artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (isConnected) studioColors.emeraldContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        !bluetoothState.isBluetoothEnabled -> Icons.Filled.BluetoothDisabled
                                        isConnected -> Icons.Filled.BluetoothConnected
                                        else -> Icons.Filled.Bluetooth
                                    },
                                    contentDescription = "Connection status",
                                    tint = statusColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when {
                                        !bluetoothState.isBluetoothEnabled -> "BLUETOOTH OFF"
                                        isConnected -> "CONNECTED"
                                        else -> "DISCONNECTED"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }
                        }

                        Text(
                            text = bluetoothState.deviceName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = bluetoothState.deviceAddress.ifBlank { "Pair Soundcore Life P2i via Bluetooth" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    BatteryRingGauge(
                        batteryLevel = bluetoothState.batteryLevel,
                        isConnected = isConnected
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onOpenBluetoothSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bluetooth_settings_button"),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.SettingsBluetooth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bluetooth Settings")
                }

                IconButton(
                    onClick = onRefreshBluetooth,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .testTag("refresh_bluetooth_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh Bluetooth state",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryRingGauge(
    batteryLevel: Int?,
    isConnected: Boolean
) {
    val studioColors = LocalStudioColors.current
    val targetProgress = ((batteryLevel ?: 0).coerceIn(0, 100)) / 100f
    val animatedSweep by animateFloatAsState(
        targetValue = if (isConnected && batteryLevel != null) targetProgress * 360f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "battery_arc"
    )
    val trackColor = studioColors.cardBorder
    val progressColor = when {
        !isConnected || batteryLevel == null -> studioColors.mutedText
        batteryLevel <= 20 -> MaterialTheme.colorScheme.error
        else -> studioColors.cyanGlow
    }

    Box(
        modifier = Modifier.size(84.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animatedSweep > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = batteryLevel?.let { "$it%" } ?: "--",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "BAT",
                style = MaterialTheme.typography.labelSmall,
                color = studioColors.mutedText
            )
        }
    }
}

@Composable
private fun TelemetryTile(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, studioColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = studioColors.mutedText
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FindMyEarbudsCard(
    isRinging: Boolean,
    isConnected: Boolean,
    onToggle: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "sonar")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isRinging) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isRinging) MaterialTheme.colorScheme.error else studioColors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        if (isRinging) MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isRinging) Icons.Filled.NotificationsActive else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Find My Earbuds",
                    tint = if (isRinging) MaterialTheme.colorScheme.error else studioColors.cyanGlow,
                    modifier = Modifier.size(if (isRinging) (24f * pulseScale).dp else 24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isRinging) "Emitting Locator Chime..." else "Find My Earbuds",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isRinging) {
                        "Playing high-frequency ping at max media volume. Tap Stop to restore volume."
                    } else if (isConnected) {
                        "Sends a 3.9 kHz chime to your earbuds & temporarily boosts media volume."
                    } else {
                        "Connect earbuds via A2DP first—plays through active media output."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onToggle,
                modifier = Modifier.testTag("find_earbuds_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRinging) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                )
            ) {
                if (isRinging) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop")
                } else {
                    Text("Ring")
                }
            }
        }
    }
}

@Composable
private fun QuickEqSummaryCard(
    settings: CompanionSettings,
    onOpenEqualizer: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenEqualizer)
            .testTag("quick_eq_card"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, studioColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = "Equalizer preset",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "System-Wide Equalizer",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (settings.eqEnabled) {
                        "${settings.eqPreset.displayName} · Bass ${settings.bassBoostStrength / 10}%"
                    } else {
                        "Bypassed (Flat pass-through)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = onOpenEqualizer) {
                Text("Tune")
            }
        }
    }
}

@Composable
private fun PairedDeviceRow(
    device: PairedAudioDevice,
    isPinned: Boolean,
    onClick: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("paired_device_${device.address}"),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = if (isPinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (device.isConnected) studioColors.emeraldActive.copy(alpha = 0.6f) else studioColors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Headphones,
                contentDescription = device.name,
                tint = if (device.isTargetSoundcore || device.isConnected) studioColors.cyanGlow else studioColors.mutedText
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = studioColors.mutedText
                )
            }
            if (device.isConnected) {
                Text(
                    text = "ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = studioColors.emeraldActive
                )
            } else if (isPinned) {
                Text(
                    text = "PINNED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
