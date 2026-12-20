package com.mire.bounce

/** Camera follows the ball at the visual center, not the edge of a dead zone.
 * Both the top of a hill and the bottom of a valley remain centered.
 * Outdoor scenery fills any small area above the world boundary. */
internal object PlayCamera {
    fun offset(ballY: Float, radius: Float, tileSize: Float,
               controlsTop: Float, insetTop: Float, height: Float): Float {
        val top = insetTop + tileSize * (1.40f + radius)
        val bottom = maxOf(top, controlsTop - tileSize * (radius + .16f))
        val target = (height * .50f).coerceIn(top, bottom)
        return ballY * tileSize - target
    }
}
