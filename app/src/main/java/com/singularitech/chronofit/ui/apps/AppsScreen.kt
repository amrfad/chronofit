package com.singularitech.chronofit.ui.apps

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.ui.components.AppIconImage
import com.singularitech.chronofit.ui.components.PolicyBadgesRow
import com.singularitech.chronofit.util.InstalledAppInfo
import kotlin.math.roundToInt

private enum class AppsFilter(val label: String) {
    ALL("All"),
    CONFIGURED("Configured"),
    EARN("Earn Time"),
    LOCK("Push-up Lock")
}

@Composable
fun AppsScreen(
    installedApps: List<InstalledAppInfo>,
    policies: List<AppPolicyEntity>,
    settings: UserSettings,
    onSavePolicy: (AppPolicyEntity) -> Unit,
    onRemovePolicy: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppsFilter.ALL) }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val policyMap = remember(policies) { policies.associateBy { it.packageName } }

    val filteredApps = remember(installedApps, policyMap, query, filter) {
        installedApps.filter { app ->
            val matchesQuery = query.isBlank() || app.appName.contains(query, ignoreCase = true)
            if (!matchesQuery) return@filter false
            val policy = policyMap[app.packageName]
            when (filter) {
                AppsFilter.ALL -> true
                AppsFilter.CONFIGURED -> policy?.isEnabled == true &&
                    (policy.earnScreenTimeEnabled || policy.pushUpLockEnabled)
                AppsFilter.EARN -> policy?.isEnabled == true && policy.earnScreenTimeEnabled
                AppsFilter.LOCK -> policy?.isEnabled == true && policy.pushUpLockEnabled
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Managed Apps", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Combine Earn Screen Time and Push-up to Unlock, or use either independently.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search installed apps") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppsFilter.entries.forEach { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text(item.label) }
                    )
                }
            }
        }

        items(filteredApps, key = { it.packageName }) { app ->
            val policy = policyMap[app.packageName]
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editingApp = app }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppIconImage(app.packageName, app.appName, size = 40.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(app.appName, style = MaterialTheme.typography.titleMedium)
                        PolicyBadgesRow(
                            earnEnabled = policy?.earnScreenTimeEnabled == true,
                            pushUpLockEnabled = policy?.pushUpLockEnabled == true,
                            isEnabled = policy?.isEnabled == true
                        )
                        if (policy?.isEnabled == true && policy.pushUpLockEnabled) {
                            Text(
                                text = "${policy.requiredPushUps} reps • ${
                                    if (policy.unlockDurationMinutes == 0) "Manual" else "${policy.unlockDurationMinutes}m"
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = policy?.isEnabled == true &&
                            (policy.earnScreenTimeEnabled || policy.pushUpLockEnabled),
                        onCheckedChange = { enabled ->
                            if (policy == null) {
                                if (enabled) {
                                    onSavePolicy(
                                        AppPolicyEntity(
                                            packageName = app.packageName,
                                            appName = app.appName,
                                            isEnabled = true,
                                            policyType = AppPolicyType.EARN_SCREEN_TIME,
                                            earnScreenTimeEnabled = true,
                                            pushUpLockEnabled = false,
                                            requiredPushUps = settings.defaultLockPushUps,
                                            unlockDurationMinutes = settings.defaultUnlockDurationMinutes
                                        )
                                    )
                                }
                            } else {
                                val hasAnyMode = policy.earnScreenTimeEnabled || policy.pushUpLockEnabled
                                onSavePolicy(
                                    policy.copy(
                                        isEnabled = enabled,
                                        earnScreenTimeEnabled = if (enabled && !hasAnyMode) true else policy.earnScreenTimeEnabled,
                                        isManuallyLocked = if (enabled && policy.pushUpLockEnabled) {
                                            policy.isManuallyLocked
                                        } else {
                                            false
                                        }
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    editingApp?.let { app ->
        val existing = policyMap[app.packageName]
        PolicyEditorBottomSheet(
            app = app,
            existingPolicy = existing,
            defaults = settings,
            onSave = { updated ->
                onSavePolicy(updated)
                editingApp = null
            },
            onRemove = {
                onRemovePolicy(app.packageName)
                editingApp = null
            },
            onDismiss = { editingApp = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PolicyEditorBottomSheet(
    app: InstalledAppInfo,
    existingPolicy: AppPolicyEntity?,
    defaults: UserSettings,
    onSave: (AppPolicyEntity) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var earnEnabled by remember {
        mutableStateOf(
            if (existingPolicy != null) existingPolicy.isEnabled && existingPolicy.earnScreenTimeEnabled else true
        )
    }
    var pushUpLockEnabled by remember {
        mutableStateOf(
            existingPolicy?.isEnabled == true && existingPolicy.pushUpLockEnabled
        )
    }
    var requiredPushUps by remember {
        mutableIntStateOf(existingPolicy?.requiredPushUps ?: defaults.defaultLockPushUps)
    }
    var unlockMinutes by remember {
        mutableIntStateOf(existingPolicy?.unlockDurationMinutes ?: defaults.defaultUnlockDurationMinutes)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconImage(app.packageName, app.appName, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.appName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mode A Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Earn Screen Time", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Requires screen-time credits while in foreground.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = earnEnabled, onCheckedChange = { earnEnabled = it })
                }
            }

            // Mode B Toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Push-up to Unlock", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Requires completing a push-up challenge when locked.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = pushUpLockEnabled, onCheckedChange = { pushUpLockEnabled = it })
                }
            }

            if (pushUpLockEnabled) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Required push-ups", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "$requiredPushUps reps",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Slider(
                        value = requiredPushUps.toFloat(),
                        onValueChange = { requiredPushUps = it.roundToInt().coerceIn(1, 50) },
                        valueRange = 1f..50f
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Unlock duration", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(5, 10, 15, 30, 60, 0).forEach { mins ->
                            FilterChip(
                                selected = unlockMinutes == mins,
                                onClick = { unlockMinutes = mins },
                                label = { Text(if (mins == 0) "Manual" else "${mins}m") }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingPolicy != null) {
                    OutlinedButton(
                        onClick = onRemove,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Remove")
                    }
                }
                Button(
                    onClick = {
                        val anyEnabled = earnEnabled || pushUpLockEnabled
                        onSave(
                            AppPolicyEntity(
                                packageName = app.packageName,
                                appName = app.appName,
                                isEnabled = anyEnabled,
                                policyType = if (pushUpLockEnabled) {
                                    AppPolicyType.PUSHUP_TO_UNLOCK
                                } else {
                                    AppPolicyType.EARN_SCREEN_TIME
                                },
                                earnScreenTimeEnabled = earnEnabled,
                                pushUpLockEnabled = pushUpLockEnabled,
                                requiredPushUps = requiredPushUps,
                                unlockDurationMinutes = unlockMinutes,
                                isManuallyLocked = if (pushUpLockEnabled) {
                                    existingPolicy?.isManuallyLocked ?: true
                                } else {
                                    false
                                }
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Policy")
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
