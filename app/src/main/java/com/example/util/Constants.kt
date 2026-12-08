package com.example.util

import com.example.BuildConfig

object Constants {
    const val DEFAULT_GITHUB_OWNER = BuildConfig.DEFAULT_GITHUB_OWNER
    const val DEFAULT_GITHUB_REPO = BuildConfig.DEFAULT_GITHUB_REPO

    const val GITHUB_API_BASE_URL = "https://api.github.com/"

    const val NOTIFICATION_CHANNEL_ID = "audiomate_companion_channel"
    const val SERVICE_NOTIFICATION_ID = 1042

    const val UPDATE_NOTIFICATION_CHANNEL_ID = "audiomate_updates_channel"
    const val UPDATE_NOTIFICATION_ID = 1043
    const val UPDATE_APK_FILE_NAME = "AudioMate-update.apk"

    const val ACTION_STOP_SERVICE = "com.example.action.STOP_COMPANION_SERVICE"
    const val EXTRA_OPEN_SETTINGS = "com.example.extra.OPEN_SETTINGS"
}
