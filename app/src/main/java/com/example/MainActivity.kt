package com.example

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.ota.OtaUpdateState
import com.example.ui.CompanionViewModel
import com.example.ui.screens.AboutUpdatesSheet
import com.example.ui.screens.AudioMateDashboard
import com.example.ui.screens.MediaShortcutSheet
import com.example.ui.theme.AudioMateTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AudioMateAppEntry(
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
}

@Composable
private fun AudioMateAppEntry(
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

    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current

    val targetLocale = remember(settings.appLanguage, baseConfig) {
        when (settings.appLanguage) {
            AppLanguage.SYSTEM -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    baseConfig.locales[0] ?: Locale.getDefault()
                } else {
                    @Suppress("DEPRECATION")
                    baseConfig.locale ?: Locale.getDefault()
                }
            }
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.ARABIC -> Locale("ar")
        }
    }

    val localizedConfig = remember(baseConfig, targetLocale) {
        Configuration(baseConfig).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
    }

    val localizedContext = remember(baseContext, localizedConfig, settings.appLanguage) {
        if (settings.appLanguage == AppLanguage.SYSTEM) {
            baseContext
        } else {
            baseContext.createConfigurationContext(localizedConfig)
        }
    }

    val layoutDirection = if (targetLocale.language == "ar") {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides layoutDirection
    ) {
        AudioMateTheme(darkTheme = isDarkTheme) {
            AudioMateRoot(
                viewModel = viewModel,
                activityContext = baseContext,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioMateRoot(
    viewModel: CompanionViewModel,
    activityContext: android.content.Context,
    isDarkTheme: Boolean
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bluetoothState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val equalizerStatus by viewModel.equalizerStatus.collectAsStateWithLifecycle()
    val isRinging by viewModel.isFindEarbudsRinging.collectAsStateWithLifecycle()
    val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val mediaLogs by viewModel.mediaLogs.collectAsStateWithLifecycle()
    val otaState by viewModel.otaState.collectAsStateWithLifecycle()

    var showAboutUpdatesSheet by remember { mutableStateOf(false) }
    var showMediaShortcutSheet by remember { mutableStateOf(false) }

    val hasUpdateBadge = otaState is OtaUpdateState.UpdateAvailable

    // Check for GitHub OTA updates every time the app opens / enters foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.checkForUpdatesOnOpen()
                viewModel.onPermissionsChanged()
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
                        onClick = { showAboutUpdatesSheet = true },
                        modifier = Modifier.testTag("about_updates_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (hasUpdateBadge) {
                                    Badge()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.cd_about_updates)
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
            onSelectAction = { viewModel.selectShortcutAction(it) },
            onSelectTargetApp = { viewModel.selectTargetApp(it) },
            onTestTrigger = { viewModel.testShortcutTrigger() },
            onClearLogs = { viewModel.clearMediaLogs() }
        )
    }

    if (showAboutUpdatesSheet) {
        AboutUpdatesSheet(
            settings = settings,
            otaState = otaState,
            onDismiss = { showAboutUpdatesSheet = false },
            onSelectThemeMode = { viewModel.setThemeMode(it) },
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
