package com.singularitech.chronofit.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.local.UnlockStatus
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.domain.credits.CreditCalculator
import com.singularitech.chronofit.ui.components.AppIconImage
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ChronoFit",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Intentional friction for digital focus",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    label = if (permissionStatus.coreProtectionReady) "Active" else "Setup Needed",
                    isPositive = permissionStatus.coreProtectionReady,
                    onClick = onOpenPermissions
                )
            }
        }

        // Manual Push-up App Lock Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Manual Push-up App Lock",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = if (currentlyLockedApps.isEmpty()) {
                            "Feeling pulled into endless scrolling? Pick an app and lock it behind a push-up challenge."
                        } else {
                            "${currentlyLockedApps.size} app${if (currentlyLockedApps.size == 1) "" else "s"} currently locked behind push-ups."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (currentlyLockedApps.isNotEmpty()) {
                        val firstLocked = currentlyLockedApps.first()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIconImage(
                                    packageName = firstLocked.packageName,
                                    appName = firstLocked.appName,
                                    size = 38.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = firstLocked.appName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${firstLocked.requiredPushUps} push-ups to unlock",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(onClick = { onUnlockWithPushUps(firstLocked) }) {
                                    Text("Unlock")
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onOpenLockTab,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Lock an App Now")
                    }
                }
            }
        }

        // Earn Screen Time Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Earn Screen Time",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Text(
                            text = "${settings.minutesPerPushUp}m / rep",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = CreditCalculator.formatDuration(creditsSeconds),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "${earnApps.size} monitored app${if (earnApps.size == 1) "" else "s"} • Credits deduct while in foreground",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onStartEarnExercise,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Earn Credits")
                        }
                        OutlinedButton(
                            onClick = onOpenAppsTab,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Apps")
                        }
                    }
                }
            }
        }

        // Today's Activity Summary
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Today's Activity",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$todayReps push-ups",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Completed",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$todaySessions session${if (todaySessions == 1) "" else "s"}",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
            }
        }
    }
}
