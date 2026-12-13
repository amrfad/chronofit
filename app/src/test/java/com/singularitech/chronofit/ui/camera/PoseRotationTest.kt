package com.singularitech.chronofit.ui.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class PoseRotationTest {

    @Test
    fun `rotateNormalizedPoint transforms sensor coordinates to upright portrait`() {
        val x = 0.2f
        val y = 0.3f

        val (x0, y0) = PoseAnalyzer.rotateNormalizedPoint(x, y, 0)
        assertEquals(0.2f, x0, 1e-5f)
        assertEquals(0.3f, y0, 1e-5f)

        val (x90, y90) = PoseAnalyzer.rotateNormalizedPoint(x, y, 90)
        assertEquals(0.7f, x90, 1e-5f)
        assertEquals(0.2f, y90, 1e-5f)

        val (x180, y180) = PoseAnalyzer.rotateNormalizedPoint(x, y, 180)
        assertEquals(0.8f, x180, 1e-5f)
        assertEquals(0.7f, y180, 1e-5f)

        val (x270, y270) = PoseAnalyzer.rotateNormalizedPoint(x, y, 270)
        assertEquals(0.3f, x270, 1e-5f)
        assertEquals(0.8f, y270, 1e-5f)
    }
}
