package com.singularitech.chronofit.data.migration

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.local.ChronoFitDao
import com.singularitech.chronofit.data.local.ScreenTimeCreditsEntity
import com.singularitech.chronofit.data.preferences.UserPreferencesRepository

data class LegacyTargetApp(
    val packageName: String = "",
    val appName: String = "",
    val isEnabled: Boolean = true
)

data class LegacyMigrationPayload(
    val creditSeconds: Long,
    val minutesPerPushUp: Int,
    val policies: List<AppPolicyEntity>
)

object LegacyPrefsMigrator {

    private const val LEGACY_PREFS_NAME = "PushUpTimer"
    private val gson = Gson()

    fun parseLegacyData(
        timeCreditsMinutes: Int,
        minutesPerPushUp: Int,
        targetAppsJson: String?,
        now: Long = System.currentTimeMillis()
    ): LegacyMigrationPayload {
        val safeMinutes = timeCreditsMinutes.coerceAtLeast(0)
        val safeRate = minutesPerPushUp.coerceIn(1, 30)

        val parsedApps: List<LegacyTargetApp> = if (!targetAppsJson.isNullOrBlank()) {
            runCatching {
                val type = object : TypeToken<List<LegacyTargetApp>>() {}.type
                gson.fromJson<List<LegacyTargetApp>>(targetAppsJson, type).orEmpty()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val policies = parsedApps
            .filter { it.packageName.isNotBlank() }
            .distinctBy { it.packageName }
            .map { app ->
                AppPolicyEntity(
                    packageName = app.packageName,
                    appName = app.appName.ifBlank { app.packageName },
                    isEnabled = app.isEnabled,
                    policyType = AppPolicyType.EARN_SCREEN_TIME,
                    earnScreenTimeEnabled = app.isEnabled,
                    pushUpLockEnabled = false,
                    requiredPushUps = 10,
                    unlockDurationMinutes = 10,
                    isManuallyLocked = false,
                    updatedAt = now
                )
            }

        return LegacyMigrationPayload(
            creditSeconds = safeMinutes * 60L,
            minutesPerPushUp = safeRate,
            policies = policies
        )
    }

    suspend fun migrateIfNeeded(
        context: Context,
        dao: ChronoFitDao,
        prefsRepo: UserPreferencesRepository
    ) {
        val currentSettings = prefsRepo.getSettings()
        if (currentSettings.legacyMigrated) return

        val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val hasLegacyKeys = legacyPrefs.contains("time_credits") ||
            legacyPrefs.contains("minutes_per_pushup") ||
            legacyPrefs.contains("target_apps")

        if (hasLegacyKeys) {
            val payload = parseLegacyData(
                timeCreditsMinutes = legacyPrefs.getInt("time_credits", 0),
                minutesPerPushUp = legacyPrefs.getInt("minutes_per_pushup", 2),
                targetAppsJson = legacyPrefs.getString("target_apps", null)
            )

            prefsRepo.setMinutesPerPushUp(payload.minutesPerPushUp)
            if (payload.creditSeconds > 0L && dao.getCredits() == null) {
                dao.upsertCredits(
                    ScreenTimeCreditsEntity(
                        id = 1,
                        availableSeconds = payload.creditSeconds,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            if (payload.policies.isNotEmpty()) {
                dao.insertPoliciesIfAbsent(payload.policies)
            }
        }

        prefsRepo.markLegacyMigrated()
    }
}
