package com.singularitech.chronofit.domain.policy

import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.local.UnlockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeIsolationTest {

    @Test
    fun `unlocking one pushup-locked app does not unlock another app`() {
        val now = 10_000L
        val igPolicy = AppPolicyEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            isEnabled = true,
            policyType = AppPolicyType.PUSHUP_TO_UNLOCK,
            earnScreenTimeEnabled = false,
            pushUpLockEnabled = true,
            requiredPushUps = 20,
            unlockDurationMinutes = 10,
            isManuallyLocked = false
        )
        val ytPolicy = AppPolicyEntity(
            packageName = "com.google.android.youtube",
            appName = "YouTube",
            isEnabled = true,
            policyType = AppPolicyType.PUSHUP_TO_UNLOCK,
            earnScreenTimeEnabled = false,
            pushUpLockEnabled = true,
            requiredPushUps = 15,
            unlockDurationMinutes = 10,
            isManuallyLocked = true
        )

        val igAuth = UnlockAuthorizationEntity(
            packageName = "com.instagram.android",
            grantedAt = now,
            expiresAt = now + 600_000L,
            status = UnlockStatus.ACTIVE
        )

        val igDecision = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = igPolicy,
            unlockAuth = igAuth,
            availableCreditSeconds = 0L,
            nowMillis = now + 1000L
        )
        val ytDecision = AccessPolicyEvaluator.evaluate(
            packageName = "com.google.android.youtube",
            policy = ytPolicy,
            unlockAuth = null,
            availableCreditSeconds = 9999L,
            nowMillis = now + 1000L
        )

        assertEquals(AccessDecision.Allow, igDecision)
        assertTrue(ytDecision is AccessDecision.BlockForPushUpUnlock)
    }
}
