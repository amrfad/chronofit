package com.singularitech.chronofit.ui.camera

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.singularitech.chronofit.domain.exercise.LandmarkPoint
import com.singularitech.chronofit.domain.exercise.PoseFrame
import java.util.concurrent.atomic.AtomicBoolean

class PoseAnalyzer(
    context: Context,
    private val onPoseFrame: (PoseFrame, List<LandmarkPoint>) -> Unit,
    private val onError: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private var poseLandmarker: PoseLandmarker? = null
    @Volatile
    private var isClosed = false
    @Volatile
    private var currentRotationDegrees = 0
    private val isInferenceInFlight = AtomicBoolean(false)
    private var lastFrameTimestampMs = 0L

    private var reusableBitmap: Bitmap? = null
    private var lastRotationDegrees = -1
    private var cachedImageProcessingOptions: ImageProcessingOptions? = null

    init {
        poseLandmarker = createLandmarker(context, Delegate.GPU)
            ?: createLandmarker(context, Delegate.CPU)
        if (poseLandmarker == null) {
            onError("Could not initialize pose detector.")
        }
    }

    private fun createLandmarker(context: Context, delegate: Delegate): PoseLandmarker? {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("pose_landmarker_lite.task")
                .setDelegate(delegate)
                .build()

            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumPoses(1)
                .setMinPoseDetectionConfidence(0.5f)
                .setMinPosePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setResultListener { result: PoseLandmarkerResult, _ ->
                    isInferenceInFlight.set(false)
                    if (isClosed) return@setResultListener
                    val rot = currentRotationDegrees
                    val landmarks = result.landmarks().firstOrNull()?.map { lm ->
                        val (rx, ry) = rotateNormalizedPoint(lm.x(), lm.y(), rot)
                        LandmarkPoint(
                            x = rx,
                            y = ry,
                            visibility = lm.visibility().orElse(1.0f)
                        )
                    } ?: emptyList()

                    val ts = System.currentTimeMillis()
                    onPoseFrame(PoseFrame(landmarks = landmarks, timestampMs = ts), landmarks)
                }
                .setErrorListener { error ->
                    isInferenceInFlight.set(false)
                    Log.e(TAG, "MediaPipe error", error)
                }
                .build()

            PoseLandmarker.createFromOptions(context, options)
        } catch (e: Exception) {
            Log.w(TAG, "PoseLandmarker init failed with delegate $delegate", e)
            null
        }
    }

    override fun analyze(imageProxy: ImageProxy) {
        if (isClosed || poseLandmarker == null) {
            imageProxy.close()
            return
        }

        // Drop incoming frame immediately if previous inference is still running
        if (!isInferenceInFlight.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        try {
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            currentRotationDegrees = rotationDegrees
            val bitmap = extractReusableRgbaBitmap(imageProxy)
            imageProxy.close()

            val processingOptions = if (rotationDegrees != lastRotationDegrees || cachedImageProcessingOptions == null) {
                lastRotationDegrees = rotationDegrees
                ImageProcessingOptions.builder()
                    .setRotationDegrees(rotationDegrees)
                    .build()
                    .also { cachedImageProcessingOptions = it }
            } else {
                cachedImageProcessingOptions!!
            }

            val nowMs = System.currentTimeMillis()
            val monotonicTs = if (nowMs <= lastFrameTimestampMs) lastFrameTimestampMs + 1L else nowMs
            lastFrameTimestampMs = monotonicTs

            val mpImage = BitmapImageBuilder(bitmap).build()
            poseLandmarker?.detectAsync(mpImage, processingOptions, monotonicTs)
        } catch (e: Exception) {
            isInferenceInFlight.set(false)
            Log.e(TAG, "Frame analysis failed", e)
            runCatching { imageProxy.close() }
        }
    }

    private fun extractReusableRgbaBitmap(imageProxy: ImageProxy): Bitmap {
        val width = imageProxy.width
        val height = imageProxy.height
        val plane = imageProxy.planes.firstOrNull()
        val rowStride = plane?.rowStride ?: 0

        if (plane != null && rowStride == width * 4) {
            val target = reusableBitmap?.takeIf {
                !it.isRecycled && it.width == width && it.height == height
            } ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                reusableBitmap?.recycle()
                reusableBitmap = it
            }
            val buffer = plane.buffer
            buffer.rewind()
            target.copyPixelsFromBuffer(buffer)
            return target
        }

        return imageProxy.toBitmap()
    }

    fun close() {
        isClosed = true
        isInferenceInFlight.set(false)
        runCatching { poseLandmarker?.close() }
        poseLandmarker = null
        reusableBitmap?.recycle()
        reusableBitmap = null
    }

    companion object {
        private const val TAG = "PoseAnalyzer"

        fun rotateNormalizedPoint(x: Float, y: Float, rotationDegrees: Int): Pair<Float, Float> {
            return when (((rotationDegrees % 360) + 360) % 360) {
                90 -> (1f - y) to x
                180 -> (1f - x) to (1f - y)
                270 -> y to (1f - x)
                else -> x to y
            }
        }
    }
}
