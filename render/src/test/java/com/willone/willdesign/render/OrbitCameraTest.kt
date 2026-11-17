package com.willone.willdesign.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sqrt

class OrbitCameraTest {
    private fun framed() = OrbitCamera().apply { frame(0.0, 1.5, 0.0, 3.0, 1.5, 2.5) }

    @Test fun `frame puts the eye outside the bounding box`() {
        val cam = framed()
        val e = cam.eye()
        val dist = sqrt(e[0] * e[0] + (e[1] - 1.5) * (e[1] - 1.5) + e[2] * e[2])
        assertEquals(cam.distance, dist, 1e-6)
        assertTrue("eye should be outside a 3 m half-extent room", dist > 3.0)
    }

    @Test fun `pinch zoom is clamped to min and max distance`() {
        val cam = framed()
        repeat(100) { cam.zoom(1.5f) }
        assertEquals(cam.minDistance, cam.distance, 1e-9)
        repeat(100) { cam.zoom(0.5f) }
        assertEquals(cam.maxDistance, cam.distance, 1e-9)
    }

    @Test fun `pitch never flips over the poles`() {
        val cam = framed()
        cam.orbit(0f, 100_000f, 1000)
        assertTrue(cam.pitch >= -PI / 2)
        cam.orbit(0f, -100_000f, 1000)
        assertTrue(cam.pitch <= PI / 2)
    }

    @Test fun `pan moves the target in the camera plane only`() {
        val cam = framed()
        val before = doubleArrayOf(cam.targetX, cam.targetY, cam.targetZ)
        val eye = cam.eye()
        cam.pan(120f, -80f, 1000)
        val d = doubleArrayOf(cam.targetX - before[0], cam.targetY - before[1], cam.targetZ - before[2])
        val f = doubleArrayOf(before[0] - eye[0], before[1] - eye[1], before[2] - eye[2])
        val dot = d[0] * f[0] + d[1] * f[1] + d[2] * f[2]
        assertEquals("pan must not move along the view direction", 0.0, dot, 1e-6)
        assertTrue(sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]) > 0)
    }

    @Test fun `reset animates back to home and then stops`() {
        val cam = framed()
        val homeYaw = cam.yaw
        val homeDist = cam.distance
        cam.orbit(300f, 50f, 1000)
        cam.zoom(2f)
        cam.reset()
        var t = 0.0
        while (cam.update(1.0 / 60) && t < 5) t += 1.0 / 60
        assertEquals(homeYaw, cam.yaw, 1e-6)
        assertEquals(homeDist, cam.distance, 1e-6)
        assertFalse(cam.update(1.0 / 60))
    }

    @Test fun `auto rotate advances yaw and any gesture stops it`() {
        val cam = framed()
        cam.autoRotate = true
        val y0 = cam.yaw
        cam.update(1.0)
        assertEquals(y0 + cam.autoRotateSpeed, cam.yaw, 1e-9)
        cam.zoom(1.1f)
        assertFalse(cam.autoRotate)
    }
}
