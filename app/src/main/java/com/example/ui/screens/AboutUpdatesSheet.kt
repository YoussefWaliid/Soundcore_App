package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CompanionSettings
import com.example.ota.OtaUpdateState
import com.example.ota.ReleaseInfo
import com.example.ui.theme.LocalAudioMateColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutUpdatesSheet(
    settings: CompanionSettings,
    otaState: OtaUpdateState,
    onDismiss: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSaveRepository: (String, String) -> Unit,
    onCheckForUpdates: (String, String) -> Unit,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onInstallDownloadedApk: (File) -> Unit
) {
    var ownerInput by remember { mutableStateOf(settings.githubOwner) }
    var repoInput by remember { mutableStateOf(settings.githubRepo) }

    LaunchedEffect(settings.githubOwner, settings.githubRepo) {
        ownerInput = settings.githubOwner
        repoInput = settings.githubRepo
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(
                        R.string.app_subtitle_fmt,
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Text(
                text = stringResource(R.string.appearance_language),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.theme_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            AppThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                            AppThemeMode.LIGHT -> stringResource(R.string.theme_light)
                            AppThemeMode.DARK -> stringResource(R.string.theme_dark)
                        }
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("theme_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.language_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val label = when (lang) {
                            AppLanguage.SYSTEM -> stringResource(R.string.lang_system)
                            AppLanguage.ENGLISH -> stringResource(R.string.lang_english)
                            AppLanguage.ARABIC -> stringResource(R.string.lang_arabic)
                        }
                        FilterChip(
                            selected = settings.appLanguage == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("lang_${lang.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = stringResource(R.string.github_ota_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = ownerInput,
                    onValueChange = { ownerInput = it },
                    label = { Text(stringResource(R.string.github_owner_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_owner_input")
                )
                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text(stringResource(R.string.github_repo_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_repo_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSaveRepository(ownerInput, repoInput) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_repo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_save), maxLines = 1)
                }
                Button(
                    onClick = { onCheckForUpdates(ownerInput, repoInput) },
                    enabled = otaState !is OtaUpdateState.Checking && otaState !is OtaUpdateState.Downloading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("check_updates_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_check_now), maxLines = 1)
                }
            }

            OtaStatusSurface(
                otaState = otaState,
                onDownloadAndInstall = onDownloadAndInstall,
                onInstallDownloadedApk = onInstallDownloadedApk
            )
        }
    }
}

@Composable
private fun OtaStatusSurface(
    otaState: OtaUpdateState,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onInstallDownloadedApk: (File) -> Unit
) {
    val semanticColors = LocalAudioMateColors.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (otaState) {
                is OtaUpdateState.Idle -> {
                    Text(
                        text = stringResource(R.string.ota_idle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is OtaUpdateState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.ota_checking),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                is OtaUpdateState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.ota_up_to_date),
                            tint = semanticColors.connected
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.ota_up_to_date),
                                style = MaterialTheme.typography.titleMedium,
                                color = semanticColors.connected
                            )
                            val installedText = stringResource(R.string.ota_installed_fmt, otaState.currentVersion)
                            val latestText = otaState.latestTag?.let {
                                stringResource(R.string.ota_latest_suffix_fmt, it)
                            }.orEmpty()
                            Text(
                                text = installedText + latestText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is OtaUpdateState.UpdateAvailable -> {
                    val release = otaState.release
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NewReleases,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.ota_update_available_fmt, release.tagName),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val sizeLabel = if (release.apkSizeBytes > 0) {
                                String.format("%.1f MB", release.apkSizeBytes / (1024f * 1024f))
                            } else {
                                "APK"
                            }
                            Text(
                                text = "${release.title} · $sizeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Button(
                        onClick = { onDownloadAndInstall(release) },
                        enabled = release.apkDownloadUrl != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_install_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (release.apkDownloadUrl != null) {
                                stringResource(R.string.ota_download_install)
                            } else {
                                stringResource(R.string.ota_no_apk)
                            },
                            maxLines = 1
                        )
                    }
                }

                is OtaUpdateState.Downloading -> {
                    Text(
                        text = stringResource(
                            R.string.ota_downloading_fmt,
                            otaState.release.tagName,
                            (otaState.progress * 100).toInt()
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        progress = { otaState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ota_download_progress")
                    )
                    val downloadedMb = otaState.downloadedBytes / (1024f * 1024f)
                    val totalMb = otaState.totalBytes / (1024f * 1024f)
                    Text(
                        text = String.format("%.1f MB / %.1f MB", downloadedMb, totalMb),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is OtaUpdateState.ReadyToInstall -> {
                    Text(
                        text = stringResource(R.string.ota_ready_to_install_fmt, otaState.release.tagName),
                        style = MaterialTheme.typography.titleMedium,
                        color = semanticColors.connected
                    )
                    Button(
                        onClick = { onInstallDownloadedApk(otaState.apkFile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("install_apk_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.InstallMobile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.ota_install_now), maxLines = 1)
                    }
                }

                is OtaUpdateState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = otaState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
