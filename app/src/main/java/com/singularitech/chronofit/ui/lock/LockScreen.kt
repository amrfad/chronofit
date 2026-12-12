package com.singularitech.chronofit.ui.lock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.singularitech.chronofit.util.InstalledAppInfo
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LockScreen(
    installedApps: List<InstalledAppInfo>,
    policies: List<AppPolicyEntity>,
    authorizations: List<UnlockAuthorizationEntity>,
    settings: UserSettings,
    onLockApp: (packageName: String, appName: String, requiredPushUps: Int, unlockDurationMinutes: Int) -> Unit,
    onUnlockWithPushUps: (AppPolicyEntity) -> Unit,
    onRelockApp: (String) -> Unit,
    onRemoveLock: (String) -> Unit
) {
    var selectedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var targetPushUps by remember(settings.defaultLockPushUps) {
        mutableIntStateOf(settings.defaultLockPushUps)
    }
    var unlockDurationMinutes by remember(settings.defaultUnlockDurationMinutes) {
        mutableIntStateOf(settings.defaultUnlockDurationMinutes)
    }
    var showAppPicker by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val authMap = authorizations.associateBy { it.packageName }
    val lockedPolicies = policies.filter { it.pushUpLockEnabled && it.isEnabled }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Push-up App Lock",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Lock an app when you choose to stop scrolling. Complete push-ups to unlock it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Manual Lock Composer Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "1. Choose application",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        onClick = { showAppPicker = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val chosen = selectedApp
                            if (chosen != null) {
                                AppIconImage(
                                    packageName = chosen.packageName,
                                    appName = chosen.appName,
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(chosen.appName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Tap to change",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Select an app to lock...",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "2. Push-up requirement",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$targetPushUps push-ups",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = targetPushUps.toFloat(),
                            onValueChange = { targetPushUps = it.roundToInt().coerceIn(1, 50) },
                            valueRange = 1f..50f
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "3. Unlock window after completion",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(5, 10, 15, 30, 60, 0).forEach { mins ->
                                FilterChip(
                                    selected = unlockDurationMinutes == mins,
                                    onClick = { unlockDurationMinutes = mins },
                                    label = { Text(if (mins == 0) "Until re-locked" else "${mins}m") }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            selectedApp?.let { app ->
                                onLockApp(app.packageName, app.appName, targetPushUps, unlockDurationMinutes)
                                selectedApp = null
                            }
                        },
                        enabled = selectedApp != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Lock App")
                    }
                }
            }
        }

        if (lockedPolicies.isNotEmpty()) {
            item {
                Text(
                    text = "Active Push-up Locks (${lockedPolicies.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            items(lockedPolicies, key = { it.packageName }) { policy ->
                val auth = authMap[policy.packageName]
                val isUnlocked = auth != null &&
                    !policy.isManuallyLocked &&
                    (auth.status == UnlockStatus.ACTIVE || auth.status == UnlockStatus.EMERGENCY_BYPASS) &&
                    (auth.expiresAt == null || now < auth.expiresAt)

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppIconImage(
                                packageName = policy.packageName,
                                appName = policy.appName,
                                size = 42.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(policy.appName, style = MaterialTheme.typography.titleMedium)
                                val statusText = if (isUnlocked) {
                                    val exp = auth?.expiresAt
                                    if (exp != null) {
                                        val remSec = ((exp - now) / 1000L).coerceAtLeast(0L)
                                        "Unlocked • ${CreditCalculator.formatDuration(remSec)} left"
                                    } else {
                                        "Unlocked until re-locked"
                                    }
                                } else {
                                    "Locked • ${policy.requiredPushUps} push-ups required"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isUnlocked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    }
                                )
                            }
                            IconButton(onClick = { onRemoveLock(policy.packageName) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove lock",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isUnlocked) {
                                OutlinedButton(
                                    onClick = { onRelockApp(policy.packageName) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Re-lock Now")
                                }
                            } else {
                                Button(
                                    onClick = { onUnlockWithPushUps(policy) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.FitnessCenter, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Do ${policy.requiredPushUps} Push-ups to Unlock")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerBottomSheet(
            apps = installedApps,
            onSelect = {
                selectedApp = it
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppPickerBottomSheet(
    apps: List<InstalledAppInfo>,
    onSelect: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter { it.appName.contains(query, ignoreCase = true) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Select Application", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search installed apps") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(app) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconImage(app.packageName, app.appName, size = 38.dp)
                        Text(app.appName, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
