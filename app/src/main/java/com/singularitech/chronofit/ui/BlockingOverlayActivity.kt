package com.singularitech.chronofit.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.singularitech.chronofit.ChronoFitApp
import com.singularitech.chronofit.MainActivity
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.domain.credits.CreditCalculator
import com.singularitech.chronofit.ui.components.AppIconImage
import com.singularitech.chronofit.ui.theme.ChronoFitTheme
import kotlinx.coroutines.launch

class BlockingOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as ChronoFitApp).container
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val appName = intent.getStringExtra(EXTRA_APP_NAME)
            ?: appContainer.installedAppsProvider.getAppLabel(packageName)
        val mode = intent.getStringExtra(EXTRA_BLOCK_MODE)
            ?.let { runCatching { AppPolicyType.valueOf(it) }.getOrNull() }
            ?: AppPolicyType.PUSHUP_TO_UNLOCK
        val requiredPushUps = intent.getIntExtra(EXTRA_REQUIRED_PUSHUPS, 20)
        val unlockDurationMinutes = intent.getIntExtra(EXTRA_UNLOCK_DURATION_MINUTES, 10)

        setContent {
            val settings by appContainer.repository.settingsFlow.collectAsState(initial = UserSettings())
            val scope = rememberCoroutineScope()
            var cooldownRemainingSec by remember { mutableLongStateOf(0L) }

            LaunchedEffect(settings.lastEmergencyBypassAt) {
                cooldownRemainingSec = appContainer.repository.getRemainingBypassCooldownSeconds()
            }

            ChronoFitTheme(themeMode = settings.themeMode) {
                BlockingScreenContent(
                    packageName = packageName,
                    appName = appName,
                    mode = mode,
                    requiredPushUps = requiredPushUps,
                    emergencyBypassEnabled = settings.emergencyBypassEnabled,
                    emergencyBypassMinutes = settings.emergencyBypassMinutes,
                    cooldownRemainingSeconds = cooldownRemainingSec,
                    onStartExercise = {
                        val mainIntent = MainActivity.createExerciseIntent(
                            context = this,
                            mode = mode,
                            targetPackage = packageName,
                            targetAppName = appName,
                            targetReps = if (mode == AppPolicyType.PUSHUP_TO_UNLOCK) requiredPushUps else null,
                            unlockDurationMinutes = unlockDurationMinutes
                        )
                        startActivity(mainIntent)
                        finish()
                    },
                    onGoHome = {
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(homeIntent)
                        finish()
                    },
                    onEmergencyBypass = {
                        scope.launch {
                            val granted = appContainer.repository.tryEmergencyBypass(packageName)
                            if (granted) {
                                appContainer.installedAppsProvider.launchApp(packageName)
                                finish()
                            } else {
                                cooldownRemainingSec = appContainer.repository.getRemainingBypassCooldownSeconds()
                            }
                        }
                    }
                )
            }
        }
    }

    companion object {
        private const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_APP_NAME = "extra_app_name"
        private const val EXTRA_BLOCK_MODE = "extra_block_mode"
        private const val EXTRA_REQUIRED_PUSHUPS = "extra_required_pushups"
        private const val EXTRA_UNLOCK_DURATION_MINUTES = "extra_unlock_duration_minutes"

        fun createIntent(
            context: Context,
            packageName: String,
            appName: String,
            mode: AppPolicyType,
            requiredPushUps: Int = 20,
            unlockDurationMinutes: Int = 10
        ): Intent {
            return Intent(context, BlockingOverlayActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_APP_NAME, appName)
                putExtra(EXTRA_BLOCK_MODE, mode.name)
                putExtra(EXTRA_REQUIRED_PUSHUPS, requiredPushUps)
                putExtra(EXTRA_UNLOCK_DURATION_MINUTES, unlockDurationMinutes)
            }
        }
    }
}

@Composable
private fun BlockingScreenContent(
    packageName: String,
    appName: String,
    mode: AppPolicyType,
    requiredPushUps: Int,
    emergencyBypassEnabled: Boolean,
    emergencyBypassMinutes: Int,
    cooldownRemainingSeconds: Long,
    onStartExercise: () -> Unit,
    onGoHome: () -> Unit,
    onEmergencyBypass: () -> Unit
) {
    var showBypassConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "CHRONOFIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                AppIconImage(
                    packageName = packageName,
                    appName = appName,
                    size = 56.dp
                )

                Text(
                    text = if (mode == AppPolicyType.PUSHUP_TO_UNLOCK) "$requiredPushUps" else "00:00",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Text(
                    text = if (mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                        "Take a moment before you scroll."
                    } else {
                        "Not enough screen-time credits."
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                        "Complete $requiredPushUps push-ups to unlock $appName."
                    } else {
                        "Complete push-ups to earn more screen time for $appName."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                    Text(
                        text = "You activated this lock intentionally.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onStartExercise,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                            "Start $requiredPushUps Push-ups"
                        } else {
                            "Start Exercise"
                        }
                    )
                }

                OutlinedButton(
                    onClick = onGoHome,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("Return Home")
                }

                if (mode == AppPolicyType.PUSHUP_TO_UNLOCK && emergencyBypassEnabled) {
                    TextButton(
                        onClick = { showBypassConfirm = true },
                        enabled = cooldownRemainingSeconds <= 0L
                    ) {
                        Text(
                            text = if (cooldownRemainingSeconds > 0L) {
                                "Emergency override in ${CreditCalculator.formatDuration(cooldownRemainingSeconds)}"
                            } else {
                                "Emergency Override ($emergencyBypassMinutes min)"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showBypassConfirm) {
        AlertDialog(
            onDismissRequest = { showBypassConfirm = false },
            title = { Text("Use Emergency Override?") },
            text = {
                Text("This grants $emergencyBypassMinutes minutes of access to $appName without completing push-ups and starts a cooldown before it can be used again.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBypassConfirm = false
                        onEmergencyBypass()
                    }
                ) {
                    Text("Unlock Temporarily")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBypassConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
