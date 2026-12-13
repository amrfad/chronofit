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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.singularitech.chronofit.data.local.AppPolicyEntity
import com.singularitech.chronofit.data.local.UnlockAuthorizationEntity
import com.singularitech.chronofit.data.local.UnlockStatus
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.domain.credits.CreditCalculator
import com.singularitech.chronofit.ui.components.AppIconImage
import com.singularitech.chronofit.ui.components.ChronoHairlineDivider
import com.singularitech.chronofit.ui.components.SectionMicroLabel
import com.singularitech.chronofit.util.InstalledAppInfo

@OptIn(ExperimentalLayoutApi::class)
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

    // Quick-pick prioritizes configured apps first, then top installed apps
    val quickPickApps = remember(installedApps, policies) {
        val configuredPkgs = policies.map { it.packageName }.toSet()
        val prioritized = installedApps.filter { it.packageName in configuredPkgs }
        val remaining = installedApps.filter { it.packageName !in configuredPkgs }
        (prioritized + remaining).take(6)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Push-up App Lock",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Pick an app to lock immediately. Complete push-ups to restore access.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // 1. Quick-Pick App Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionMicroLabel(
                        text = "1. SELECT APPLICATION",
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(quickPickApps, key = { it.packageName }) { app ->
                            val isSelected = selectedApp?.packageName == app.packageName
                            Surface(
                                onClick = { selectedApp = app },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.width(86.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AppIconImage(app.packageName, app.appName, size = 34.dp)
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        item {
                            Surface(
                                onClick = { showAppPicker = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.width(86.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = "Browse all",
                                        modifier = Modifier.size(34.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Browse",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                ChronoHairlineDivider()
            }

            // 2. Tactile Rep Target & Stepper
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionMicroLabel(text = "2. PUSH-UP TARGET")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { targetPushUps = (targetPushUps - 1).coerceAtLeast(1) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "$targetPushUps REPS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            IconButton(
                                onClick = { targetPushUps = (targetPushUps + 1).coerceAtMost(50) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(10, 15, 20, 30, 50).forEach { preset ->
                            FilterChip(
                                selected = targetPushUps == preset,
                                onClick = { targetPushUps = preset },
                                label = { Text("$preset", style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    SectionMicroLabel(text = "3. UNLOCK WINDOW")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(5, 10, 15, 30, 60, 0).forEach { mins ->
                            FilterChip(
                                selected = unlockDurationMinutes == mins,
                                onClick = { unlockDurationMinutes = mins },
                                label = {
                                    Text(
                                        text = if (mins == 0) "Manual" else "${mins}m",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                }
                ChronoHairlineDivider()
            }

            // 3. Active Locks List (Flat Hairline Rows)
            if (lockedPolicies.isNotEmpty()) {
                item {
                    SectionMicroLabel(
                        text = "ACTIVE LOCKS (${lockedPolicies.size})",
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
                    )
                }

                items(lockedPolicies, key = { it.packageName }) { policy ->
                    val auth = authMap[policy.packageName]
                    val isUnlocked = auth != null &&
                        !policy.isManuallyLocked &&
                        (auth.status == UnlockStatus.ACTIVE || auth.status == UnlockStatus.EMERGENCY_BYPASS) &&
                        (auth.expiresAt == null || now < auth.expiresAt)

                    Column(modifier = Modifier.fillMaxWidth()) {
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
                                size = 40.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(policy.appName, style = MaterialTheme.typography.titleMedium)
                                val statusText = if (isUnlocked) {
                                    val exp = auth?.expiresAt
                                    if (exp != null) {
                                        val remSec = ((exp - now) / 1000L).coerceAtLeast(0L)
                                        "UNLOCKED · ${CreditCalculator.formatDuration(remSec).uppercase()} LEFT"
                                    } else {
                                        "UNLOCKED · MANUAL"
                                    }
                                } else {
                                    "LOCKED · ${policy.requiredPushUps} REPS"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUnlocked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    }
                                )
                            }

                            if (isUnlocked) {
                                OutlinedButton(
                                    onClick = { onRelockApp(policy.packageName) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Re-lock")
                                }
                            } else {
                                Button(
                                    onClick = { onUnlockWithPushUps(policy) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Unlock")
                                }
                            }

                            IconButton(onClick = { onRemoveLock(policy.packageName) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove lock",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ChronoHairlineDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
            }
        }

        // Pinned Thumb-Zone Lock CTA Bar
        ChronoHairlineDivider()
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth()
        ) {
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
                Text(
                    text = selectedApp?.let { "Lock ${it.appName} · $targetPushUps Reps" }
                        ?: "Select an App Above to Lock",
                    style = MaterialTheme.typography.labelLarge
                )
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
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier.height(380.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(app) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIconImage(app.packageName, app.appName, size = 36.dp)
                        Text(app.appName, style = MaterialTheme.typography.bodyLarge)
                    }
                    ChronoHairlineDivider()
                }
            }
        }
    }
}
