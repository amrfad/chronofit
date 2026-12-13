package com.singularitech.chronofit

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.data.preferences.UserSettings
import com.singularitech.chronofit.services.AppMonitoringService
import com.singularitech.chronofit.ui.exercise.ExerciseSessionArgs
import com.singularitech.chronofit.ui.navigation.ChronoFitNavHost
import com.singularitech.chronofit.ui.theme.ChronoFitTheme

class MainActivity : ComponentActivity() {

    private var pendingExerciseArgs by mutableStateOf<ExerciseSessionArgs?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingExerciseArgs = parseExerciseArgs(intent)

        val container = (application as ChronoFitApp).container
        if (container.permissionHelper.getStatus().coreProtectionReady) {
            AppMonitoringService.tryStart(this)
        }

        setContent {
            val settings by container.repository.settingsFlow.collectAsState(initial = UserSettings())
            ChronoFitTheme(themeMode = settings.themeMode) {
                ChronoFitNavHost(
                    container = container,
                    pendingExerciseArgs = pendingExerciseArgs,
                    onConsumedPendingExercise = { pendingExerciseArgs = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingExerciseArgs = parseExerciseArgs(intent)
    }

    private fun parseExerciseArgs(intent: Intent?): ExerciseSessionArgs? {
        if (intent?.getBooleanExtra(EXTRA_START_EXERCISE, false) != true) return null
        val mode = intent.getStringExtra(EXTRA_EXERCISE_MODE)
            ?.let { runCatching { AppPolicyType.valueOf(it) }.getOrNull() }
            ?: AppPolicyType.EARN_SCREEN_TIME
        val targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE)
        val targetAppName = intent.getStringExtra(EXTRA_TARGET_APP_NAME)
        val targetReps = intent.getIntExtra(EXTRA_TARGET_REPS, -1).takeIf { it > 0 }
        val unlockDuration = intent.getIntExtra(EXTRA_UNLOCK_DURATION_MINUTES, 10)
        return ExerciseSessionArgs(
            mode = mode,
            targetPackage = targetPackage,
            targetAppName = targetAppName,
            targetReps = targetReps,
            unlockDurationMinutes = unlockDuration
        )
    }

    companion object {
        private const val EXTRA_START_EXERCISE = "start_exercise"
        private const val EXTRA_EXERCISE_MODE = "exercise_mode"
        private const val EXTRA_TARGET_PACKAGE = "target_package"
        private const val EXTRA_TARGET_APP_NAME = "target_app_name"
        private const val EXTRA_TARGET_REPS = "target_reps"
        private const val EXTRA_UNLOCK_DURATION_MINUTES = "unlock_duration_minutes"

        fun createExerciseIntent(
            context: Context,
            mode: AppPolicyType,
            targetPackage: String?,
            targetAppName: String?,
            targetReps: Int?,
            unlockDurationMinutes: Int
        ): Intent {
            return Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_START_EXERCISE, true)
                putExtra(EXTRA_EXERCISE_MODE, mode.name)
                putExtra(EXTRA_TARGET_PACKAGE, targetPackage)
                putExtra(EXTRA_TARGET_APP_NAME, targetAppName)
                putExtra(EXTRA_TARGET_REPS, targetReps ?: -1)
                putExtra(EXTRA_UNLOCK_DURATION_MINUTES, unlockDurationMinutes)
            }
        }
    }
}
