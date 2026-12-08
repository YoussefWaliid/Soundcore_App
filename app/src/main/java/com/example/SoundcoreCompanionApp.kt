package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.audio.EqualizerEngine
import com.example.audio.FindEarbudsController
import com.example.bluetooth.BluetoothMonitor
import com.example.data.CompanionPreferencesRepository
import com.example.ota.ApkUpdaterManager
import com.example.shortcuts.ShortcutExecutor
import com.example.util.Constants

class SoundcoreCompanionApp : Application() {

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

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        preferencesRepository = CompanionPreferencesRepository(this)
        bluetoothMonitor = BluetoothMonitor(this)
        equalizerEngine = EqualizerEngine()
        findEarbudsController = FindEarbudsController(this)
        shortcutExecutor = ShortcutExecutor(this)
        apkUpdaterManager = ApkUpdaterManager(this)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                Constants.NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }
}
