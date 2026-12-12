package com.singularitech.chronofit.domain.exercise

import kotlin.math.abs
import kotlin.math.atan2

data class LandmarkPoint(
    val x: Float,
    val y: Float,
    val visibility: Float = 1.0f
)

data class PoseFrame(
    val landmarks: List<LandmarkPoint>,
    val timestampMs: Long
)

enum class PushUpPhase {
    WAITING_FOR_POSITION,
    UP,
    DOWN
}

data class PushUpState(
    val repCount: Int = 0,
    val phase: PushUpPhase = PushUpPhase.WAITING_FOR_POSITION,
    val elbowAngleDeg: Float? = null,
    val isPositionValid: Boolean = false,
    val feedback: String = "Position yourself in front of the camera",
    val repJustCompleted: Boolean = false
)

/**
 * Pure-Kotlin push-up state machine with:
 * - Automatic left/right side selection based on landmark visibility
 * - Orientation-agnostic posture validation (works regardless of left/right camera facing)
 * - Exponential moving average (EMA) angle smoothing
 * - Consecutive-frame debouncing and minimum rep duration
 * - Temporary landmark loss tolerance (up to 600ms)
 */
class PushUpDetector(
    private val downAngleThreshold: Float = 95f,
    private val upAngleThreshold: Float = 150f,
    private val minVisibility: Float = 0.45f,
    private val minConsecutiveFrames: Int = 2,
    private val minRepIntervalMs: Long = 500L,
    private val landmarkLossGraceMs: Long = 600L,
    private val smoothingAlpha: Float = 0.45f
) {
    private var repCount = 0
    private var phase = PushUpPhase.WAITING_FOR_POSITION
    private var smoothedAngle: Float? = null
    private var downFrameStreak = 0
    private var upFrameStreak = 0
    private var lastValidTimestampMs = 0L
    private var lastRepTimestampMs = 0L

    fun reset() {
        repCount = 0
        phase = PushUpPhase.WAITING_FOR_POSITION
        smoothedAngle = null
        downFrameStreak = 0
        upFrameStreak = 0
        lastValidTimestampMs = 0L
        lastRepTimestampMs = 0L
    }

    fun processFrame(frame: PoseFrame): PushUpState {
        val landmarks = frame.landmarks
        if (landmarks.size < 27) {
            return handleMissingPose(frame.timestampMs, "Step back so your upper body is visible")
        }

        val leftSide = SideLandmarks(
            shoulder = landmarks[11],
            elbow = landmarks[13],
            wrist = landmarks[15],
            hip = landmarks[23],
            knee = landmarks[25]
        )
        val rightSide = SideLandmarks(
            shoulder = landmarks[12],
            elbow = landmarks[14],
            wrist = landmarks[16],
            hip = landmarks[24],
            knee = landmarks[26]
        )

        val chosen = pickBestSide(leftSide, rightSide)
            ?: return handleMissingPose(frame.timestampMs, "Ensure shoulder, elbow, and wrist are visible")

        if (!isPostureValid(chosen)) {
            downFrameStreak = 0
            upFrameStreak = 0
            return PushUpState(
                repCount = repCount,
                phase = if (phase == PushUpPhase.DOWN) PushUpPhase.DOWN else PushUpPhase.WAITING_FOR_POSITION,
                elbowAngleDeg = smoothedAngle,
                isPositionValid = false,
                feedback = "Keep your body straight in push-up position",
                repJustCompleted = false
            )
        }

        lastValidTimestampMs = frame.timestampMs
        val rawAngle = calculateAngle(chosen.shoulder, chosen.elbow, chosen.wrist)
        val angle = smoothedAngle?.let { prev ->
            smoothingAlpha * rawAngle + (1f - smoothingAlpha) * prev
        } ?: rawAngle
        smoothedAngle = angle

        var repJustCompleted = false
        when (phase) {
            PushUpPhase.WAITING_FOR_POSITION -> {
                if (angle >= upAngleThreshold) {
                    upFrameStreak++
                    if (upFrameStreak >= minConsecutiveFrames) {
                        phase = PushUpPhase.UP
                        upFrameStreak = 0
                    }
                } else {
                    upFrameStreak = 0
                }
            }

            PushUpPhase.UP -> {
                upFrameStreak = 0
                if (angle <= downAngleThreshold) {
                    downFrameStreak++
                    if (downFrameStreak >= minConsecutiveFrames) {
                        phase = PushUpPhase.DOWN
                        downFrameStreak = 0
                    }
                } else {
                    downFrameStreak = 0
                }
            }

            PushUpPhase.DOWN -> {
                downFrameStreak = 0
                if (angle >= upAngleThreshold) {
                    upFrameStreak++
                    val elapsedSinceLastRep = frame.timestampMs - lastRepTimestampMs
                    if (upFrameStreak >= minConsecutiveFrames &&
                        (lastRepTimestampMs == 0L || elapsedSinceLastRep >= minRepIntervalMs)
                    ) {
                        phase = PushUpPhase.UP
                        upFrameStreak = 0
                        repCount++
                        lastRepTimestampMs = frame.timestampMs
                        repJustCompleted = true
                    }
                } else {
                    upFrameStreak = 0
                }
            }
        }

        val feedback = when {
            repJustCompleted -> "Rep $repCount counted!"
            phase == PushUpPhase.WAITING_FOR_POSITION -> "Extend arms to start position"
            phase == PushUpPhase.UP -> "Good form — lower your chest"
            phase == PushUpPhase.DOWN -> "Push back up to full extension"
            else -> ""
        }

        return PushUpState(
            repCount = repCount,
            phase = phase,
            elbowAngleDeg = angle,
            isPositionValid = true,
            feedback = feedback,
            repJustCompleted = repJustCompleted
        )
    }

    private fun handleMissingPose(timestampMs: Long, message: String): PushUpState {
        val withinGrace = lastValidTimestampMs > 0L && (timestampMs - lastValidTimestampMs) <= landmarkLossGraceMs
        if (!withinGrace && phase != PushUpPhase.DOWN) {
            phase = PushUpPhase.WAITING_FOR_POSITION
            smoothedAngle = null
        }
        downFrameStreak = 0
        upFrameStreak = 0
        return PushUpState(
            repCount = repCount,
            phase = phase,
            elbowAngleDeg = smoothedAngle,
            isPositionValid = false,
            feedback = message,
            repJustCompleted = false
        )
    }

    private fun pickBestSide(left: SideLandmarks, right: SideLandmarks): SideLandmarks? {
        val leftScore = left.armScore(minVisibility)
        val rightScore = right.armScore(minVisibility)
        return when {
            leftScore == null && rightScore == null -> null
            leftScore != null && rightScore == null -> left
            rightScore != null && leftScore == null -> right
            else -> if ((leftScore ?: 0f) >= (rightScore ?: 0f)) left else right
        }
    }

    private fun isPostureValid(side: SideLandmarks): Boolean {
        // If hip and knee are clearly visible, validate plank/body alignment (>= 130 deg)
        if (side.hip.visibility >= 0.4f && side.knee.visibility >= 0.4f) {
            val bodyAngle = calculateAngle(side.shoulder, side.hip, side.knee)
            if (bodyAngle < 130f) return false
        }
        // Ensure wrist is not far above the shoulder (which happens when standing with arms raised)
        val wristAboveShoulder = side.shoulder.y - side.wrist.y
        return wristAboveShoulder <= 0.18f
    }

    private data class SideLandmarks(
        val shoulder: LandmarkPoint,
        val elbow: LandmarkPoint,
        val wrist: LandmarkPoint,
        val hip: LandmarkPoint,
        val knee: LandmarkPoint
    ) {
        fun armScore(minVis: Float): Float? {
            if (shoulder.visibility < minVis || elbow.visibility < minVis || wrist.visibility < minVis) {
                return null
            }
            return (shoulder.visibility + elbow.visibility + wrist.visibility) / 3f
        }
    }

    companion object {
        fun calculateAngle(a: LandmarkPoint, b: LandmarkPoint, c: LandmarkPoint): Float {
            val radians = atan2(c.y - b.y, c.x - b.x) - atan2(a.y - b.y, a.x - b.x)
            var angle = abs(radians * 180f / Math.PI.toFloat())
            if (angle > 180f) {
                angle = 360f - angle
            }
            return angle
        }
    }
}
