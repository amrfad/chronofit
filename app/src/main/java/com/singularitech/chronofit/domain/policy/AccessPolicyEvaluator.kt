package com.singularitech.chronofit.domain.policy

import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.local.UnlockStatus

sealed class AccessDecision {
    data object Allow : AccessDecision()
    data class AllowAndTrackEarn(val packageName: String) : AccessDecision()
    data class BlockForEarn(val packageName: String, val appName: String) : AccessDecision()
    data class BlockForPushUpUnlock(
        val packageName: String,
        val appName: String,
        val requiredPushUps: Int,
        val unlockDurationMinutes: Int
    ) : AccessDecision()
}

object ExcludedPackages {
    const val CHRONOFIT_PACKAGE = "com.singularitech.chronofit"

    private val systemPrefixesOrPackages = setOf(
        CHRONOFIT_PACKAGE,
        "com.android.systemui",
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.emergency",
        "com.android.incallui",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin"
    )

    fun isExcluded(packageName: String, launcherPackages: Set<String> = emptySet()): Boolean {
        if (packageName.isBlank()) return true
        if (packageName in systemPrefixesOrPackages) return true
        if (packageName in launcherPackages) return true
        if (packageName.contains("emergency", ignoreCase = true)) return true
        if (packageName.contains("dialer", ignoreCase = true)) return true
        return false
    }
}

object AccessPolicyEvaluator {

    fun evaluate(
        packageName: String,
        policy: AppPolicyEntity?,
        unlockAuth: UnlockAuthorizationEntity?,
        availableCreditSeconds: Long,
        nowMillis: Long,
        launcherPackages: Set<String> = emptySet()
    ): AccessDecision {
        if (ExcludedPackages.isExcluded(packageName, launcherPackages)) {
            return AccessDecision.Allow
        }

        if (policy == null || !policy.isEnabled) {
            return AccessDecision.Allow
        }

        // 1. Check Manual Push-up App Lock first (if enabled)
        if (policy.pushUpLockEnabled) {
            val hasValidAuth = unlockAuth != null &&
                !policy.isManuallyLocked &&
                (unlockAuth.status == UnlockStatus.ACTIVE || unlockAuth.status == UnlockStatus.EMERGENCY_BYPASS) &&
                (unlockAuth.expiresAt == null || nowMillis < unlockAuth.expiresAt)

            if (!hasValidAuth) {
                return AccessDecision.BlockForPushUpUnlock(
                    packageName = policy.packageName,
                    appName = policy.appName,
                    requiredPushUps = policy.requiredPushUps,
                    unlockDurationMinutes = policy.unlockDurationMinutes
                )
            }
        }

        // 2. Check Earn Screen Time credits (if enabled)
        if (policy.earnScreenTimeEnabled) {
            return if (availableCreditSeconds > 0L) {
                AccessDecision.AllowAndTrackEarn(packageName)
            } else {
                AccessDecision.BlockForEarn(
                    packageName = policy.packageName,
                    appName = policy.appName
                )
            }
        }

        return AccessDecision.Allow
    }
}
