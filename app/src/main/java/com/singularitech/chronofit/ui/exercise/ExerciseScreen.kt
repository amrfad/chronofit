package com.singularitech.chronofit.ui.exercise

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.singularitech.chronofit.AppContainer
import com.singularitech.chronofit.data.local.AppPolicyType
import com.singularitech.chronofit.domain.credits.CreditCalculator
import com.singularitech.chronofit.domain.exercise.LandmarkPoint
import com.singularitech.chronofit.domain.exercise.PushUpDetector
import com.singularitech.chronofit.domain.exercise.PushUpPhase
import com.singularitech.chronofit.domain.exercise.PushUpState
import com.singularitech.chronofit.ui.camera.PoseAnalyzer
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

data class ExerciseSessionArgs(
    val mode: AppPolicyType,
    val targetPackage: String? = null,
    val targetAppName: String? = null,
    val targetReps: Int? = null,
    val unlockDurationMinutes: Int = 10
)

private val POSE_CONNECTIONS = listOf(
    11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16,
    11 to 23, 12 to 24, 23 to 24,
    23 to 25, 25 to 27, 24 to 26, 26 to 28
)

@Composable
fun ExerciseScreen(
    args: ExerciseSessionArgs,
    container: AppContainer,
    minutesPerPushUp: Int,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val startedAt = remember { System.currentTimeMillis() }
    val detector = remember { PushUpDetector() }
    var pushUpState by remember { mutableStateOf(PushUpState()) }
    val landmarksState = remember { mutableStateOf<List<LandmarkPoint>>(emptyList()) }
    var isCompleted by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var analyzerError by remember { mutableStateOf<String?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val poseAnalyzer = remember {
        PoseAnalyzer(
            context = context,
            onPoseFrame = { frame, lm ->
                if (!isCompleted) {
                    val nextState = detector.processFrame(frame)
                    val prev = pushUpState
                    val quantizedPrev = prev.elbowAngleDeg?.let { (it / 5f).toInt() }
                    val quantizedNext = nextState.elbowAngleDeg?.let { (it / 5f).toInt() }
                    if (nextState.repCount != prev.repCount ||
                        nextState.phase != prev.phase ||
                        nextState.isPositionValid != prev.isPositionValid ||
                        nextState.feedback != prev.feedback ||
                        quantizedNext != quantizedPrev
                    ) {
                        pushUpState = nextState
                    }
                    landmarksState.value = lm
                }
            },
            onError = { msg -> analyzerError = msg }
        )
    }

    // Handle completion when targetReps is reached in Push-up to Unlock mode
    LaunchedEffect(pushUpState.repCount) {
        val target = args.targetReps
        if (!isCompleted && target != null && pushUpState.repCount >= target) {
            isCompleted = true
            isSaving = true
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            poseAnalyzer.close()

            val pkg = args.targetPackage
            if (args.mode == AppPolicyType.PUSHUP_TO_UNLOCK && !pkg.isNullOrBlank()) {
                container.repository.completeUnlockSession(
                    packageName = pkg,
                    startedAt = startedAt,
                    completedReps = pushUpState.repCount,
                    targetReps = target,
                    unlockDurationMinutes = args.unlockDurationMinutes
                )
            }
            isSaving = false
        }
    }

    // Bind CameraX when permission is granted and not completed
    LaunchedEffect(hasCameraPermission, isCompleted) {
        if (!hasCameraPermission || isCompleted) return@LaunchedEffect
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                cameraProvider.unbindAll()

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(320, 240),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(analysisExecutor, poseAnalyzer)
                    }

                val cameraSelector = CameraSelector.Builder()
                    .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                    .build()

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )
            } catch (e: Exception) {
                Log.e("ExerciseScreen", "Camera binding failed", e)
                analyzerError = "Unable to open front camera."
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            poseAnalyzer.close()
            analysisExecutor.shutdown()
        }
    }

    fun finishOrCancel() {
        if (isCompleted) {
            onFinished()
            return
        }
        scope.launch {
            if (args.mode == AppPolicyType.EARN_SCREEN_TIME) {
                container.repository.completeEarnSession(
                    startedAt = startedAt,
                    completedReps = pushUpState.repCount,
                    associatedPackageName = args.targetPackage
                )
            } else {
                container.repository.logIncompleteSession(
                    mode = args.mode,
                    startedAt = startedAt,
                    completedReps = pushUpState.repCount,
                    targetReps = args.targetReps,
                    associatedPackageName = args.targetPackage
                )
            }
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            !hasCameraPermission -> {
                CameraPermissionFallback(
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenSettings = { container.permissionHelper.openAppDetailsSettings() },
                    onCancel = { finishOrCancel() }
                )
            }

            isCompleted -> {
                ExerciseCompletedView(
                    appName = args.targetAppName ?: "your app",
                    completedReps = pushUpState.repCount,
                    unlockDurationMinutes = args.unlockDurationMinutes,
                    isSaving = isSaving,
                    onOpenApp = {
                        val pkg = args.targetPackage
                        if (!pkg.isNullOrBlank()) {
                            container.installedAppsProvider.launchApp(pkg)
                        }
                        onFinished()
                    },
                    onBackToChronoFit = onFinished
                )
            }

            else -> {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                PoseSkeletonOverlay(
                    landmarksProvider = { landmarksState.value },
                    isPositionValid = pushUpState.isPositionValid,
                    modifier = Modifier.fillMaxSize()
                )

                // Top HUD
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .safeDrawingPadding()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitnessCenter,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (args.mode == AppPolicyType.PUSHUP_TO_UNLOCK) {
                                        "Unlock ${args.targetAppName ?: "App"}"
                                    } else {
                                        "Earn Screen Time"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = { finishOrCancel() },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel",
                                tint = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Giant Rep Counter Card
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val target = args.targetReps
                            if (target != null) {
                                Text(
                                    text = "${pushUpState.repCount} / $target",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "push-ups completed",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                LinearProgressIndicator(
                                    progress = { (pushUpState.repCount.toFloat() / target).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape),
                                    strokeCap = StrokeCap.Round
                                )
                            } else {
                                val earnedSeconds = CreditCalculator.secondsEarned(
                                    pushUpState.repCount,
                                    minutesPerPushUp
                                )
                                Text(
                                    text = "${pushUpState.repCount}",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "+${CreditCalculator.formatDuration(earnedSeconds)} earned",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Bottom Feedback & Finish Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .safeDrawingPadding()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val statusColor = when {
                        analyzerError != null -> MaterialTheme.colorScheme.error
                        !pushUpState.isPositionValid -> Color(0xFFFFB74D)
                        pushUpState.phase == PushUpPhase.DOWN -> Color(0xFF81C784)
                        else -> Color.White
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = analyzerError ?: pushUpState.feedback,
                                style = MaterialTheme.typography.titleMedium,
                                color = statusColor,
                                textAlign = TextAlign.Center
                            )
                            pushUpState.elbowAngleDeg?.let { angle ->
                                Text(
                                    text = "Elbow angle: ${angle.toInt()}°",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { finishOrCancel() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = if (args.mode == AppPolicyType.EARN_SCREEN_TIME) {
                            ButtonDefaults.buttonColors()
                        } else {
                            ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White
                            )
                        }
                    ) {
                        Text(
                            text = if (args.mode == AppPolicyType.EARN_SCREEN_TIME) {
                                "Finish & Save Credits"
                            } else {
                                "Cancel (Keep App Locked)"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PoseSkeletonOverlay(
    landmarksProvider: () -> List<LandmarkPoint>,
    isPositionValid: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = if (isPositionValid) Color(0xFF4ADE80) else Color(0xFFFBBF24)
    Canvas(modifier = modifier) {
        val landmarks = landmarksProvider()
        if (landmarks.size < 29) return@Canvas

        POSE_CONNECTIONS.forEach { (startIdx, endIdx) ->
            val start = landmarks[startIdx]
            val end = landmarks[endIdx]
            if (start.visibility >= 0.4f && end.visibility >= 0.4f) {
                // Mirror X for front camera preview
                val sx = (1f - start.x) * size.width
                val sy = start.y * size.height
                val ex = (1f - end.x) * size.width
                val ey = end.y * size.height
                drawLine(
                    color = lineColor,
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
        }

        landmarks.forEachIndexed { idx, lm ->
            if (idx in 11..28 && lm.visibility >= 0.4f) {
                drawCircle(
                    color = Color.White,
                    radius = 7f,
                    center = Offset((1f - lm.x) * size.width, lm.y * size.height)
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.VideocamOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Camera Permission Needed",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "ChronoFit uses the front camera locally on your device to count push-up repetitions. No video is recorded or uploaded.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onRequestPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Grant Camera Permission")
            }
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open App Settings")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Go Back")
            }
        }
    }
}

@Composable
private fun ExerciseCompletedView(
    appName: String,
    completedReps: Int,
    unlockDurationMinutes: Int,
    isSaving: Boolean,
    onOpenApp: () -> Unit,
    onBackToChronoFit: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "$appName Unlocked",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            val durationText = if (unlockDurationMinutes > 0) {
                "Access granted for $unlockDurationMinutes minutes after completing $completedReps push-ups."
            } else {
                "Access restored after completing $completedReps push-ups."
            }
            Text(
                text = durationText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = onOpenApp,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Open $appName")
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onBackToChronoFit,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Back to ChronoFit")
            }
        }
    }
}
