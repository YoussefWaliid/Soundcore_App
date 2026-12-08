package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ota.OtaUpdateState
import com.example.ui.CompanionViewModel
import com.example.ui.screens.AboutUpdatesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.ShortcutsScreen
import com.example.ui.theme.SoundcoreCompanionTheme
import com.example.ui.theme.StudioObsidian

private sealed class CompanionDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Dashboard : CompanionDestination(
        route = "dashboard",
        label = "Monitor",
        selectedIcon = Icons.Filled.Headphones,
        unselectedIcon = Icons.Outlined.Headphones
    )
    data object Equalizer : CompanionDestination(
        route = "equalizer",
        label = "Equalizer",
        selectedIcon = Icons.Filled.Equalizer,
        unselectedIcon = Icons.Outlined.Equalizer
    )
    data object Shortcuts : CompanionDestination(
        route = "shortcuts",
        label = "Shortcuts",
        selectedIcon = Icons.Filled.TouchApp,
        unselectedIcon = Icons.Outlined.TouchApp
    )
    data object About : CompanionDestination(
        route = "about",
        label = "Updates",
        selectedIcon = Icons.Filled.Info,
        unselectedIcon = Icons.Outlined.Info
    )
}

private val navDestinations = listOf(
    CompanionDestination.Dashboard,
    CompanionDestination.Equalizer,
    CompanionDestination.Shortcuts,
    CompanionDestination.About
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(StudioObsidian.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(StudioObsidian.toArgb())
        )
        setContent {
            SoundcoreCompanionTheme {
                SoundcoreCompanionRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoundcoreCompanionRoot(
    viewModel: CompanionViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: CompanionDestination.Dashboard.route

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bluetoothState by viewModel.bluetoothState.collectAsStateWithLifecycle()
    val equalizerStatus by viewModel.equalizerStatus.collectAsStateWithLifecycle()
    val isRinging by viewModel.isFindEarbudsRinging.collectAsStateWithLifecycle()
    val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val mediaLogs by viewModel.mediaLogs.collectAsStateWithLifecycle()
    val otaState by viewModel.otaState.collectAsStateWithLifecycle()

    val hasUpdateBadge = otaState is OtaUpdateState.UpdateAvailable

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
            context.startActivity(installIntent)
        }
    }

    LaunchedEffect(Unit) {
        if (requiredPermissions.isNotEmpty() && !bluetoothState.hasPermissions) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (currentRoute) {
                                CompanionDestination.Equalizer.route -> "5-Band Equalizer"
                                CompanionDestination.Shortcuts.route -> "Media Shortcuts"
                                CompanionDestination.About.route -> "About & Updates"
                                else -> "Soundcore P2i Companion"
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest == CompanionDestination.About && hasUpdateBadge) {
                                                Badge()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                modifier = Modifier.testTag("rail_${dest.route}"),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (dest == CompanionDestination.About && hasUpdateBadge) {
                                                Badge()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    }
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = CompanionDestination.Dashboard.route,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                    ) {
                        composable(CompanionDestination.Dashboard.route) {
                            DashboardScreen(
                                bluetoothState = bluetoothState,
                                settings = settings,
                                isFindEarbudsRinging = isRinging,
                                onRequestPermissions = {
                                    if (requiredPermissions.isNotEmpty()) {
                                        permissionLauncher.launch(requiredPermissions)
                                    }
                                },
                                onOpenBluetoothSettings = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                        )
                                    )
                                },
                                onRefreshBluetooth = { viewModel.onPermissionsChanged() },
                                onSelectPreferredDevice = { address ->
                                    viewModel.selectPreferredDevice(address)
                                },
                                onToggleFindEarbuds = { viewModel.toggleFindEarbuds() },
                                onNavigateToEqualizer = {
                                    navigateTo(CompanionDestination.Equalizer.route)
                                }
                            )
                        }

                        composable(CompanionDestination.Equalizer.route) {
                            EqualizerScreen(
                                settings = settings,
                                engineStatus = equalizerStatus,
                                onToggleEq = { viewModel.setEqEnabled(it) },
                                onSelectPreset = { viewModel.selectPreset(it) },
                                onUpdateBand = { index, level ->
                                    viewModel.updateBandLevel(index, level)
                                },
                                onUpdateBassBoost = { strength ->
                                    viewModel.updateBassBoost(strength)
                                }
                            )
                        }

                        composable(CompanionDestination.Shortcuts.route) {
                            ShortcutsScreen(
                                settings = settings,
                                isServiceRunning = isServiceRunning,
                                isTorchOn = isTorchOn,
                                installedApps = installedApps,
                                mediaLogs = mediaLogs,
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

                        composable(CompanionDestination.About.route) {
                            AboutUpdatesScreen(
                                settings = settings,
                                otaState = otaState,
                                onSaveRepository = { owner, repo ->
                                    viewModel.saveGithubRepository(owner, repo)
                                },
                                onCheckForUpdates = { viewModel.checkForUpdates() },
                                onDownloadAndInstall = { release ->
                                    viewModel.downloadAndInstallUpdate(
                                        release = release,
                                        onRequestInstallPermission = { permIntent ->
                                            unknownSourcesLauncher.launch(permIntent)
                                        },
                                        onLaunchInstaller = { installIntent ->
                                            context.startActivity(installIntent)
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
                                            context.startActivity(installIntent)
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
