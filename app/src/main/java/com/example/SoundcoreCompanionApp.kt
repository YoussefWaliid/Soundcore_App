package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.audio.EqualizerEngine
import com.example.audio.FindEarbudsController
import com.example.bluetooth.BluetoothMonitor
import com.example.data.CompanionPreferencesRepository
import com.example.data.CompanionSettings
import com.example.ota.ApkUpdaterManager
import com.example.ota.OtaNotificationHelper
import com.example.shortcuts.ShortcutExecutor
import com.example.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SoundcoreCompanionApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var preferencesRepository: CompanionPreferencesRepository
        private set

    lateinit var bluetoothMonitor: BluetoothMonitor
        private set

    lateinit var equalizerEngine: EqualizerEngine
        private set

    lateinit var findEarbudsController: FindEarbudsController
        private set

    lateinit var shortcutExecutor: ShortcutExecutor
        private set

    lateinit var apkUpdaterManager: ApkUpdaterManager
        private set

    lateinit var otaNotificationHelper: OtaNotificationHelper
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        preferencesRepository = CompanionPreferencesRepository(this)
        bluetoothMonitor = BluetoothMonitor(
            context = this,
            onCaseBatteryObserved = { deviceKey, level ->
                appScope.launch {
                    preferencesRepository.saveLastKnownCaseBattery(deviceKey, level)
                }
            }
        )
        equalizerEngine = EqualizerEngine()
        findEarbudsController = FindEarbudsController(this)
        shortcutExecutor = ShortcutExecutor(this)
        apkUpdaterManager = ApkUpdaterManager(this)
        otaNotificationHelper = OtaNotificationHelper(this)

        appScope.launch {
            preferencesRepository.lastKnownCaseBatteryFlow.collect { cachedCases ->
                bluetoothMonitor.updatePersistedCaseCache(cachedCases)
            }
        }
    }

    fun toggleBassBoostSync(currentSettings: CompanionSettings): String {
        val nextStrength = if (currentSettings.bassBoostStrength > 0) 0 else 750
        appScope.launch {
            if (nextStrength > 0 && !currentSettings.eqEnabled) {
                preferencesRepository.setEqEnabled(true)
            }
            preferencesRepository.setBassBoostStrength(nextStrength)
        }
        return if (nextStrength > 0) "Bass Boost ON (75%)" else "Bass Boost OFF (0%)"
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val serviceChannel = NotificationChannel(
                Constants.NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }

            val updatesChannel = NotificationChannel(
                Constants.UPDATE_NOTIFICATION_CHANNEL_ID,
                getString(R.string.update_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.update_notification_channel_desc)
                setShowBadge(true)
            }

            manager.createNotificationChannel(serviceChannel)
            manager.createNotificationChannel(updatesChannel)
        }
    }
}
