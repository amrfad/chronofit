package com.singularitech.chronofit.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.local.UnlockStatus
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.domain.credits.CreditCalculator
import com.singularitech.chronofit.ui.components.AppIconImage
import com.singularitech.chronofit.ui.components.ChronoHairlineDivider
import com.singularitech.chronofit.ui.components.SectionMicroLabel
import com.singularitech.chronofit.ui.components.StatusPill
import com.singularitech.chronofit.util.PermissionStatus

@Composable
fun HomeScreen(
    creditsSeconds: Long,
    policies: List<AppPolicyEntity>,
    authorizations: List<UnlockAuthorizationEntity>,
    settings: UserSettings,
    todayReps: Int,
    todaySessions: Int,
    permissionStatus: PermissionStatus,
    onOpenPermissions: () -> Unit,
    onStartEarnExercise: () -> Unit,
    onOpenLockTab: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onUnlockWithPushUps: (AppPolicyEntity) -> Unit
) {
    val now = System.currentTimeMillis()
    val earnApps = policies.filter { it.isEnabled && it.earnScreenTimeEnabled }
    val lockApps = policies.filter { it.isEnabled && it.pushUpLockEnabled }
    val authMap = authorizations.associateBy { it.packageName }

    val currentlyLockedApps = lockApps.filter { policy ->
        val auth = authMap[policy.packageName]
        val isUnlocked = auth != null &&
            !policy.isManuallyLocked &&
            (auth.status == UnlockStatus.ACTIVE || auth.status == UnlockStatus.EMERGENCY_BYPASS) &&
            (auth.expiresAt == null || now < auth.expiresAt)
        !isUnlocked
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CHRONOFIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    StatusPill(
                        label = if (permissionStatus.coreProtectionReady) "Active" else "Setup Needed",
                        isPositive = permissionStatus.coreProtectionReady,
                        onClick = onOpenPermissions
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Hero Screen-Time Bank Readout (Flat Instrument Band)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionMicroLabel(
                        text = "SCREEN TIME BANK · ${settings.minutesPerPushUp}M/REP · ${earnApps.size} APPS"
                    )

                    Text(
                        text = CreditCalculator.formatDuration(creditsSeconds),
                        style = MaterialTheme.typography.displayLarge,
                        color = if (creditsSeconds > 0L) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    )

                    val bankProgress = (creditsSeconds.toFloat() / 3600f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { bankProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        strokeCap = StrokeCap.Butt,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onStartEarnExercise,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Earn Credits")
                        }

                        TextButton(onClick = onOpenAppsTab) {
                            Text("Manage Apps")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                ChronoHairlineDivider()
            }

            // Today Telemetry Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionMicroLabel(text = "TODAY · $todayReps REPS · $todaySessions SESSIONS")
                    SectionMicroLabel(text = "${currentlyLockedApps.size} LOCKED")
                }
                ChronoHairlineDivider()
            }

            // Active Push-up Locks Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionMicroLabel(text = "PUSH-UP APP LOCKS")
                    if (lockApps.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenLockTab,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Configure", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (currentlyLockedApps.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No apps locked right now.",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Use the Lock button below whenever you want deliberate friction before opening a distracting app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(currentlyLockedApps, key = { it.packageName }) { policy ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconImage(
                            packageName = policy.packageName,
                            appName = policy.appName,
                            size = 38.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = policy.appName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${policy.requiredPushUps} REPS TO UNLOCK",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        FilledTonalButton(
                            onClick = { onUnlockWithPushUps(policy) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text("Unlock")
                        }
                    }
                    ChronoHairlineDivider(modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }

        // Pinned Thumb-Zone Impulse Lock Bar
        ChronoHairlineDivider()
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onOpenLockTab,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Lock an App Now", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
