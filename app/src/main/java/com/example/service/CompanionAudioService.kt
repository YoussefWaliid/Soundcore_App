package com.example.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SoundcoreCompanionApp
import com.example.data.CompanionSettings
import com.example.data.EarbudChannel
import com.example.data.GestureTrigger
import com.example.shortcuts.MediaGestureDetector
import com.example.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CompanionAudioService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var latestSettings = CompanionSettings()
    private lateinit var gestureDetector: MediaGestureDetector

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true

        val app = application as SoundcoreCompanionApp
        startForegroundCompat()

        gestureDetector = MediaGestureDetector(
            scope = serviceScope,
            onGestureDetected = { channel, trigger, keyLabel ->
                app.shortcutExecutor.executeGesture(
                    channel = channel,
                    trigger = trigger,
                    keyLabel = keyLabel,
                    settings = latestSettings,
                    onToggleBassBoost = { app.toggleBassBoostSync(latestSettings) }
                )
            },
            onSingleTapFallback = {
                app.shortcutExecutor.dispatchSinglePlayPauseFallback()
            }
        )

        setupMediaSession(app)

        serviceScope.launch {
            app.preferencesRepository.settingsFlow.collect { settings ->
                latestSettings = settings
                app.equalizerEngine.applySettings(
                    enabled = settings.eqEnabled,
                    bandLevelsMb = settings.bandLevelsMb,
                    bassBoostStrength = settings.bassBoostStrength
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == Constants.ACTION_STOP_SERVICE) {
            val app = application as SoundcoreCompanionApp
            serviceScope.launch {
                app.preferencesRepository.setBackgroundServiceEnabled(false)
                stopSelf()
            }
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasBluetoothConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                if (hasBluetoothConnect) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                }
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
            startForeground(Constants.SERVICE_NOTIFICATION_ID, notification, serviceType)
        } else {
            startForeground(Constants.SERVICE_NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, CompanionAudioService::class.java).apply {
            action = Constants.ACTION_STOP_SERVICE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_audiomate)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(getString(R.string.service_notification_text))
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .addAction(0, getString(R.string.service_action_stop), stopPendingIntent)
            .build()
    }

    private fun setupMediaSession(app: SoundcoreCompanionApp) {
        val session = MediaSession(this, "AudioMateMediaInterceptor")
        val playbackState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS
            )
            .setState(PlaybackState.STATE_PAUSED, 0L, 1.0f)
            .build()
        session.setPlaybackState(playbackState)

        session.setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                }
                if (keyEvent != null) {
                    val deltaMs = SystemClock.uptimeMillis() - app.shortcutExecutor.lastSyntheticMediaKeyTimeMs
                    if (deltaMs in 0..250L) {
                        return false
                    }
                    if (gestureDetector.onKeyEvent(keyEvent)) {
                        return true
                    }
                }
                return super.onMediaButtonEvent(mediaButtonIntent)
            }

            override fun onSkipToNext() {
                app.shortcutExecutor.executeGesture(
                    channel = EarbudChannel.ANY,
                    trigger = GestureTrigger.DOUBLE_TAP,
                    keyLabel = "MEDIA_NEXT",
                    settings = latestSettings,
                    onToggleBassBoost = { app.toggleBassBoostSync(latestSettings) }
                )
            }

            override fun onSkipToPrevious() {
                app.shortcutExecutor.executeGesture(
                    channel = EarbudChannel.ANY,
                    trigger = GestureTrigger.TRIPLE_TAP,
                    keyLabel = "MEDIA_PREVIOUS",
                    settings = latestSettings,
                    onToggleBassBoost = { app.toggleBassBoostSync(latestSettings) }
                )
            }
        })

        session.isActive = true
        mediaSession = session
    }

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
