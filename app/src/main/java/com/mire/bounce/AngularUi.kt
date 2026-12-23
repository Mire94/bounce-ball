package com.mire.bounce

import android.graphics.Path
import kotlin.math.min

/**
 * Shared Style B path primitives. Every visible vertex stays inside its
 * original rectangular hit target, including very short HUD labels.
 * Reuse the caller's Path to avoid allocating geometry on the render thread.
 */
internal object AngularUi {
    fun cut(p: Path, l: Float, t: Float, r: Float, b: Float, bevel: Float) {
        val d = bevel.coerceIn(0f, min(r - l, b - t).coerceAtLeast(0f) * .48f)
        p.rewind()
        p.moveTo(l, t)
        p.lineTo(r-d, t)
        p.lineTo(r, t+d)
        p.lineTo(r, b)
        p.lineTo(l+d, b)
        p.lineTo(l, b-d)
        p.close()
    }

    fun octagon(p: Path, l: Float, t: Float, r: Float, b: Float, bevel: Float) {
        val d = bevel.coerceIn(0f, min(r - l, b - t).coerceAtLeast(0f) * .48f)
        p.rewind()
        p.moveTo(l+d, t)
        p.lineTo(r-d, t)
        p.lineTo(r, t+d)
        p.lineTo(r, b-d)
        p.lineTo(r-d, b)
        p.lineTo(l+d, b)
        p.lineTo(l, b-d)
        p.lineTo(l, t+d)
        p.close()
    }

    /** The selected action is a slanted ribbon, not a rectangle. */
    fun sweep(p: Path, l: Float, t: Float, r: Float, b: Float) {
        val d = min((b-t) * .70f, (r-l) * .24f).coerceAtLeast(0f)
        p.rewind()
        p.moveTo(l+d, t)
        p.lineTo(r, t)
        p.lineTo(r-d, b)
        p.lineTo(l, b)
        p.close()
    }

    /** Open, disconnected left slash and lower-right rail. No closed box. */
    fun rail(p: Path, l: Float, t: Float, r: Float, b: Float) {
        val h = b-t
        val w = r-l
        val d = min(h * .36f, w * .15f).coerceAtLeast(0f)
        p.rewind()
        p.moveTo(l, b-h*.10f)
        p.lineTo(l+d, t+h*.10f)
        p.moveTo(l+d*.50f, b-h*.06f)
        p.lineTo(r-d*.72f, b-h*.06f)
        p.lineTo(r, b-h*.06f-d*.70f)
    }
}
