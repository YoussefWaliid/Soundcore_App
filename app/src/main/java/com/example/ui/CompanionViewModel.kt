package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SoundcoreCompanionApp
import com.example.audio.EqualizerEngineStatus
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.BatteryDisplayMode
import com.example.data.BluetoothDeviceState
import com.example.data.CompanionSettings
import com.example.data.EarbudChannel
import com.example.data.EqPreset
import com.example.data.GestureTrigger
import com.example.data.LaunchableAppInfo
import com.example.data.MediaEventLog
import com.example.data.ShortcutAction
import com.example.ota.DownloadEvent
import com.example.ota.OtaUpdateState
import com.example.ota.ReleaseInfo
import com.example.service.CompanionAudioService
import com.example.shortcuts.MediaButtonLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CompanionViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SoundcoreCompanionApp
    private val prefsRepo = app.preferencesRepository
    private val bluetoothMonitor = app.bluetoothMonitor
    private val equalizerEngine = app.equalizerEngine
    private val findEarbudsController = app.findEarbudsController
    private val shortcutExecutor = app.shortcutExecutor
    private val apkUpdaterManager = app.apkUpdaterManager
    private val otaNotificationHelper = app.otaNotificationHelper

    val settings: StateFlow<CompanionSettings> = prefsRepo.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CompanionSettings()
        )

    val bluetoothState: StateFlow<BluetoothDeviceState> = bluetoothMonitor.state
    val equalizerStatus: StateFlow<EqualizerEngineStatus> = equalizerEngine.engineStatus
    val isFindEarbudsRinging: StateFlow<Boolean> = findEarbudsController.isRinging
    val isTorchOn: StateFlow<Boolean> = shortcutExecutor.isTorchOn
    val isServiceRunning: StateFlow<Boolean> = CompanionAudioService.isRunning
    val mediaLogs: StateFlow<List<MediaEventLog>> = MediaButtonLogStore.logs

    private val _otaState = MutableStateFlow<OtaUpdateState>(OtaUpdateState.Idle)
    val otaState: StateFlow<OtaUpdateState> = _otaState.asStateFlow()

    private val _updatePopupRelease = MutableStateFlow<ReleaseInfo?>(null)
    val updatePopupRelease: StateFlow<ReleaseInfo?> = _updatePopupRelease.asStateFlow()

    private val _installedApps = MutableStateFlow<List<LaunchableAppInfo>>(emptyList())
    val installedApps: StateFlow<List<LaunchableAppInfo>> = _installedApps.asStateFlow()

    private val _pendingInstallFile = MutableStateFlow<File?>(null)
    private var awaitingInstallPermission = false

    private val dismissedPopupTags = mutableSetOf<String>()
    private val notifiedReleaseTags = mutableSetOf<String>()

    private var downloadJob: Job? = null
    private var updateCheckJob: Job? = null

    init {
        bluetoothMonitor.startMonitoring()
        viewModelScope.launch {
            prefsRepo.settingsFlow.collect { current ->
                bluetoothMonitor.setPreferredDeviceAddress(current.preferredDeviceAddress)
                equalizerEngine.applySettings(
                    enabled = current.eqEnabled,
                    bandLevelsMb = current.bandLevelsMb,
                    bassBoostStrength = current.bassBoostStrength
                )
            }
        }
        viewModelScope.launch {
            val initial = prefsRepo.settingsFlow.first()
            if (initial.backgroundServiceEnabled && !CompanionAudioService.isRunning.value) {
                startCompanionService()
            }
        }
        loadInstalledApps()
    }

    fun onPermissionsChanged() {
        bluetoothMonitor.refreshState()
    }

    fun selectPreferredDevice(address: String) {
        viewModelScope.launch {
            prefsRepo.setPreferredDeviceAddress(address)
        }
    }

    fun toggleBatteryDisplayMode() {
        val nextMode = if (settings.value.batteryDisplayMode == BatteryDisplayMode.TWS_THREE_SLOT) {
            BatteryDisplayMode.SINGLE_UNIT
        } else {
            BatteryDisplayMode.TWS_THREE_SLOT
        }
        viewModelScope.launch {
            prefsRepo.setBatteryDisplayMode(nextMode)
        }
    }

    fun toggleFindEarbuds() {
        findEarbudsController.toggle()
    }

    fun setEqEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setEqEnabled(enabled)
        }
    }

    fun selectPreset(preset: EqPreset) {
        viewModelScope.launch {
            prefsRepo.applyPreset(preset)
        }
    }

    fun updateBandLevel(bandIndex: Int, levelMb: Int) {
        val currentBands = settings.value.bandLevelsMb.toMutableList()
        if (bandIndex in currentBands.indices) {
            currentBands[bandIndex] = levelMb
            viewModelScope.launch {
                prefsRepo.updateCustomBands(currentBands)
            }
        }
    }

    fun updateBassBoost(strength: Int) {
        viewModelScope.launch {
            prefsRepo.setBassBoostStrength(strength)
        }
    }

    fun toggleBackgroundService(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBackgroundServiceEnabled(enabled)
            if (enabled) {
                startCompanionService()
            } else {
                stopCompanionService()
            }
        }
    }

    private fun startCompanionService() {
        val intent = Intent(app, CompanionAudioService::class.java)
        ContextCompat.startForegroundService(app, intent)
    }

    private fun stopCompanionService() {
        val intent = Intent(app, CompanionAudioService::class.java)
        app.stopService(intent)
    }

    fun setGestureAction(
        channel: EarbudChannel,
        trigger: GestureTrigger,
        action: ShortcutAction
    ) {
        viewModelScope.launch {
            prefsRepo.setGestureAction(channel, trigger, action)
        }
    }

    fun selectTargetApp(appInfo: LaunchableAppInfo) {
        viewModelScope.launch {
            prefsRepo.setTargetApp(appInfo.packageName, appInfo.label)
        }
    }

    fun testGestureTrigger(channel: EarbudChannel, trigger: GestureTrigger) {
        shortcutExecutor.executeGesture(
            channel = channel,
            trigger = trigger,
            keyLabel = "TEST_TRIGGER",
            settings = settings.value,
            onToggleBassBoost = { app.toggleBassBoostSync(settings.value) },
            logIfNone = true
        )
    }

    fun clearMediaLogs() {
        MediaButtonLogStore.clear()
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                shortcutExecutor.queryLaunchableApps()
            }
            _installedApps.value = apps
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(mode)
        }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDynamicColorEnabled(enabled)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setAppLanguage(language)
        }
        val locales = if (language == AppLanguage.SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.languageTag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun saveGithubRepository(owner: String, repo: String) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        viewModelScope.launch {
            prefsRepo.setGithubRepository(cleanOwner, cleanRepo)
            checkForUpdates(ownerOverride = cleanOwner, repoOverride = cleanRepo)
        }
    }

    fun dismissUpdatePopup() {
        _updatePopupRelease.value?.let { dismissedPopupTags.add(it.tagName) }
        _updatePopupRelease.value = null
    }

    fun clearUpdatePopup() {
        _updatePopupRelease.value = null
    }

    /**
     * Silently checks GitHub Releases on launch / foreground entry without overwriting
     * an active download or an already-staged ReadyToInstall APK state.
     */
    fun checkForUpdatesOnOpen() {
        val currentState = _otaState.value
        if (currentState is OtaUpdateState.Checking ||
            currentState is OtaUpdateState.Downloading ||
            currentState is OtaUpdateState.ReadyToInstall
        ) {
            return
        }
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            val latestSettings = prefsRepo.settingsFlow.first()
            _otaState.value = OtaUpdateState.Checking
            val result = apkUpdaterManager.checkLatestRelease(
                latestSettings.githubOwner,
                latestSettings.githubRepo
            )
            _otaState.value = result
            handleNewReleaseDetected(result)
        }
    }

    fun checkForUpdates(ownerOverride: String? = null, repoOverride: String? = null) {
        if (_otaState.value is OtaUpdateState.Downloading) return
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            val current = prefsRepo.settingsFlow.first()
            val owner = ownerOverride?.trim()?.takeIf { it.isNotBlank() } ?: current.githubOwner
            val repo = repoOverride?.trim()?.takeIf { it.isNotBlank() } ?: current.githubRepo
            if (ownerOverride != null || repoOverride != null) {
                prefsRepo.setGithubRepository(owner, repo)
            }
            _otaState.value = OtaUpdateState.Checking
            val result = apkUpdaterManager.checkLatestRelease(owner, repo)
            _otaState.value = result
            handleNewReleaseDetected(result)
        }
    }

    private fun handleNewReleaseDetected(state: OtaUpdateState) {
        val release = when (state) {
            is OtaUpdateState.UpdateAvailable -> state.release
            is OtaUpdateState.ReadyToInstall -> state.release
            else -> return
        }
        if (release.tagName !in dismissedPopupTags) {
            _updatePopupRelease.value = release
        }
        if (notifiedReleaseTags.add(release.tagName)) {
            otaNotificationHelper.showUpdateAvailableNotification(release)
        }
    }

    fun downloadAndInstallUpdate(
        release: ReleaseInfo,
        onRequestInstallPermission: (Intent) -> Unit,
        onLaunchInstaller: (Intent) -> Unit
    ) {
        clearUpdatePopup()
        val cachedApk = apkUpdaterManager.findReadyCachedApk(
            targetTag = release.tagName,
            expectedSizeBytes = release.apkSizeBytes
        )
        if (cachedApk != null) {
            _otaState.value = OtaUpdateState.ReadyToInstall(release, cachedApk)
            triggerInstall(cachedApk, onRequestInstallPermission, onLaunchInstaller)
            return
        }

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            apkUpdaterManager.downloadApk(release).collect { event ->
                when (event) {
                    is DownloadEvent.Progress -> {
                        _otaState.value = OtaUpdateState.Downloading(
                            release = release,
                            progress = event.progress,
                            downloadedBytes = event.downloadedBytes,
                            totalBytes = event.totalBytes
                        )
                    }
                    is DownloadEvent.Completed -> {
                        _otaState.value = OtaUpdateState.ReadyToInstall(release, event.file)
                        triggerInstall(event.file, onRequestInstallPermission, onLaunchInstaller)
                    }
                    is DownloadEvent.Failed -> {
                        _otaState.value = OtaUpdateState.Error(event.reason)
                    }
                }
            }
        }
    }

    fun triggerInstall(
        apkFile: File,
        onRequestInstallPermission: (Intent) -> Unit,
        onLaunchInstaller: (Intent) -> Unit
    ) {
        if (!apkUpdaterManager.canInstallPackages()) {
            awaitingInstallPermission = true
            _pendingInstallFile.value = apkFile
            onRequestInstallPermission(apkUpdaterManager.createUnknownSourcesPermissionIntent())
        } else {
            awaitingInstallPermission = false
            _pendingInstallFile.value = null
            onLaunchInstaller(apkUpdaterManager.createInstallApkIntent(apkFile))
        }
    }

    fun resumePendingInstallIfPermitted(onLaunchInstaller: (Intent) -> Unit) {
        if (!awaitingInstallPermission) return
        if (!apkUpdaterManager.canInstallPackages()) return

        val file = _pendingInstallFile.value
            ?: (_otaState.value as? OtaUpdateState.ReadyToInstall)?.apkFile
            ?: apkUpdaterManager.findReadyCachedApk()

        if (file != null && file.exists()) {
            awaitingInstallPermission = false
            _pendingInstallFile.value = null
            onLaunchInstaller(apkUpdaterManager.createInstallApkIntent(file))
        }
    }

    override fun onCleared() {
        findEarbudsController.stop()
        super.onCleared()
    }
}
