package com.singularitech.chronofit.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AppPolicyType {
    EARN_SCREEN_TIME,
    PUSHUP_TO_UNLOCK
}

enum class UnlockStatus {
    ACTIVE,
    EXPIRED,
    REVOKED,
    EMERGENCY_BYPASS
}

enum class SessionResult {
    COMPLETED,
    CANCELLED,
    INCOMPLETE
}

@Entity(tableName = "app_policies")
data class AppPolicyEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isEnabled: Boolean = true,
    val policyType: AppPolicyType = AppPolicyType.EARN_SCREEN_TIME,
    val earnScreenTimeEnabled: Boolean = false,
    val pushUpLockEnabled: Boolean = false,
    val requiredPushUps: Int = 20,
    val unlockDurationMinutes: Int = 10,
    val isManuallyLocked: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "unlock_authorizations")
data class UnlockAuthorizationEntity(
    @PrimaryKey val packageName: String,
    val grantedAt: Long,
    val expiresAt: Long?,
    val status: UnlockStatus
)

@Entity(tableName = "exercise_sessions")
data class ExerciseSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAt: Long,
    val completedAt: Long,
    val exerciseType: String = "PUSH_UP",
    val completedReps: Int,
    val targetReps: Int?,
    val result: SessionResult,
    val mode: AppPolicyType,
    val associatedPackageName: String? = null
)

@Entity(tableName = "screen_time_credits")
data class ScreenTimeCreditsEntity(
    @PrimaryKey val id: Int = 1,
    val availableSeconds: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "credit_transactions")
data class CreditTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val deltaSeconds: Long,
    val reason: String,
    val packageName: String? = null
)
