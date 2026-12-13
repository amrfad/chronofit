package com.singularitech.chronofit.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.singularitech.chronofit.ui.components.ChronoHairlineDivider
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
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
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Text(
                    text = "ChronoFit processes all camera frames locally on your device and never uploads personal or app usage data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ChronoHairlineDivider()
            }

            item {
                PermissionRow(
                    title = "Accessibility Service",
                    description = "Detects when a restricted app opens so ChronoFit can enforce your active locks or zero-credit blocks.",
                    granted = status.accessibilityEnabled,
                    actionLabel = "Enable in Accessibility",
                    onAction = { permissionHelper.openAccessibilitySettings() }
                )
                ChronoHairlineDivider()
            }

            item {
                PermissionRow(
                    title = "Display Over Other Apps",
                    description = "Allows ChronoFit to present the blocking popup when you open a locked application.",
                    granted = status.overlayGranted,
                    actionLabel = "Allow Overlay",
                    onAction = { permissionHelper.openOverlaySettings() }
                )
                ChronoHairlineDivider()
            }

            item {
                PermissionRow(
                    title = "Usage Access",
                    description = "Tracks foreground time for Earn Screen Time apps so credits are deducted accurately.",
                    granted = status.usageAccessGranted,
                    actionLabel = "Grant Usage Access",
                    onAction = { permissionHelper.openUsageAccessSettings() }
                )
                ChronoHairlineDivider()
            }

            item {
                PermissionRow(
                    title = "Camera",
                    description = "Used only during active push-up sessions to count repetitions with on-device pose detection.",
                    granted = status.cameraGranted,
                    actionLabel = "Grant Camera",
                    onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                )
                ChronoHairlineDivider()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    PermissionRow(
                        title = "Notifications",
                        description = "Shows a low-priority persistent indicator while background monitoring is active.",
                        granted = status.notificationsGranted,
                        actionLabel = "Allow Notifications",
                        onAction = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                    ChronoHairlineDivider()
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(50.dp)
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
