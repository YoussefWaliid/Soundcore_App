package com.example.util

import com.example.BuildConfig

object Constants {
    const val DEFAULT_GITHUB_OWNER = BuildConfig.DEFAULT_GITHUB_OWNER
    const val DEFAULT_GITHUB_REPO = BuildConfig.DEFAULT_GITHUB_REPO

    const val GITHUB_API_BASE_URL = "https://api.github.com/"

    val TARGET_DEVICE_KEYWORDS = listOf(
        "Soundcore Life P2i",
        "Life P2i",
        "Soundcore P2i",
        "Soundcore"
    )

    const val NOTIFICATION_CHANNEL_ID = "soundcore_p2i_companion_channel"
    const val SERVICE_NOTIFICATION_ID = 1042

    const val ACTION_STOP_SERVICE = "com.example.action.STOP_COMPANION_SERVICE"
}
