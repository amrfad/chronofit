package com.singularitech.chronofit.data.repository

import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.local.ChronoFitDao
import com.singularitech.chronofit.data.local.ExerciseSessionEntity
import com.singularitech.chronofit.data.local.SessionResult
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.local.UnlockStatus
import com.singularitech.chronofit.data.preferences.UserPreferencesRepository
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.domain.credits.CreditCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

class ChronoFitRepository(
    private val dao: ChronoFitDao,
    private val prefsRepo: UserPreferencesRepository
) {
    val policiesFlow: Flow<List<AppPolicyEntity>> = dao.observeAllPolicies()
    val authorizationsFlow: Flow<List<UnlockAuthorizationEntity>> = dao.observeAllAuthorizations()
    val creditsSecondsFlow: Flow<Long> = dao.observeCredits().map { it?.availableSeconds ?: 0L }
    val settingsFlow: Flow<UserSettings> = prefsRepo.settingsFlow

    fun observeTodayReps(): Flow<Int> = dao.observeTodayReps(startOfTodayMillis())
    fun observeTodaySessionCount(): Flow<Int> = dao.observeTodaySessionCount(startOfTodayMillis())
    fun observeRecentSessions(limit: Int = 20): Flow<List<ExerciseSessionEntity>> =
        dao.observeRecentSessions(limit)

    suspend fun getPolicy(packageName: String): AppPolicyEntity? = dao.getPolicy(packageName)

    suspend fun savePolicy(policy: AppPolicyEntity) {
        dao.upsertPolicy(policy.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun removePolicy(packageName: String) {
        dao.deletePolicy(packageName)
        dao.deleteAuthorization(packageName)
    }

    suspend fun removeManualLock(packageName: String) {
        dao.removeManualLock(packageName, System.currentTimeMillis())
    }

    suspend fun activateManualLock(
        packageName: String,
        appName: String,
        requiredPushUps: Int,
        unlockDurationMinutes: Int
    ) {
        val now = System.currentTimeMillis()
        dao.activateManualLock(
            packageName = packageName,
            appName = appName,
            requiredPushUps = requiredPushUps,
            unlockDurationMinutes = unlockDurationMinutes,
            now = now
        )
    }

    suspend fun relockApp(packageName: String) {
        val now = System.currentTimeMillis()
        dao.revokeAuthorization(packageName)
        dao.setManuallyLocked(packageName, locked = true, now = now)
    }

    suspend fun disableAllRestrictions() {
        dao.disableAllPolicies(System.currentTimeMillis())
    }

    suspend fun completeEarnSession(
        startedAt: Long,
        completedReps: Int,
        associatedPackageName: String? = null
    ): Long {
        val now = System.currentTimeMillis()
        val settings = prefsRepo.getSettings()
        val earnedSeconds = CreditCalculator.secondsEarned(completedReps, settings.minutesPerPushUp)
        val session = ExerciseSessionEntity(
            startedAt = startedAt,
            completedAt = now,
            completedReps = completedReps,
            targetReps = null,
            result = if (completedReps > 0) SessionResult.COMPLETED else SessionResult.CANCELLED,
            mode = AppPolicyType.EARN_SCREEN_TIME,
            associatedPackageName = associatedPackageName
        )
        dao.completeEarnSession(session, earnedSeconds, now)
        return earnedSeconds
    }

    /**
     * Completes a Mode B (Push-up to Unlock) exercise session and grants temporary access
     * ONLY to [packageName]. Never modifies Earn Screen Time credits.
     */
    suspend fun completeUnlockSession(
        packageName: String,
        startedAt: Long,
        completedReps: Int,
        targetReps: Int,
        unlockDurationMinutes: Int
    ) {
        val now = System.currentTimeMillis()
        val expiresAt = if (unlockDurationMinutes > 0) {
            now + unlockDurationMinutes * 60_000L
        } else {
            null
        }
        val session = ExerciseSessionEntity(
            startedAt = startedAt,
            completedAt = now,
            completedReps = completedReps,
            targetReps = targetReps,
            result = SessionResult.COMPLETED,
            mode = AppPolicyType.PUSHUP_TO_UNLOCK,
            associatedPackageName = packageName
        )
        val auth = UnlockAuthorizationEntity(
            packageName = packageName,
            grantedAt = now,
            expiresAt = expiresAt,
            status = UnlockStatus.ACTIVE
        )
        dao.completeUnlockSession(session, auth, now)
    }

    suspend fun logIncompleteSession(
        mode: AppPolicyType,
        startedAt: Long,
        completedReps: Int,
        targetReps: Int?,
        associatedPackageName: String?
    ) {
        if (completedReps <= 0 && targetReps == null) return
        dao.insertSession(
            ExerciseSessionEntity(
                startedAt = startedAt,
                completedAt = System.currentTimeMillis(),
                completedReps = completedReps,
                targetReps = targetReps,
                result = SessionResult.CANCELLED,
                mode = mode,
                associatedPackageName = associatedPackageName
            )
        )
    }

    suspend fun tryEmergencyBypass(packageName: String): Boolean {
        val settings = prefsRepo.getSettings()
        if (!settings.emergencyBypassEnabled) return false

        val now = System.currentTimeMillis()
        val cooldownMs = settings.emergencyBypassCooldownMinutes * 60_000L
        if (settings.lastEmergencyBypassAt > 0L && (now - settings.lastEmergencyBypassAt) < cooldownMs) {
            return false
        }

        val expiresAt = now + settings.emergencyBypassMinutes * 60_000L
        dao.grantEmergencyBypass(packageName, expiresAt, now)
        prefsRepo.recordEmergencyBypass(now)
        return true
    }

    suspend fun getRemainingBypassCooldownSeconds(now: Long = System.currentTimeMillis()): Long {
        val settings = prefsRepo.getSettings()
        if (settings.lastEmergencyBypassAt <= 0L) return 0L
        val cooldownMs = settings.emergencyBypassCooldownMinutes * 60_000L
        val remainingMs = (settings.lastEmergencyBypassAt + cooldownMs) - now
        return if (remainingMs > 0L) (remainingMs + 999L) / 1000L else 0L
    }

    suspend fun deductCreditSeconds(deltaSeconds: Long, packageName: String?): Long {
        return dao.deductCreditSeconds(deltaSeconds, packageName, System.currentTimeMillis())
    }

    suspend fun expireStaleAuthorizations(): Int {
        return dao.expireStaleAuthorizations(System.currentTimeMillis())
    }

    private fun startOfTodayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
