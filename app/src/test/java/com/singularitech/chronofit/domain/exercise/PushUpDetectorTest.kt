package com.singularitech.chronofit.domain.exercise

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PushUpDetectorTest {

    private fun buildFrame(
        elbowAngleExtended: Boolean,
        useRightSideOnly: Boolean = false,
        wristAboveShoulder: Boolean = false,
        timestampMs: Long
    ): PoseFrame {
        val points = MutableList(33) { LandmarkPoint(0.5f, 0.5f, 0.0f) }

        val shoulder = LandmarkPoint(0.3f, 0.4f, 0.95f)
        val elbow = LandmarkPoint(0.3f, 0.55f, 0.95f)
        val wrist = if (wristAboveShoulder) {
            LandmarkPoint(0.3f, 0.1f, 0.95f)
        } else if (elbowAngleExtended) {
            // ~180 deg straight arm downward
            LandmarkPoint(0.3f, 0.75f, 0.95f)
        } else {
            // ~60-75 deg bent elbow
            LandmarkPoint(0.46f, 0.48f, 0.95f)
        }
        val hip = LandmarkPoint(0.55f, 0.42f, 0.95f)
        val knee = LandmarkPoint(0.8f, 0.44f, 0.95f)

        if (!useRightSideOnly) {
            points[11] = shoulder
            points[13] = elbow
            points[15] = wrist
            points[23] = hip
            points[25] = knee
        } else {
            points[12] = shoulder
            points[14] = elbow
            points[16] = wrist
            points[24] = hip
            points[26] = knee
        }

        return PoseFrame(landmarks = points, timestampMs = timestampMs)
    }

    @Test
    fun `completing full up-down-up cycle counts one rep`() {
        val detector = PushUpDetector(smoothingAlpha = 1.0f)
        var t = 1000L

        // Establish UP position (2+ frames)
        repeat(3) {
            detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t))
            t += 50L
        }

        // Go DOWN (2+ frames)
        repeat(3) {
            val state = detector.processFrame(buildFrame(elbowAngleExtended = false, timestampMs = t))
            t += 50L
            assertEquals(0, state.repCount)
        }

        // Return UP after minRepInterval
        t += 600L
        detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t))
        t += 50L
        val finalState = detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t))

        assertEquals(1, finalState.repCount)
        assertTrue(finalState.repJustCompleted)
        assertEquals(PushUpPhase.UP, finalState.phase)
    }

    @Test
    fun `shallow dip without reaching down threshold does not count`() {
        val detector = PushUpDetector(smoothingAlpha = 1.0f)
        var t = 1000L

        repeat(3) {
            detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t))
            t += 50L
        }

        // Shallow angle ~120 deg
        val shallowPoints = MutableList(33) { LandmarkPoint(0.5f, 0.5f, 0.0f) }
        shallowPoints[11] = LandmarkPoint(0.3f, 0.4f, 0.95f)
        shallowPoints[13] = LandmarkPoint(0.3f, 0.55f, 0.95f)
        shallowPoints[15] = LandmarkPoint(0.42f, 0.65f, 0.95f)
        shallowPoints[23] = LandmarkPoint(0.55f, 0.42f, 0.95f)
        shallowPoints[25] = LandmarkPoint(0.8f, 0.44f, 0.95f)

        repeat(4) {
            detector.processFrame(PoseFrame(shallowPoints, t))
            t += 100L
        }

        repeat(3) {
            val state = detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t))
            t += 100L
            assertEquals(0, state.repCount)
        }
    }

    @Test
    fun `right side landmarks work when left side is occluded`() {
        val detector = PushUpDetector(smoothingAlpha = 1.0f)
        var t = 1000L

        repeat(3) {
            detector.processFrame(buildFrame(elbowAngleExtended = true, useRightSideOnly = true, timestampMs = t))
            t += 50L
        }
        repeat(3) {
            detector.processFrame(buildFrame(elbowAngleExtended = false, useRightSideOnly = true, timestampMs = t))
            t += 50L
        }
        t += 600L
        detector.processFrame(buildFrame(elbowAngleExtended = true, useRightSideOnly = true, timestampMs = t))
        val finalState = detector.processFrame(buildFrame(elbowAngleExtended = true, useRightSideOnly = true, timestampMs = t + 50L))

        assertEquals(1, finalState.repCount)
    }

    @Test
    fun `brief landmark loss during DOWN phase preserves DOWN state`() {
        val detector = PushUpDetector(smoothingAlpha = 1.0f)
        var t = 1000L

        repeat(3) {
            detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t))
            t += 50L
        }
        repeat(3) {
            detector.processFrame(buildFrame(elbowAngleExtended = false, timestampMs = t))
            t += 50L
        }

        // 200ms drop (< 600ms grace)
        val missingState = detector.processFrame(PoseFrame(emptyList(), t + 200L))
        assertEquals(PushUpPhase.DOWN, missingState.phase)
        assertFalse(missingState.isPositionValid)

        // Recover and push up
        t += 700L
        detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t))
        val doneState = detector.processFrame(buildFrame(elbowAngleExtended = true, timestampMs = t + 50L))
        assertEquals(1, doneState.repCount)
    }

    @Test
    fun `wrists high above shoulders are rejected as invalid position`() {
        val detector = PushUpDetector(smoothingAlpha = 1.0f)
        val state = detector.processFrame(
            buildFrame(elbowAngleExtended = true, wristAboveShoulder = true, timestampMs = 1000L)
        )
        assertFalse(state.isPositionValid)
        assertEquals(0, state.repCount)
    }
}
