package com.mire.bounce

/** A bounded history of actual world positions, sampled at 30 Hz from the
 *  existing 120 Hz simulation. No particle objects, timers or frame allocation. */
internal class SpiritTrail {
    companion object {
        const val CAPACITY = 6
        const val SAMPLE_STEPS = 4
        const val MAX_AGE = CAPACITY * SAMPLE_STEPS
        const val MAX_DISTANCE = 1.5f // world tiles, even at terminal fall speed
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
        if (d2 >= 0.000225f) {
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
