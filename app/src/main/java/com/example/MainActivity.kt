package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.ota.OtaUpdateState
import com.example.ota.ReleaseInfo
import com.example.ui.CompanionViewModel
import com.example.ui.screens.AudioMateDashboard
import com.example.ui.screens.MediaShortcutSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AudioMateTheme
import com.example.util.Constants
import java.util.Locale

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_SETTINGS = "settings"

class MainActivity : AppCompatActivity() {

    private var openSettingsRequestNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(Constants.EXTRA_OPEN_SETTINGS, false) == true) {
            openSettingsRequestNonce++
        }
        enableEdgeToEdge()
        setContent {
            AudioMateAppEntry(
                openSettingsRequestNonce = openSettingsRequestNonce,
                onUpdateSystemBars = { isDark ->
                    enableEdgeToEdge(
                        statusBarStyle = if (isDark) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        }
                    )
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(Constants.EXTRA_OPEN_SETTINGS, false)) {
            openSettingsRequestNonce++
        }
    }
}

@Composable
private fun AudioMateAppEntry(
    openSettingsRequestNonce: Int,
    onUpdateSystemBars: (Boolean) -> Unit,
    viewModel: CompanionViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    LaunchedEffect(isDarkTheme) {
        onUpdateSystemBars(isDarkTheme)
    }

    val activityContext = LocalContext.current
    val configuration = LocalConfiguration.current
    val appLocaleTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val activeLanguage = remember(appLocaleTags) {
        when {
            appLocaleTags.startsWith("ar", ignoreCase = true) -> AppLanguage.ARABIC
            appLocaleTags.startsWith("en", ignoreCase = true) -> AppLanguage.ENGLISH
            else -> AppLanguage.SYSTEM
        }
    }

    val activeLocale = remember(configuration, appLocaleTags) {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (!locales.isEmpty) {
            locales[0] ?: Locale.getDefault()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            configuration.locales[0] ?: Locale.getDefault()
        } else {
            @Suppress("DEPRECATION")
            configuration.locale ?: Locale.getDefault()
        }
    }

    val layoutDirection = if (activeLocale.language == "ar") {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        AudioMateTheme(
            darkTheme = isDarkTheme,
            dynamicColor = settings.dynamicColorEnabled
        ) {
            AudioMateRoot(
                viewModel = viewModel,
                activityContext = activityContext,
                isDarkTheme = isDarkTheme,
                activeLanguage = activeLanguage,
                openSettingsRequestNonce = openSettingsRequestNonce
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioMateRoot(
    viewModel: CompanionViewModel,
    activityContext: android.content.Context,
    isDarkTheme: Boolean,
    activeLanguage: AppLanguage,
    openSettingsRequestNonce: Int
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bluetoothState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val equalizerStatus by viewModel.equalizerStatus.collectAsStateWithLifecycle()
    val isRinging by viewModel.isFindEarbudsRinging.collectAsStateWithLifecycle()
    val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val mediaLogs by viewModel.mediaLogs.collectAsStateWithLifecycle()
    val otaState by viewModel.otaState.collectAsStateWithLifecycle()
    val updatePopupRelease by viewModel.updatePopupRelease.collectAsStateWithLifecycle()

    var showMediaShortcutSheet by remember { mutableStateOf(false) }

    val hasUpdateBadge = otaState is OtaUpdateState.UpdateAvailable ||
        otaState is OtaUpdateState.ReadyToInstall

    LaunchedEffect(openSettingsRequestNonce) {
        if (openSettingsRequestNonce > 0) {
            navController.navigate(ROUTE_SETTINGS) {
                launchSingleTop = true
            }
        }
    }

    // Check for GitHub OTA updates silently on launch & resume pending APK install on ON_RESUME
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.checkForUpdatesOnOpen()
                    viewModel.onPermissionsChanged()
                }
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.resumePendingInstallIfPermitted { installIntent ->
                        activityContext.startActivity(installIntent)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val requiredPermissions = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionsChanged()
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.resumePendingInstallIfPermitted { installIntent ->
            activityContext.startActivity(installIntent)
        }
    }

    LaunchedEffect(Unit) {
        if (requiredPermissions.isNotEmpty() && !bluetoothState.hasPermissions) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_DASHBOARD
    ) {
        composable(ROUTE_DASHBOARD) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    val nextMode = if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
                                    viewModel.setThemeMode(nextMode)
                                },
                                modifier = Modifier.testTag("quick_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = stringResource(R.string.cd_toggle_theme)
                                )
                            }
                            IconButton(
                                onClick = {
                                    navController.navigate(ROUTE_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (hasUpdateBadge) {
                                            Badge()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.cd_settings)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AudioMateDashboard(
                        bluetoothState = bluetoothState,
                        settings = settings,
                        equalizerStatus = equalizerStatus,
                        isFindEarbudsRinging = isRinging,
                        isServiceRunning = isServiceRunning,
                        onRequestPermissions = {
                            if (requiredPermissions.isNotEmpty()) {
                                permissionLauncher.launch(requiredPermissions)
                            }
                        },
                        onOpenBluetoothSettings = {
                            activityContext.startActivity(
                                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK
                                )
                            )
                        },
                        onSelectPreferredDevice = { address ->
                            viewModel.selectPreferredDevice(address)
                        },
                        onToggleBatteryDisplayMode = {
                            viewModel.toggleBatteryDisplayMode()
                        },
                        onToggleFindEarbuds = { viewModel.toggleFindEarbuds() },
                        onToggleBackgroundService = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                            }
                            viewModel.toggleBackgroundService(enabled)
                        },
                        onOpenShortcutSheet = { showMediaShortcutSheet = true },
                        onToggleEq = { viewModel.setEqEnabled(it) },
                        onSelectPreset = { viewModel.selectPreset(it) },
                        onUpdateBand = { index, level -> viewModel.updateBandLevel(index, level) },
                        onUpdateBassBoost = { strength -> viewModel.updateBassBoost(strength) },
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxSize()
                    )
                }
            }
        }

        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                settings = settings,
                activeLanguage = activeLanguage,
                otaState = otaState,
                onBack = { navController.popBackStack() },
                onSelectThemeMode = { viewModel.setThemeMode(it) },
                onToggleDynamicColor = { viewModel.setDynamicColorEnabled(it) },
                onSelectLanguage = { viewModel.setAppLanguage(it) },
                onSaveRepository = { owner, repo ->
                    viewModel.saveGithubRepository(owner, repo)
                },
                onCheckForUpdates = { owner, repo ->
                    viewModel.checkForUpdates(ownerOverride = owner, repoOverride = repo)
                },
                onDownloadAndInstall = { release ->
                    viewModel.downloadAndInstallUpdate(
                        release = release,
                        onRequestInstallPermission = { permIntent ->
                            unknownSourcesLauncher.launch(permIntent)
                        },
                        onLaunchInstaller = { installIntent ->
                            activityContext.startActivity(installIntent)
                        }
                    )
                },
                onInstallDownloadedApk = { apkFile ->
                    viewModel.triggerInstall(
                        apkFile = apkFile,
                        onRequestInstallPermission = { permIntent ->
                            unknownSourcesLauncher.launch(permIntent)
                        },
                        onLaunchInstaller = { installIntent ->
                            activityContext.startActivity(installIntent)
                        }
                    )
                }
            )
        }
    }

    if (showMediaShortcutSheet) {
        MediaShortcutSheet(
            settings = settings,
            isTorchOn = isTorchOn,
            installedApps = installedApps,
            mediaLogs = mediaLogs,
            onDismiss = { showMediaShortcutSheet = false },
            onToggleBackgroundService = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                }
                viewModel.toggleBackgroundService(enabled)
            },
            onSetGestureAction = { channel, trigger, action ->
                viewModel.setGestureAction(channel, trigger, action)
            },
            onSelectTargetApp = { viewModel.selectTargetApp(it) },
            onTestGesture = { channel, trigger ->
                viewModel.testGestureTrigger(channel, trigger)
            },
            onClearLogs = { viewModel.clearMediaLogs() }
        )
    }

    val popupRelease = updatePopupRelease
    if (popupRelease != null) {
        val readyFile = (otaState as? OtaUpdateState.ReadyToInstall)?.apkFile
        UpdateAvailableDialog(
            release = popupRelease,
            isReadyCached = readyFile != null,
            onDismiss = { viewModel.dismissUpdatePopup() },
            onUpdateNow = {
                viewModel.clearUpdatePopup()
                if (readyFile != null) {
                    viewModel.triggerInstall(
                        apkFile = readyFile,
                        onRequestInstallPermission = { permIntent ->
                            unknownSourcesLauncher.launch(permIntent)
                        },
                        onLaunchInstaller = { installIntent ->
                            activityContext.startActivity(installIntent)
                        }
                    )
                } else {
                    navController.navigate(ROUTE_SETTINGS) {
                        launchSingleTop = true
                    }
                    viewModel.downloadAndInstallUpdate(
                        release = popupRelease,
                        onRequestInstallPermission = { permIntent ->
                            unknownSourcesLauncher.launch(permIntent)
                        },
                        onLaunchInstaller = { installIntent ->
                            activityContext.startActivity(installIntent)
                        }
                    )
                }
            }
        )
    }
}

@Composable
private fun UpdateAvailableDialog(
    release: ReleaseInfo,
    isReadyCached: Boolean,
    onDismiss: () -> Unit,
    onUpdateNow: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.NewReleases,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = release.tagName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (release.apkSizeBytes > 0L) {
                        Text(
                            text = String.format(Locale.US, "%.1f MB", release.apkSizeBytes / (1024f * 1024f)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                enabled = isReadyCached || release.apkDownloadUrl != null,
                modifier = Modifier.testTag("update_popup_now_button")
            ) {
                Text(
                    text = if (isReadyCached) {
                        stringResource(R.string.ota_install_ready_update)
                    } else {
                        stringResource(R.string.update_dialog_now)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("update_popup_later_button")
            ) {
                Text(stringResource(R.string.update_dialog_later))
            }
        }
    )
}
