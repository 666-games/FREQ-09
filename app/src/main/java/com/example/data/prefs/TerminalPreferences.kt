package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.FontScaleMode
import com.example.data.model.SimSpeed
import com.example.data.model.TerminalSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.terminalDataStore: DataStore<Preferences> by preferencesDataStore(name = "freq_nine_settings")

class TerminalPreferences(private val context: Context) {
    private object Keys {
        val CRT_SCANLINES = booleanPreferencesKey("crt_scanlines")
        val CRT_FLICKER = booleanPreferencesKey("crt_flicker")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val SIM_SPEED = stringPreferencesKey("sim_speed")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
    }

    val settingsFlow: Flow<TerminalSettings> = context.terminalDataStore.data.map { prefs ->
        TerminalSettings(
            crtScanlines = prefs[Keys.CRT_SCANLINES] ?: true,
            crtFlicker = prefs[Keys.CRT_FLICKER] ?: false,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            fontScaleMode = prefs[Keys.FONT_SCALE]?.let { name ->
                FontScaleMode.entries.firstOrNull { it.name == name }
            } ?: FontScaleMode.STANDARD,
            simSpeed = prefs[Keys.SIM_SPEED]?.let { name ->
                SimSpeed.entries.firstOrNull { it.name == name }
            } ?: SimSpeed.REALTIME,
            githubRepo = prefs[Keys.GITHUB_REPO] ?: ""
        )
    }

    suspend fun update(transform: (TerminalSettings) -> TerminalSettings) {
        context.terminalDataStore.edit { prefs ->
            val current = TerminalSettings(
                crtScanlines = prefs[Keys.CRT_SCANLINES] ?: true,
                crtFlicker = prefs[Keys.CRT_FLICKER] ?: false,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                fontScaleMode = prefs[Keys.FONT_SCALE]?.let { name ->
                    FontScaleMode.entries.firstOrNull { it.name == name }
                } ?: FontScaleMode.STANDARD,
                simSpeed = prefs[Keys.SIM_SPEED]?.let { name ->
                    SimSpeed.entries.firstOrNull { it.name == name }
                } ?: SimSpeed.REALTIME,
                githubRepo = prefs[Keys.GITHUB_REPO] ?: ""
            )
            val updated = transform(current)
            prefs[Keys.CRT_SCANLINES] = updated.crtScanlines
            prefs[Keys.CRT_FLICKER] = updated.crtFlicker
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
            prefs[Keys.FONT_SCALE] = updated.fontScaleMode.name
            prefs[Keys.SIM_SPEED] = updated.simSpeed.name
            prefs[Keys.GITHUB_REPO] = updated.githubRepo.trim()
        }
    }
}
