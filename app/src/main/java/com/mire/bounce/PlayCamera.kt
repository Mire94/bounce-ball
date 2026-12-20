package com.mire.bounce

/** Vertical dead zone above the largest touch control. No change to map
 * physics or ball scale; at spawn/respawn the camera is positioned immediately. */
internal object PlayCamera {
    fun offset(previous: Float, ballY: Float, radius: Float, tileSize: Float,
               controlsTop: Float, insetTop: Float, height: Float): Float {
        val bottom = (controlsTop - tileSize * 0.20f).coerceAtLeast(height * 0.34f)
        val top = minOf(bottom - tileSize * 2f, maxOf(insetTop + tileSize * 1.2f, height * 0.18f))
        val lower = maxOf(0f, (ballY + radius) * tileSize - bottom)
        val upper = maxOf(lower, (ballY - radius) * tileSize - top)
        // Follow only when crossing an edge of the safe zone: no bobbing as
        // the ball travels over little bumps or lands from an ordinary jump.
        return previous.coerceIn(lower, upper)
    }
}
