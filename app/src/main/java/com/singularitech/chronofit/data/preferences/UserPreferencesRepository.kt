package com.singularitech.chronofit.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "chronofit_settings")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class UserSettings(
    val minutesPerPushUp: Int = 2,
    val defaultLockPushUps: Int = 20,
    val defaultUnlockDurationMinutes: Int = 10,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val emergencyBypassEnabled: Boolean = true,
    val emergencyBypassMinutes: Int = 5,
    val emergencyBypassCooldownMinutes: Int = 15,
    val lastEmergencyBypassAt: Long = 0L,
    val legacyMigrated: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val MINUTES_PER_PUSHUP = intPreferencesKey("minutes_per_pushup")
        val DEFAULT_LOCK_PUSHUPS = intPreferencesKey("default_lock_pushups")
        val DEFAULT_UNLOCK_DURATION_MINUTES = intPreferencesKey("default_unlock_duration_minutes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val EMERGENCY_BYPASS_ENABLED = booleanPreferencesKey("emergency_bypass_enabled")
        val EMERGENCY_BYPASS_MINUTES = intPreferencesKey("emergency_bypass_minutes")
        val EMERGENCY_BYPASS_COOLDOWN_MINUTES = intPreferencesKey("emergency_bypass_cooldown_minutes")
        val LAST_EMERGENCY_BYPASS_AT = longPreferencesKey("last_emergency_bypass_at")
        val LEGACY_MIGRATED = booleanPreferencesKey("legacy_migrated")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            minutesPerPushUp = (prefs[Keys.MINUTES_PER_PUSHUP] ?: 2).coerceIn(1, 30),
            defaultLockPushUps = (prefs[Keys.DEFAULT_LOCK_PUSHUPS] ?: 20).coerceIn(1, 50),
            defaultUnlockDurationMinutes = (prefs[Keys.DEFAULT_UNLOCK_DURATION_MINUTES] ?: 10).coerceIn(0, 120),
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM)
            } ?: ThemeMode.SYSTEM,
            emergencyBypassEnabled = prefs[Keys.EMERGENCY_BYPASS_ENABLED] ?: true,
            emergencyBypassMinutes = (prefs[Keys.EMERGENCY_BYPASS_MINUTES] ?: 5).coerceIn(1, 15),
            emergencyBypassCooldownMinutes = (prefs[Keys.EMERGENCY_BYPASS_COOLDOWN_MINUTES] ?: 15).coerceIn(5, 120),
            lastEmergencyBypassAt = prefs[Keys.LAST_EMERGENCY_BYPASS_AT] ?: 0L,
            legacyMigrated = prefs[Keys.LEGACY_MIGRATED] ?: false
        )
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun setMinutesPerPushUp(minutes: Int) {
        context.dataStore.edit { it[Keys.MINUTES_PER_PUSHUP] = minutes.coerceIn(1, 30) }
    }

    suspend fun setDefaultLockPushUps(pushUps: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_LOCK_PUSHUPS] = pushUps.coerceIn(1, 50) }
    }

    suspend fun setDefaultUnlockDurationMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_UNLOCK_DURATION_MINUTES] = minutes.coerceIn(0, 120) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setEmergencyBypassEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EMERGENCY_BYPASS_ENABLED] = enabled }
    }

    suspend fun setEmergencyBypassMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.EMERGENCY_BYPASS_MINUTES] = minutes.coerceIn(1, 15) }
    }

    suspend fun setEmergencyBypassCooldownMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.EMERGENCY_BYPASS_COOLDOWN_MINUTES] = minutes.coerceIn(5, 120) }
    }

    suspend fun recordEmergencyBypass(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_EMERGENCY_BYPASS_AT] = timestamp }
    }

    suspend fun markLegacyMigrated() {
        context.dataStore.edit { it[Keys.LEGACY_MIGRATED] = true }
    }
}
