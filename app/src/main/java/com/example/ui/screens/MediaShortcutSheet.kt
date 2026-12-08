package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CompanionSettings
import com.example.data.EarbudChannel
import com.example.data.GestureTrigger
import com.example.data.LaunchableAppInfo
import com.example.data.MediaEventLog
import com.example.data.ShortcutAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaShortcutSheet(
    settings: CompanionSettings,
    isTorchOn: Boolean,
    installedApps: List<LaunchableAppInfo>,
    mediaLogs: List<MediaEventLog>,
    onDismiss: () -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onSetGestureAction: (EarbudChannel, GestureTrigger, ShortcutAction) -> Unit,
    onSelectTargetApp: (LaunchableAppInfo) -> Unit,
    onTestGesture: (EarbudChannel, GestureTrigger) -> Unit,
    onClearLogs: () -> Unit
) {
    var selectedChannel by remember { mutableStateOf(EarbudChannel.ANY) }
    var selectedTrigger by remember { mutableStateOf(GestureTrigger.DOUBLE_TAP) }
    var showAppPicker by remember { mutableStateOf(false) }

    val currentAssignedAction = settings.actionFor(selectedChannel, selectedTrigger)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shortcut_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.shortcut_sheet_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.backgroundServiceEnabled,
                    onCheckedChange = onToggleBackgroundService,
                    modifier = Modifier.testTag("sheet_background_service_switch")
                )
            }

            HorizontalDivider()

            // Target Earbud / Channel Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.channel_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EarbudChannel.entries.forEach { channel ->
                        val label = channelDisplayLabel(channel)
                        FilterChip(
                            selected = selectedChannel == channel,
                            onClick = { selectedChannel = channel },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("channel_${channel.name.lowercase()}")
                        )
                    }
                }
            }

            // Gesture Trigger Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.gesture_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GestureTrigger.entries.forEach { trigger ->
                        val hasCustom = settings.actionFor(selectedChannel, trigger) != ShortcutAction.NONE
                        val baseLabel = triggerDisplayLabel(trigger)
                        FilterChip(
                            selected = selectedTrigger == trigger,
                            onClick = { selectedTrigger = trigger },
                            label = {
                                Text(
                                    text = if (hasCustom) "$baseLabel ●" else baseLabel,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("trigger_${trigger.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider()

            // Assigned Action Radio List
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.action_list_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ShortcutAction.entries.forEach { action ->
                    val (title, desc, icon) = actionMeta(action, isTorchOn)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetGestureAction(selectedChannel, selectedTrigger, action) }
                            .padding(vertical = 4.dp)
                            .testTag("shortcut_action_${action.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = currentAssignedAction == action,
                            onClick = { onSetGestureAction(selectedChannel, selectedTrigger, action) }
                        )
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (currentAssignedAction == action) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (currentAssignedAction == ShortcutAction.LAUNCH_APP ||
                settings.activeMappings().any { it.second == ShortcutAction.LAUNCH_APP }
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.target_app_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = settings.targetAppLabel.ifBlank { stringResource(R.string.none_selected) },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showAppPicker = true },
                            modifier = Modifier.testTag("choose_target_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Apps,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.choose_app), maxLines = 1)
                        }
                    }
                }
            }

            // Active Mappings Summary
            val activeMappings = settings.activeMappings()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.active_mappings_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeMappings.isEmpty()) {
                    Text(
                        text = stringResource(R.string.active_mappings_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeMappings.forEach { (slot, action) ->
                            val (actionTitle, _, _) = actionMeta(action, isTorchOn)
                            InputChip(
                                selected = slot.channel == selectedChannel && slot.trigger == selectedTrigger,
                                onClick = {
                                    selectedChannel = slot.channel
                                    selectedTrigger = slot.trigger
                                },
                                label = {
                                    Text(
                                        text = "${channelDisplayLabel(slot.channel)} · ${triggerDisplayLabel(slot.trigger)} → $actionTitle",
                                        maxLines = 1
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.action_none_title),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                onSetGestureAction(slot.channel, slot.trigger, ShortcutAction.NONE)
                                            }
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onTestGesture(selectedChannel, selectedTrigger) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_shortcut_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.simulate_media_press), maxLines = 1)
            }

            if (mediaLogs.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.recent_events),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(onClick = onClearLogs) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.recent_events),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(mediaLogs, key = { it.id }) { log ->
                        Text(
                            text = "${log.timestampLabel} · ${log.keyEventName} → ${log.resultDetail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerModalDialog(
            apps = installedApps,
            onDismiss = { showAppPicker = false },
            onSelectApp = { app ->
                onSelectTargetApp(app)
                showAppPicker = false
            }
        )
    }
}

@Composable
private fun channelDisplayLabel(channel: EarbudChannel): String {
    return when (channel) {
        EarbudChannel.ANY -> stringResource(R.string.channel_any)
        EarbudChannel.LEFT -> stringResource(R.string.channel_left)
        EarbudChannel.RIGHT -> stringResource(R.string.channel_right)
    }
}

@Composable
private fun triggerDisplayLabel(trigger: GestureTrigger): String {
    return when (trigger) {
        GestureTrigger.DOUBLE_TAP -> stringResource(R.string.gesture_double_tap)
        GestureTrigger.TRIPLE_TAP -> stringResource(R.string.gesture_triple_tap)
        GestureTrigger.LONG_PRESS -> stringResource(R.string.gesture_long_press)
    }
}

@Composable
private fun actionMeta(
    action: ShortcutAction,
    isTorchOn: Boolean
): Triple<String, String, ImageVector> {
    return when (action) {
        ShortcutAction.NONE -> Triple(
            stringResource(R.string.action_none_title),
            stringResource(R.string.action_none_desc),
            Icons.Filled.DoNotDisturbOn
        )
        ShortcutAction.TOGGLE_FLASHLIGHT -> Triple(
            stringResource(R.string.shortcut_flashlight_title),
            stringResource(R.string.shortcut_flashlight_desc),
            if (isTorchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff
        )
        ShortcutAction.LAUNCH_APP -> Triple(
            stringResource(R.string.shortcut_launch_app_title),
            stringResource(R.string.shortcut_launch_app_desc),
            Icons.Filled.Apps
        )
        ShortcutAction.PLAY_PAUSE_MEDIA -> Triple(
            stringResource(R.string.action_play_pause_title),
            stringResource(R.string.action_play_pause_desc),
            Icons.Filled.PlayArrow
        )
        ShortcutAction.NEXT_TRACK -> Triple(
            stringResource(R.string.action_next_track_title),
            stringResource(R.string.action_next_track_desc),
            Icons.Filled.SkipNext
        )
        ShortcutAction.PREVIOUS_TRACK -> Triple(
            stringResource(R.string.action_prev_track_title),
            stringResource(R.string.action_prev_track_desc),
            Icons.Filled.SkipPrevious
        )
        ShortcutAction.VOLUME_UP -> Triple(
            stringResource(R.string.action_volume_up_title),
            stringResource(R.string.action_volume_up_desc),
            Icons.AutoMirrored.Filled.VolumeUp
        )
        ShortcutAction.VOLUME_DOWN -> Triple(
            stringResource(R.string.action_volume_down_title),
            stringResource(R.string.action_volume_down_desc),
            Icons.AutoMirrored.Filled.VolumeDown
        )
        ShortcutAction.TRIGGER_ASSISTANT -> Triple(
            stringResource(R.string.action_assistant_title),
            stringResource(R.string.action_assistant_desc),
            Icons.Filled.Mic
        )
        ShortcutAction.TOGGLE_EQ_BASS_BOOST -> Triple(
            stringResource(R.string.action_bass_boost_title),
            stringResource(R.string.action_bass_boost_desc),
            Icons.Filled.Equalizer
        )
    }
}

@Composable
private fun AppPickerModalDialog(
    apps: List<LaunchableAppInfo>,
    onDismiss: () -> Unit,
    onSelectApp: (LaunchableAppInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_target_app)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.search_apps)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectApp(app) }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
