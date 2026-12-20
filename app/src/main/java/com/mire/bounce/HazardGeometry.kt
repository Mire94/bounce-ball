package com.mire.bounce

/** Shared dimensions of the artwork and forgiving round hazard contacts. */
internal object HazardGeometry {
    const val SPIKE_FIRST = 0.10f
    const val SPIKE_WIDTH = 0.80f / 3f
    const val SPIKE_BASE = 0.86f
    const val SPIKE_TIP = 0.28f
    const val SAW_X = 0.50f
    const val SAW_Y = 0.55f
    const val SAW_ART_RADIUS = 0.37f
    const val SAW_HIT_RADIUS = 0.32f
    private const val BALL_FORGIVENESS = 0.86f

    private fun distanceSquaredToSegment(x: Float, y: Float, ax: Float, ay: Float,
                                         bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val u = (((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
        val ox = x - (ax + u * dx)
        val oy = y - (ay + u * dy)
        return ox * ox + oy * oy
    }

    /** Actual three steel teeth, not a square around the ball or one wide box.
     * A slightly smaller circle and tiny inset at the tips/base forgive grazes. */
    fun hitsSpikes(localX: Float, localY: Float, ballRadius: Float, down: Boolean): Boolean {
        val y = if (down) 1f - localY else localY
        val radius = ballRadius * BALL_FORGIVENESS
        val rr = radius * radius
        val tip = SPIKE_TIP + 0.035f
        val base = SPIKE_BASE - 0.012f
        if (y + radius < tip || y - radius > base) return false
        for (i in 0..2) {
            val left = SPIKE_FIRST + i * SPIKE_WIDTH + 0.018f
            val right = SPIKE_FIRST + (i + 1) * SPIKE_WIDTH - 0.018f
            val mid = (left + right) * 0.5f
            if (localX + radius < left || localX - radius > right) continue
            if (y in tip..base) {
                val half = (right - left) * 0.5f * (y - tip) / (base - tip)
                if (localX >= mid - half && localX <= mid + half) return true
            }
            if (distanceSquaredToSegment(localX, y, left, base, mid, tip) < rr ||
                distanceSquaredToSegment(localX, y, mid, tip, right, base) < rr ||
                distanceSquaredToSegment(localX, y, right, base, left, base) < rr) return true
        }
        return false
    }

    /** Decorative tooth tips and the ball's outer glow can graze safely. */
    fun hitsSaw(localX: Float, localY: Float, ballRadius: Float): Boolean {
        val dx = localX - SAW_X
        val dy = localY - SAW_Y
        val radius = ballRadius * BALL_FORGIVENESS + SAW_HIT_RADIUS
        return dx * dx + dy * dy < radius * radius
    }
    /** Low, wide rubble/beam or suspended load. Collision follows the visible
     * rectangular core; the rounded ball's outer glow is not lethal. */
    fun hitsBarrier(localX: Float, localY: Float, ballRadius: Float, hanging: Boolean): Boolean {
        val dx = localX - localX.coerceIn(.08f, .92f)
        val dy = localY - localY.coerceIn(if (hanging) 0f else .65f, if (hanging) .84f else 1f)
        val radius = ballRadius * BALL_FORGIVENESS
        return dx * dx + dy * dy < radius * radius
    }
}
