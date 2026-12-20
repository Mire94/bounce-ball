package com.mire.bounce

/** Measures successfully posted frames over real elapsed monotonic time.
 * No per-frame allocations, no physics ticks, no estimate from target FPS. */
internal class FrameRateCounter {
    private var startNs = 0L
    private var frames = 0
    var label = "-- FPS"
        private set

    fun reset() {
        if (startNs == 0L) return
        startNs = 0L
        frames = 0
        label = "-- FPS"
    }

    fun recordPostedFrame(nowNs: Long) {
        if (startNs == 0L) {
            startNs = nowNs
            return
        }
        frames++
        val elapsed = nowNs - startNs
        if (elapsed >= 750_000_000L) {
            val fps = kotlin.math.round(frames * 1_000_000_000.0 / elapsed).toInt()
            label = "$fps FPS"
            frames = 0
            startNs = nowNs
        }
    }
}
