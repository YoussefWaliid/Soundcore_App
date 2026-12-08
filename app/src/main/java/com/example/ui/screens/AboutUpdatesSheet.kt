package com.example.ui.screens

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
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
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
    onSaveRepository: (String, String) -> Unit,
    onCheckForUpdates: () -> Unit,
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
                    text = "AudioMate",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Multi-Device Bluetooth Companion",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Text(
                text = "GitHub Releases OTA",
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
                    label = { Text("Owner") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("github_owner_input")
                )
                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text("Repository") },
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
                    Text("Save & Check")
                }
                Button(
                    onClick = onCheckForUpdates,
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
                    Text("Check Now")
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
                        text = "Tap Check Now to check GitHub Releases for a newer APK.",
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
                            text = "Checking GitHub Releases...",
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
                            contentDescription = "Up to date",
                            tint = semanticColors.connected
                        )
                        Column {
                            Text(
                                text = "You are up to date",
                                style = MaterialTheme.typography.titleMedium,
                                color = semanticColors.connected
                            )
                            Text(
                                text = "Installed v${otaState.currentVersion}" +
                                    (otaState.latestTag?.let { " · Latest $it" } ?: ""),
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
                            contentDescription = "Update available",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Update Available: ${release.tagName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val sizeLabel = if (release.apkSizeBytes > 0) {
                                String.format("%.1f MB", release.apkSizeBytes / (1024f * 1024f))
                            } else {
                                "APK asset"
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
                            if (release.apkDownloadUrl != null) "Download & Install Update"
                            else "No .apk Asset Attached"
                        )
                    }
                }

                is OtaUpdateState.Downloading -> {
                    Text(
                        text = "Downloading ${otaState.release.tagName} (${(otaState.progress * 100).toInt()}%)",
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
                        text = "Ready to install ${otaState.release.tagName}",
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
                        Text("Install APK Now")
                    }
                }

                is OtaUpdateState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Update error",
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
