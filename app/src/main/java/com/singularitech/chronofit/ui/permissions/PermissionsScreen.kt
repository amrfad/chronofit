package com.singularitech.chronofit.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.singularitech.chronofit.util.PermissionHelper
import com.singularitech.chronofit.util.PermissionStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(
    status: PermissionStatus,
    permissionHelper: PermissionHelper,
    onRefreshStatus: () -> Unit,
    onBack: () -> Unit
) {
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshStatus() }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshStatus() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Permissions Setup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "ChronoFit processes all camera frames locally on your device and never uploads personal or app usage data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                PermissionItemCard(
                    title = "Accessibility Service",
                    description = "Detects when a restricted app opens so ChronoFit can enforce your active locks or zero-credit blocks.",
                    granted = status.accessibilityEnabled,
                    actionLabel = "Enable in Accessibility",
                    onAction = { permissionHelper.openAccessibilitySettings() }
                )
            }

            item {
                PermissionItemCard(
                    title = "Display Over Other Apps",
                    description = "Allows ChronoFit to present the blocking screen when you open a locked application.",
                    granted = status.overlayGranted,
                    actionLabel = "Allow Overlay",
                    onAction = { permissionHelper.openOverlaySettings() }
                )
            }

            item {
                PermissionItemCard(
                    title = "Usage Access",
                    description = "Tracks foreground time for Earn Screen Time apps so credits are deducted accurately.",
                    granted = status.usageAccessGranted,
                    actionLabel = "Grant Usage Access",
                    onAction = { permissionHelper.openUsageAccessSettings() }
                )
            }

            item {
                PermissionItemCard(
                    title = "Camera",
                    description = "Used only during active push-up sessions to count repetitions with on-device pose detection.",
                    granted = status.cameraGranted,
                    actionLabel = "Grant Camera",
                    onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    PermissionItemCard(
                        title = "Notifications",
                        description = "Shows a low-priority persistent indicator while background monitoring is active.",
                        granted = status.notificationsGranted,
                        actionLabel = "Allow Notifications",
                        onAction = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.size(8.dp))
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun PermissionItemCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (granted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Granted",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!granted) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
