package com.willone.willdesign.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * Orbit/pan/zoom camera around a target point. Pure math, no Filament types, so it is unit-testable.
 * Angles in radians, distances in model units (metres for our content).
 */
class OrbitCamera {
    var targetX = 0.0; private set
    var targetY = 0.0; private set
    var targetZ = 0.0; private set
    var yaw = 0.0; private set
    var pitch = 0.0; private set
    var distance = 5.0; private set

    var minDistance = 0.3
    var maxDistance = 50.0
    val fovDegrees = 50.0

    private var home = Pose(0.0, 0.0, 0.0, 0.0, 0.0, 5.0)
    private var resetFrom: Pose? = null
    private var resetT = 0.0

    var autoRotate = false
    /** Radians per second while [autoRotate] is on. */
    var autoRotateSpeed = 20.0 * PI / 180.0

    private data class Pose(val tx: Double, val ty: Double, val tz: Double, val yaw: Double, val pitch: Double, val dist: Double)

    /** Frames an axis-aligned bounding box (center + half extents) in a 3/4 view and stores it as "home". */
    fun frame(cx: Double, cy: Double, cz: Double, hx: Double, hy: Double, hz: Double) {
        val radius = max(0.1, kotlin.math.sqrt(hx * hx + hy * hy + hz * hz))
        val fit = radius / tan(fovDegrees * PI / 360.0)
        minDistance = radius * 0.05
        maxDistance = fit * 4.0
        home = Pose(cx, cy, cz, yaw = -PI / 5.0, pitch = -PI / 7.0, dist = fit * 0.72)
        apply(home)
        resetFrom = null
    }

    fun orbit(dxPixels: Float, dyPixels: Float, viewportHeight: Int) {
        cancelReset()
        val k = PI / max(1, viewportHeight) // full-height drag = 180°
        yaw -= dxPixels * k
        pitch = (pitch - dyPixels * k).coerceIn(-PI / 2 + 0.05, PI / 2 - 0.05)
    }

    /** Moves the target in the camera plane so the content follows the fingers. */
    fun pan(dxPixels: Float, dyPixels: Float, viewportHeight: Int) {
        cancelReset()
        val worldPerPixel = 2.0 * distance * tan(fovDegrees * PI / 360.0) / max(1, viewportHeight)
        val (rx, ry, rz) = right()
        val (ux, uy, uz) = up()
        val mx = -dxPixels * worldPerPixel
        val my = dyPixels * worldPerPixel
        targetX += rx * mx + ux * my
        targetY += ry * mx + uy * my
        targetZ += rz * mx + uz * my
    }

    /** scale > 1 zooms in (fingers spreading). */
    fun zoom(scale: Float) {
        cancelReset()
        if (scale <= 0f) return
        distance = (distance / scale).coerceIn(minDistance, maxDistance)
    }

    fun reset() {
        resetFrom = Pose(targetX, targetY, targetZ, yaw, pitch, distance)
        resetT = 0.0
        autoRotate = false
    }

    /** Advances animations; returns true while something is moving. */
    fun update(dtSeconds: Double): Boolean {
        val from = resetFrom
        if (from != null) {
            resetT = min(1.0, resetT + dtSeconds / RESET_SECONDS)
            val t = easeInOut(resetT)
            // Shortest path for yaw.
            var dyaw = (home.yaw - from.yaw) % (2 * PI)
            if (dyaw > PI) dyaw -= 2 * PI
            if (dyaw < -PI) dyaw += 2 * PI
            apply(
                Pose(
                    lerp(from.tx, home.tx, t), lerp(from.ty, home.ty, t), lerp(from.tz, home.tz, t),
                    from.yaw + dyaw * t, lerp(from.pitch, home.pitch, t), lerp(from.dist, home.dist, t),
                ),
            )
            if (resetT >= 1.0) resetFrom = null
            return true
        }
        if (autoRotate) {
            yaw += autoRotateSpeed * dtSeconds
            return true
        }
        return false
    }

    /** Eye position in world space. */
    fun eye(): DoubleArray {
        val cp = cos(pitch)
        return doubleArrayOf(
            targetX + distance * cp * sin(yaw),
            targetY - distance * sin(pitch),
            targetZ + distance * cp * cos(yaw),
        )
    }

    private fun forward(): Triple<Double, Double, Double> {
        val e = eye()
        val fx = targetX - e[0]; val fy = targetY - e[1]; val fz = targetZ - e[2]
        val l = kotlin.math.sqrt(fx * fx + fy * fy + fz * fz)
        return Triple(fx / l, fy / l, fz / l)
    }

    private fun right(): Triple<Double, Double, Double> {
        val (fx, _, fz) = forward()
        // right = forward × worldUp(0,1,0) = (-fz, 0, fx)
        val l = kotlin.math.sqrt(fx * fx + fz * fz).coerceAtLeast(1e-9)
        return Triple(-fz / l, 0.0, fx / l)
    }

    private fun up(): Triple<Double, Double, Double> {
        val (fx, fy, fz) = forward()
        val (rx, ry, rz) = right()
        // up = right × forward
        return Triple(ry * fz - rz * fy, rz * fx - rx * fz, rx * fy - ry * fx)
    }

    private fun apply(p: Pose) {
        targetX = p.tx; targetY = p.ty; targetZ = p.tz
        yaw = p.yaw; pitch = p.pitch; distance = p.dist
    }

    private fun cancelReset() { resetFrom = null; autoRotate = false }

    private companion object {
        const val RESET_SECONDS = 0.6
        fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t
        fun easeInOut(t: Double) = if (t < 0.5) 4 * t * t * t else 1 - Math.pow(-2 * t + 2, 3.0) / 2
    }
}
