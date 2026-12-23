package com.mire.bounce

/** Graphics policy only: never changes the fixed-step game simulation. */
internal class RenderPolicy(private val preferLow: Boolean) {
    companion object {
        const val FAST_FRAME_NS = 16_666_667L
        const val LOW_FRAME_NS = 33_333_333L
        private const val SAMPLE_FRAMES = 90
        private const val SLOW_NS = 21_000_000L
    }

    var mode = 0
        private set
    private var autoLow = preferLow
    private var samples = 0
    private var slowSamples = 0

    val lowGraphics: Boolean get() = mode == 2 || (mode == 0 && autoLow)

    fun setMode(value: Int) {
        mode = value.coerceIn(0, 2)
        autoLow = preferLow
        samples = 0
        slowSamples = 0
    }

    fun frameIntervalNs(playing: Boolean): Long =
        if (playing && !lowGraphics) FAST_FRAME_NS else LOW_FRAME_NS

    fun observeFrame(elapsedNs: Long) {
        if (mode != 0 || autoLow) return
        samples++
        if (elapsedNs > SLOW_NS) slowSamples++
        if (samples >= SAMPLE_FRAMES) {
            // Downgrade only for sustained load. Stay low until the mode is
            // changed or the app restarts to avoid oscillating quality/FPS.
            if (slowSamples >= SAMPLE_FRAMES / 2) autoLow = true
            samples = 0
            slowSamples = 0
        }
    }
}
