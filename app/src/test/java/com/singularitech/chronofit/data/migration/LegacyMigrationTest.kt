package com.singularitech.chronofit.data.migration

import com.singularitech.chronofit.data.local.AppPolicyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyMigrationTest {

    @Test
    fun `parseLegacyData migrates credits rate and target apps as earn policies`() {
        val json = """
            [
              {"packageName":"com.instagram.android","appName":"Instagram","isEnabled":true},
              {"packageName":"com.zhiliaoapp.musically","appName":"TikTok","isEnabled":false}
            ]
        """.trimIndent()

        val payload = LegacyPrefsMigrator.parseLegacyData(
            timeCreditsMinutes = 12,
            minutesPerPushUp = 3,
            targetAppsJson = json,
            now = 1234L
        )

        assertEquals(720L, payload.creditSeconds)
        assertEquals(3, payload.minutesPerPushUp)
        assertEquals(2, payload.policies.size)
        assertEquals(AppPolicyType.EARN_SCREEN_TIME, payload.policies[0].policyType)
        assertTrue(payload.policies[0].earnScreenTimeEnabled)
        assertEquals(false, payload.policies[0].pushUpLockEnabled)
        assertTrue(payload.policies[0].isEnabled)
        assertEquals(false, payload.policies[1].isEnabled)
        assertEquals(false, payload.policies[1].earnScreenTimeEnabled)
    }

    @Test
    fun `parseLegacyData handles malformed json gracefully`() {
        val payload = LegacyPrefsMigrator.parseLegacyData(
            timeCreditsMinutes = 5,
            minutesPerPushUp = 2,
            targetAppsJson = "{bad json"
        )
        assertEquals(300L, payload.creditSeconds)
        assertTrue(payload.policies.isEmpty())
    }
}
