package com.singularitech.chronofit.domain.policy

import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.local.UnlockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessPolicyEvaluatorTest {

    private val instagramPolicyEarn = AppPolicyEntity(
        packageName = "com.instagram.android",
        appName = "Instagram",
        isEnabled = true,
        policyType = AppPolicyType.EARN_SCREEN_TIME,
        earnScreenTimeEnabled = true,
        pushUpLockEnabled = false
    )

    private val instagramPolicyLock = AppPolicyEntity(
        packageName = "com.instagram.android",
        appName = "Instagram",
        isEnabled = true,
        policyType = AppPolicyType.PUSHUP_TO_UNLOCK,
        earnScreenTimeEnabled = false,
        pushUpLockEnabled = true,
        requiredPushUps = 20,
        unlockDurationMinutes = 10,
        isManuallyLocked = true
    )

    private val instagramPolicyBoth = AppPolicyEntity(
        packageName = "com.instagram.android",
        appName = "Instagram",
        isEnabled = true,
        policyType = AppPolicyType.PUSHUP_TO_UNLOCK,
        earnScreenTimeEnabled = true,
        pushUpLockEnabled = true,
        requiredPushUps = 20,
        unlockDurationMinutes = 10,
        isManuallyLocked = true
    )

    @Test
    fun `excluded packages and launchers are always allowed`() {
        val decisionOwn = AccessPolicyEvaluator.evaluate(
            packageName = ExcludedPackages.CHRONOFIT_PACKAGE,
            policy = instagramPolicyLock,
            unlockAuth = null,
            availableCreditSeconds = 0L,
            nowMillis = 1000L
        )
        val decisionLauncher = AccessPolicyEvaluator.evaluate(
            packageName = "com.google.android.apps.nexuslauncher",
            policy = instagramPolicyLock.copy(packageName = "com.google.android.apps.nexuslauncher"),
            unlockAuth = null,
            availableCreditSeconds = 0L,
            nowMillis = 1000L,
            launcherPackages = setOf("com.google.android.apps.nexuslauncher")
        )
        assertEquals(AccessDecision.Allow, decisionOwn)
        assertEquals(AccessDecision.Allow, decisionLauncher)
    }

    @Test
    fun `earn mode allows when credits positive and blocks when zero`() {
        val allowed = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyEarn,
            unlockAuth = null,
            availableCreditSeconds = 120L,
            nowMillis = 1000L
        )
        assertTrue(allowed is AccessDecision.AllowAndTrackEarn)

        val blocked = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyEarn,
            unlockAuth = null,
            availableCreditSeconds = 0L,
            nowMillis = 1000L
        )
        assertTrue(blocked is AccessDecision.BlockForEarn)
    }

    @Test
    fun `pushup to unlock blocks when locked or expired and allows when active`() {
        val now = 1_000_000L
        val blockedNoAuth = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyLock,
            unlockAuth = null,
            availableCreditSeconds = 5000L,
            nowMillis = now
        )
        assertTrue(blockedNoAuth is AccessDecision.BlockForPushUpUnlock)

        val unlockedPolicy = instagramPolicyLock.copy(isManuallyLocked = false)
        val activeAuth = UnlockAuthorizationEntity(
            packageName = "com.instagram.android",
            grantedAt = now - 1000L,
            expiresAt = now + 60_000L,
            status = UnlockStatus.ACTIVE
        )
        val allowed = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = unlockedPolicy,
            unlockAuth = activeAuth,
            availableCreditSeconds = 0L,
            nowMillis = now
        )
        assertEquals(AccessDecision.Allow, allowed)

        val expiredDecision = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = unlockedPolicy,
            unlockAuth = activeAuth,
            availableCreditSeconds = 5000L,
            nowMillis = now + 60_000L
        )
        assertTrue(expiredDecision is AccessDecision.BlockForPushUpUnlock)
    }

    @Test
    fun `composable policy requires BOTH pushup unlock AND positive screen time credits`() {
        val now = 1_000_000L
        val activeAuth = UnlockAuthorizationEntity(
            packageName = "com.instagram.android",
            grantedAt = now - 1000L,
            expiresAt = now + 60_000L,
            status = UnlockStatus.ACTIVE
        )

        // 1. Manually locked + credits > 0 -> BlockForPushUpUnlock
        val lockedWithCredits = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyBoth,
            unlockAuth = null,
            availableCreditSeconds = 300L,
            nowMillis = now
        )
        assertTrue(lockedWithCredits is AccessDecision.BlockForPushUpUnlock)

        // 2. Unlocked + credits > 0 -> AllowAndTrackEarn (continues deducting credits)
        val unlockedWithCredits = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyBoth.copy(isManuallyLocked = false),
            unlockAuth = activeAuth,
            availableCreditSeconds = 300L,
            nowMillis = now
        )
        assertTrue(unlockedWithCredits is AccessDecision.AllowAndTrackEarn)

        // 3. Unlocked + credits == 0 -> BlockForEarn
        val unlockedNoCredits = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyBoth.copy(isManuallyLocked = false),
            unlockAuth = activeAuth,
            availableCreditSeconds = 0L,
            nowMillis = now
        )
        assertTrue(unlockedNoCredits is AccessDecision.BlockForEarn)

        // 4. Manually locked + credits == 0 -> BlockForPushUpUnlock
        val lockedNoCredits = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyBoth,
            unlockAuth = null,
            availableCreditSeconds = 0L,
            nowMillis = now
        )
        assertTrue(lockedNoCredits is AccessDecision.BlockForPushUpUnlock)
    }

    @Test
    fun `disabled policy always allows`() {
        val decision = AccessPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            policy = instagramPolicyLock.copy(isEnabled = false),
            unlockAuth = null,
            availableCreditSeconds = 0L,
            nowMillis = 1000L
        )
        assertEquals(AccessDecision.Allow, decision)
    }
}
