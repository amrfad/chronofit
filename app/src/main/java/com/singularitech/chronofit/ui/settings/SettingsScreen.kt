package com.singularitech.chronofit.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.singularitech.chronofit.data.preferences.ThemeMode
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.ui.components.ChronoHairlineDivider
import com.singularitech.chronofit.ui.components.SectionMicroLabel
import com.singularitech.chronofit.ui.components.StatusPill
import com.singularitech.chronofit.util.PermissionStatus
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: UserSettings,
    permissionStatus: PermissionStatus,
    onSetMinutesPerPushUp: (Int) -> Unit,
    onSetDefaultLockPushUps: (Int) -> Unit,
    onSetDefaultUnlockDuration: (Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetEmergencyBypassEnabled: (Boolean) -> Unit,
    onSetEmergencyBypassMinutes: (Int) -> Unit,
    onOpenPermissions: () -> Unit,
    onDisableAllRestrictions: () -> Unit
) {
    var showDisableConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            ChronoHairlineDivider()
        }

        // Earn Screen Time Config
        item {
            SettingsBand(title = "EARN SCREEN TIME") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Minutes earned per push-up", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${settings.minutesPerPushUp} MIN",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.minutesPerPushUp.toFloat(),
                    onValueChange = { onSetMinutesPerPushUp(it.roundToInt().coerceIn(1, 30)) },
                    valueRange = 1f..15f
                )
            }
            ChronoHairlineDivider()
        }

        // Push-up to Unlock Defaults
        item {
            SettingsBand(title = "PUSH-UP TO UNLOCK DEFAULTS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Default push-up target", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${settings.defaultLockPushUps} REPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = settings.defaultLockPushUps.toFloat(),
                    onValueChange = { onSetDefaultLockPushUps(it.roundToInt().coerceIn(1, 50)) },
                    valueRange = 1f..50f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Default unlock duration", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (settings.defaultUnlockDurationMinutes == 0) "MANUAL" else "${settings.defaultUnlockDurationMinutes} MIN",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = settings.defaultUnlockDurationMinutes.toFloat(),
                    onValueChange = { onSetDefaultUnlockDuration(it.roundToInt().coerceIn(1, 60)) },
                    valueRange = 1f..60f
                )
            }
            ChronoHairlineDivider()
        }

        // Theme
        item {
            SettingsBand(title = "APPEARANCE") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = {
                                Text(
                                    text = when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }
            ChronoHairlineDivider()
        }

        // Permissions & Service Status
        item {
            SettingsBand(title = "PERMISSIONS & SERVICES") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Protection Status", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (permissionStatus.allGranted) {
                                "All permissions granted"
                            } else {
                                "Review camera, usage, accessibility, or overlay access"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = if (permissionStatus.coreProtectionReady) "Ready" else "Review",
                        isPositive = permissionStatus.coreProtectionReady,
                        onClick = onOpenPermissions
                    )
                }
                OutlinedButton(
                    onClick = onOpenPermissions,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Manage Permissions")
                }
            }
            ChronoHairlineDivider()
        }

        // Safety & Control
        item {
            SettingsBand(title = "SAFETY & CONTROL") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Emergency Override", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Allow a temporary ${settings.emergencyBypassMinutes}m bypass with a ${settings.emergencyBypassCooldownMinutes}m cooldown.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.emergencyBypassEnabled,
                        onCheckedChange = onSetEmergencyBypassEnabled
                    )
                }

                if (settings.emergencyBypassEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Bypass duration", style = MaterialTheme.typography.bodyMedium)
                        Text("${settings.emergencyBypassMinutes} MIN", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = settings.emergencyBypassMinutes.toFloat(),
                        onValueChange = { onSetEmergencyBypassMinutes(it.roundToInt().coerceIn(1, 15)) },
                        valueRange = 1f..15f
                    )
                }

                OutlinedButton(
                    onClick = { showDisableConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Disable All App Restrictions")
                }
            }
        }
    }

    if (showDisableConfirm) {
        AlertDialog(
            onDismissRequest = { showDisableConfirm = false },
            title = { Text("Disable all restrictions?") },
            text = { Text("This disables all Earn Screen Time and Push-up to Unlock rules. Your app list and credits are preserved.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDisableAllRestrictions()
                        showDisableConfirm = false
                    }
                ) {
                    Text("Disable All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisableConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsBand(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionMicroLabel(text = title)
        content()
    }
}
