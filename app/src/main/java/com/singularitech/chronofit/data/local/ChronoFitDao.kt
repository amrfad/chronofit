package com.singularitech.chronofit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChronoFitDao {

    // --- App Policies ---
    @Query("SELECT * FROM app_policies ORDER BY appName COLLATE NOCASE ASC")
    fun observeAllPolicies(): Flow<List<AppPolicyEntity>>

    @Query("SELECT * FROM app_policies")
    suspend fun getAllPolicies(): List<AppPolicyEntity>

    @Query("SELECT * FROM app_policies WHERE packageName = :packageName LIMIT 1")
    suspend fun getPolicy(packageName: String): AppPolicyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPolicy(policy: AppPolicyEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPoliciesIfAbsent(policies: List<AppPolicyEntity>)

    @Query("DELETE FROM app_policies WHERE packageName = :packageName")
    suspend fun deletePolicy(packageName: String)

    @Query("UPDATE app_policies SET isEnabled = 0, earnScreenTimeEnabled = 0, pushUpLockEnabled = 0, isManuallyLocked = 0, updatedAt = :now")
    suspend fun disableAllPolicies(now: Long)

    @Query("UPDATE app_policies SET isManuallyLocked = :locked, updatedAt = :now WHERE packageName = :packageName")
    suspend fun setManuallyLocked(packageName: String, locked: Boolean, now: Long)

    // --- Unlock Authorizations ---
    @Query("SELECT * FROM unlock_authorizations")
    fun observeAllAuthorizations(): Flow<List<UnlockAuthorizationEntity>>

    @Query("SELECT * FROM unlock_authorizations")
    suspend fun getAllAuthorizations(): List<UnlockAuthorizationEntity>

    @Query("SELECT * FROM unlock_authorizations WHERE packageName = :packageName LIMIT 1")
    suspend fun getAuthorization(packageName: String): UnlockAuthorizationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAuthorization(auth: UnlockAuthorizationEntity)

    @Query("DELETE FROM unlock_authorizations WHERE packageName = :packageName")
    suspend fun deleteAuthorization(packageName: String)

    @Query(
        "UPDATE unlock_authorizations SET status = 'EXPIRED' " +
            "WHERE (status = 'ACTIVE' OR status = 'EMERGENCY_BYPASS') " +
            "AND expiresAt IS NOT NULL AND expiresAt <= :now"
    )
    suspend fun expireStaleAuthorizations(now: Long): Int

    @Query(
        "UPDATE unlock_authorizations SET status = 'REVOKED' " +
            "WHERE packageName = :packageName AND (status = 'ACTIVE' OR status = 'EMERGENCY_BYPASS')"
    )
    suspend fun revokeAuthorization(packageName: String)

    // --- Screen Time Credits ---
    @Query("SELECT * FROM screen_time_credits WHERE id = 1")
    fun observeCredits(): Flow<ScreenTimeCreditsEntity?>

    @Query("SELECT * FROM screen_time_credits WHERE id = 1")
    suspend fun getCredits(): ScreenTimeCreditsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCredits(credits: ScreenTimeCreditsEntity)

    @Insert
    suspend fun insertCreditTransaction(tx: CreditTransactionEntity)

    // --- Exercise Sessions ---
    @Insert
    suspend fun insertSession(session: ExerciseSessionEntity): Long

    @Query("SELECT * FROM exercise_sessions ORDER BY completedAt DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int = 20): Flow<List<ExerciseSessionEntity>>

    @Query(
        "SELECT COALESCE(SUM(completedReps), 0) FROM exercise_sessions " +
            "WHERE completedAt >= :startOfDayMillis AND result = 'COMPLETED'"
    )
    fun observeTodayReps(startOfDayMillis: Long): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM exercise_sessions " +
            "WHERE completedAt >= :startOfDayMillis AND result = 'COMPLETED'"
    )
    fun observeTodaySessionCount(startOfDayMillis: Long): Flow<Int>

    // --- Transactional Operations ---

    @Transaction
    suspend fun completeEarnSession(
        session: ExerciseSessionEntity,
        earnedSeconds: Long,
        now: Long
    ) {
        insertSession(session)
        if (earnedSeconds > 0L) {
            val current = getCredits()?.availableSeconds ?: 0L
            upsertCredits(
                ScreenTimeCreditsEntity(
                    id = 1,
                    availableSeconds = current + earnedSeconds,
                    updatedAt = now
                )
            )
            insertCreditTransaction(
                CreditTransactionEntity(
                    timestamp = now,
                    deltaSeconds = earnedSeconds,
                    reason = "EARN_EXERCISE",
                    packageName = session.associatedPackageName
                )
            )
        }
    }

    /**
     * Grants temporary unlock authorization for ONLY [authorization.packageName]
     * and clears manual lock for that specific package. Never touches Earn Screen Time credits.
     */
    @Transaction
    suspend fun completeUnlockSession(
        session: ExerciseSessionEntity,
        authorization: UnlockAuthorizationEntity,
        now: Long
    ) {
        insertSession(session)
        upsertAuthorization(authorization)
        setManuallyLocked(authorization.packageName, locked = false, now = now)
    }

    @Transaction
    suspend fun activateManualLock(
        packageName: String,
        appName: String,
        requiredPushUps: Int,
        unlockDurationMinutes: Int,
        now: Long
    ) {
        val existing = getPolicy(packageName)
        upsertPolicy(
            AppPolicyEntity(
                packageName = packageName,
                appName = appName,
                isEnabled = true,
                policyType = AppPolicyType.PUSHUP_TO_UNLOCK,
                earnScreenTimeEnabled = existing?.earnScreenTimeEnabled ?: false,
                pushUpLockEnabled = true,
                requiredPushUps = requiredPushUps.coerceIn(1, 50),
                unlockDurationMinutes = unlockDurationMinutes.coerceAtLeast(0),
                isManuallyLocked = true,
                updatedAt = now
            )
        )
        revokeAuthorization(packageName)
    }

    @Transaction
    suspend fun removeManualLock(packageName: String, now: Long) {
        val existing = getPolicy(packageName)
        deleteAuthorization(packageName)
        if (existing?.earnScreenTimeEnabled == true) {
            upsertPolicy(
                existing.copy(
                    pushUpLockEnabled = false,
                    isManuallyLocked = false,
                    policyType = AppPolicyType.EARN_SCREEN_TIME,
                    updatedAt = now
                )
            )
        } else {
            deletePolicy(packageName)
        }
    }

    @Transaction
    suspend fun grantEmergencyBypass(
        packageName: String,
        expiresAt: Long,
        now: Long
    ) {
        upsertAuthorization(
            UnlockAuthorizationEntity(
                packageName = packageName,
                grantedAt = now,
                expiresAt = expiresAt,
                status = UnlockStatus.EMERGENCY_BYPASS
            )
        )
        setManuallyLocked(packageName, locked = false, now = now)
    }

    @Transaction
    suspend fun deductCreditSeconds(
        deltaSeconds: Long,
        packageName: String?,
        now: Long
    ): Long {
        if (deltaSeconds <= 0L) return getCredits()?.availableSeconds ?: 0L
        val current = getCredits()?.availableSeconds ?: 0L
        val updated = (current - deltaSeconds).coerceAtLeast(0L)
        upsertCredits(
            ScreenTimeCreditsEntity(
                id = 1,
                availableSeconds = updated,
                updatedAt = now
            )
        )
        if (current != updated) {
            insertCreditTransaction(
                CreditTransactionEntity(
                    timestamp = now,
                    deltaSeconds = -(current - updated),
                    reason = "FOREGROUND_USAGE",
                    packageName = packageName
                )
            )
        }
        return updated
    }
}
