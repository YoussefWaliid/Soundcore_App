package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.ui.theme.LocalStudioColors
import java.io.File

@Composable
fun AboutUpdatesScreen(
    settings: CompanionSettings,
    otaState: OtaUpdateState,
    onSaveRepository: (String, String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onInstallDownloadedApk: (File) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioColors = LocalStudioColors.current
    var ownerInput by remember { mutableStateOf(settings.githubOwner) }
    var repoInput by remember { mutableStateOf(settings.githubRepo) }

    LaunchedEffect(settings.githubOwner, settings.githubRepo) {
        ownerInput = settings.githubOwner
        repoInput = settings.githubRepo
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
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
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "About Soundcore P2i Companion",
                        tint = studioColors.cyanGlow,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Soundcore P2i Companion",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = studioColors.cyanGlow
                        )
                        Text(
                            text = "Designed for Anker Soundcore Life P2i",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, studioColors.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "GITHUB RELEASES OTA SOURCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = studioColors.mutedText
                    )
                    OutlinedTextField(
                        value = ownerInput,
                        onValueChange = { ownerInput = it },
                        label = { Text("GitHub Owner") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_owner_input")
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("Repository Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_repo_input")
                    )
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
                }
            }
        }

        item {
            OtaStatusCard(
                otaState = otaState,
                onDownloadAndInstall = onDownloadAndInstall,
                onInstallDownloadedApk = onInstallDownloadedApk
            )
        }
    }
}

@Composable
private fun OtaStatusCard(
    otaState: OtaUpdateState,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onInstallDownloadedApk: (File) -> Unit
) {
    val studioColors = LocalStudioColors.current

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, studioColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "UPDATE STATUS",
                style = MaterialTheme.typography.labelMedium,
                color = studioColors.mutedText
            )

            when (otaState) {
                is OtaUpdateState.Idle -> {
                    Text(
                        text = "Tap Check Now to query GitHub Releases for a newer APK build.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is OtaUpdateState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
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
                            tint = studioColors.emeraldActive
                        )
                        Column {
                            Text(
                                text = "You are on the latest version",
                                style = MaterialTheme.typography.titleMedium,
                                color = studioColors.emeraldActive
                            )
                            Text(
                                text = "Installed v${otaState.currentVersion}" +
                                    (otaState.latestTag?.let { " · Latest release $it" } ?: ""),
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
                            contentDescription = "New release available",
                            tint = studioColors.cyanGlow
                        )
                        Column {
                            Text(
                                text = "Update Available: ${release.tagName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = studioColors.cyanGlow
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

                    HorizontalDivider(color = studioColors.cardBorder)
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
                        color = studioColors.cyanGlow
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
                        text = "Download complete for ${otaState.release.tagName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = studioColors.emeraldActive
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
                            contentDescription = "Update check error",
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
