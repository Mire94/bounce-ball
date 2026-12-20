package com.mire.bounce

import kotlin.math.max
import kotlin.math.min

/** One immutable layout for the visible HUD and the pause touch target.
 * All four main plaques share the same top, height and optical text line. */
internal data class HudLayout(val life: MenuBox, val level: MenuBox, val rings: MenuBox,
                              val pause: MenuBox, val fps: MenuBox, val unit: Float)

internal object HudGeometry {
    fun calculate(w: Float, h: Float, il: Float, it: Float, ir: Float, ib: Float): HudLayout {
        val safeL = il.coerceIn(0f,w*.2f)
        val safeR = w-ir.coerceIn(0f,w*.2f)
        val safeT = it.coerceIn(0f,h*.2f)
        val safeB = h-ib.coerceIn(0f,h*.2f)
        val m = min(max(h/12f*.18f,h*.02f),(safeR-safeL)*.035f)
        val left = safeL+m
        val right = safeR-m
        val top = safeT+m
        val span = right-left
        val u = min(min(h/12f,span/9.4f),(safeB-top)/3f).coerceAtLeast(.01f)
        val height = u*.86f
        val gap = u*.19f
        val pause = MenuBox(right-height,top,right,top+height)
        val ringW = u*2.24f
        val rings = MenuBox(pause.left-gap-ringW,top,pause.left-gap,top+height)
        val life = MenuBox(left,top,left+u*1.76f,top+height)
        // Keep the current level exactly on the usable screen's centerline,
        // rather than centered between asymmetric counters.
        val cx = (left+right)*.5f
        val half = min(u*1.48f,min(cx-life.right-gap,rings.left-gap-cx))
        val level = MenuBox(cx-half,top,cx+half,top+height)
        val fpsTop = life.bottom+u*.10f
        val fps = MenuBox(left,fpsTop,life.right,fpsTop+u*.36f)
        return HudLayout(life,level,rings,pause,fps,u)
    }
}
