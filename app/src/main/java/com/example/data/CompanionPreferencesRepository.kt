package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "soundcore_p2i_prefs")

class CompanionPreferencesRepository(private val context: Context) {

    private object Keys {
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands_mb")
        val BASS_BOOST = intPreferencesKey("bass_boost_strength")
        val BG_SERVICE = booleanPreferencesKey("background_service_enabled")
        val SHORTCUT_ACTION = stringPreferencesKey("shortcut_action")
        val TARGET_APP_PKG = stringPreferencesKey("target_app_pkg")
        val TARGET_APP_LABEL = stringPreferencesKey("target_app_label")
        val GITHUB_OWNER = stringPreferencesKey("github_owner")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val PREFERRED_DEVICE_MAC = stringPreferencesKey("preferred_device_mac")
    }

    val settingsFlow: Flow<CompanionSettings> = context.dataStore.data.map { prefs ->
        val presetName = prefs[Keys.EQ_PRESET] ?: EqPreset.BASS_BOOST.name
        val preset = runCatching { EqPreset.valueOf(presetName) }.getOrDefault(EqPreset.BASS_BOOST)
        val rawBands = prefs[Keys.EQ_BANDS]
        val parsedBands = rawBands?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: preset.bandsMb

        val actionName = prefs[Keys.SHORTCUT_ACTION] ?: ShortcutAction.TOGGLE_FLASHLIGHT.name
        val action = runCatching { ShortcutAction.valueOf(actionName) }
            .getOrDefault(ShortcutAction.TOGGLE_FLASHLIGHT)

        CompanionSettings(
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqPreset = preset,
            bandLevelsMb = parsedBands,
            bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 550,
            backgroundServiceEnabled = prefs[Keys.BG_SERVICE] ?: false,
            shortcutAction = action,
            targetAppPackage = prefs[Keys.TARGET_APP_PKG] ?: "",
            targetAppLabel = prefs[Keys.TARGET_APP_LABEL] ?: "None selected",
            githubOwner = prefs[Keys.GITHUB_OWNER]?.ifBlank { Constants.DEFAULT_GITHUB_OWNER }
                ?: Constants.DEFAULT_GITHUB_OWNER,
            githubRepo = prefs[Keys.GITHUB_REPO]?.ifBlank { Constants.DEFAULT_GITHUB_REPO }
                ?: Constants.DEFAULT_GITHUB_REPO,
            preferredDeviceAddress = prefs[Keys.PREFERRED_DEVICE_MAC] ?: ""
        )
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun applyPreset(preset: EqPreset) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET] = preset.name
            if (preset != EqPreset.CUSTOM) {
                prefs[Keys.EQ_BANDS] = preset.bandsMb.joinToString(",")
                prefs[Keys.BASS_BOOST] = preset.defaultBassStrength
            }
        }
    }

    suspend fun updateCustomBands(bandsMb: List<Int>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET] = EqPreset.CUSTOM.name
            prefs[Keys.EQ_BANDS] = bandsMb.joinToString(",")
        }
    }

    suspend fun setBassBoostStrength(strength: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BASS_BOOST] = strength.coerceIn(0, 1000)
        }
    }

    suspend fun setBackgroundServiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BG_SERVICE] = enabled }
    }

    suspend fun setShortcutAction(action: ShortcutAction) {
        context.dataStore.edit { it[Keys.SHORTCUT_ACTION] = action.name }
    }

    suspend fun setTargetApp(packageName: String, label: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TARGET_APP_PKG] = packageName
            prefs[Keys.TARGET_APP_LABEL] = label
        }
    }

    suspend fun setGithubRepository(owner: String, repo: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GITHUB_OWNER] = owner.trim()
            prefs[Keys.GITHUB_REPO] = repo.trim()
        }
    }

    suspend fun setPreferredDeviceAddress(address: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFERRED_DEVICE_MAC] = address
        }
    }
}
