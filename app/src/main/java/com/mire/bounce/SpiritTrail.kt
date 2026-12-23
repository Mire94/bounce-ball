package com.mire.bounce

import kotlin.math.sqrt

/** A bounded history of actual world positions, sampled at 40 Hz from the
 *  existing 120 Hz simulation. No particle objects, timers or frame allocation. */
internal class SpiritTrail {
    companion object {
        const val CAPACITY = 12
        const val SAMPLE_STEPS = 3
        const val MAX_AGE = CAPACITY * SAMPLE_STEPS
        const val MAX_DISTANCE = 2.2f // maximum curved trail length in world tiles
    }

    val xs = FloatArray(CAPACITY)
    val ys = FloatArray(CAPACITY)
    private val steps = IntArray(CAPACITY)
    private var next = 0
    var count = 0
        private set
    private var tick = 0
    private var lastX = 0f
    private var lastY = 0f

    fun reset(x: Float, y: Float) {
        next = 0
        count = 0
        tick = 0
        lastX = x
        lastY = y
    }

    fun advance(x: Float, y: Float) {
        tick++
        if (tick % SAMPLE_STEPS != 0) return
        val dx = x - lastX
        val dy = y - lastY
        // Do not generate stationary particles. Large discontinuities cannot
        // leave a streak across the map (respawns also explicitly reset).
        val d2 = dx * dx + dy * dy
        if (d2 > MAX_DISTANCE * MAX_DISTANCE) {
            reset(x, y)
            return
        }
        if (d2 >= 0.0001f) {
            xs[next] = lastX
            ys[next] = lastY
            steps[next] = tick - SAMPLE_STEPS
            next = (next + 1) % CAPACITY
            count = minOf(count + 1, CAPACITY)
        }
        lastX = x
        lastY = y
    }

    /** Most recent first, to join the trail back to the current ball position. */
    fun index(ageIndex: Int): Int = (next - 1 - ageIndex + CAPACITY) % CAPACITY

    fun strength(index: Int): Float =
        (1f - (tick - steps[index]).toFloat() / MAX_AGE).coerceIn(0f, 1f)
}

/** Reusable curved centerline for the wind. Cull expired points, cap actual
 * arc length (not just distance to the ball), and stop at sharp reversals. */
internal class SpiritWind {
    val xs = FloatArray(SpiritTrail.CAPACITY + 1)
    val ys = FloatArray(SpiritTrail.CAPACITY + 1)
    val nx = FloatArray(SpiritTrail.CAPACITY + 1)
    val ny = FloatArray(SpiritTrail.CAPACITY + 1)
    val distance = FloatArray(SpiritTrail.CAPACITY + 1)
    var count = 0
        private set
    var length = 0f
        private set
    var opacity = 0f
        private set

    fun prepare(trail: SpiritTrail, x: Float, y: Float): Boolean {
        count = 1
        length = 0f
        opacity = 0f
        xs[0] = x
        ys[0] = y
        distance[0] = 0f
        var prevUx = 0f
        var prevUy = 0f
        for (n in 0 until trail.count) {
            val i = trail.index(n)
            val strength = trail.strength(i)
            if (strength <= 0f) break
            val dx = trail.xs[i] - xs[count - 1]
            val dy = trail.ys[i] - ys[count - 1]
            val d = sqrt(dx * dx + dy * dy)
            if (d < 0.008f) continue
            val ux = dx / d
            val uy = dy / d
            // When the player changes direction, avoid a folded wake jutting
            // out ahead of the ball. Gentle curves keep the real trajectory.
            if (count > 1 && ux * prevUx + uy * prevUy < -0.25f) break
            val remaining = SpiritTrail.MAX_DISTANCE - length
            if (remaining <= 0.001f) break
            val used = minOf(d, remaining)
            xs[count] = xs[count - 1] + ux * used
            ys[count] = ys[count - 1] + uy * used
            length += used
            distance[count] = length
            if (count == 1) opacity = strength
            count++
            prevUx = ux
            prevUy = uy
            if (used < d) break
        }
        if (count < 2 || length < 0.02f) return false

        // Normals follow the tangent at each sample; both wind edges stay
        // symmetric around the actual path, including jumps and slope rolls.
        for (i in 0 until count) {
            val a = maxOf(0, i - 1)
            val b = minOf(count - 1, i + 1)
            val dx = xs[b] - xs[a]
            val dy = ys[b] - ys[a]
            val d = sqrt(dx * dx + dy * dy)
            if (d > 0.0001f) {
                nx[i] = -dy / d
                ny[i] = dx / d
            } else {
                nx[i] = if (i > 0) nx[i - 1] else 0f
                ny[i] = if (i > 0) ny[i - 1] else 1f
            }
        }
        return true
    }
}
