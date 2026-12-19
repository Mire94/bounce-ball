package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/** Scenery is independent of the terrain palette and never changes collisions. */
enum class Backdrop(val resourceId: Int) {
    FOREST(R.drawable.bg_forest),
    CITY(R.drawable.bg_city),
    MOUNTAIN(R.drawable.bg_mountain),
    ROOFTOP(R.drawable.bg_rooftop),
    VILLAGE(R.drawable.bg_village),
    ISLAND(R.drawable.bg_island)
}

/**
 * One opaque bitmap for the current scene, decoded only when scene/quality changes.
 * Assets are 764 x 336; normal mode uses at most ~1 MiB of decoded ARGB pixels,
 * and Low samples at half width/height (~251 KiB max). No animated background
 * particles, per-frame decoding, tiled seams or off-screen layers.
 *
 * Called on the render thread. Drop references rather than recycling bitmaps
 * which a hardware Canvas may still be using.
 */
internal class LevelScenery(private val resources: Resources) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private var bitmap: Bitmap? = null
    private var loaded: Backdrop? = null
    private var sampled = false

    fun prepare(scene: Backdrop, low: Boolean) {
        if (loaded == scene && sampled == low) return
        bitmap = null
        loaded = scene
        sampled = low
        bitmap = try {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = if (low) 2 else 1
                inPreferredConfig = if (low) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(resources, scene.resourceId, options)
        } catch (_: RuntimeException) {
            null // A missing/unreadable image falls back to the original simple scenery.
        } catch (_: OutOfMemoryError) {
            null // Keep the game playable even on a very memory-constrained device.
        }
    }

    fun clear() {
        bitmap = null
        loaded = null
    }

    /** Cover the screen without stretching, borders or repeats. Pan slowly with level progress. */
    fun draw(c: Canvas, w: Float, h: Float, cam: Float, camMax: Float, low: Boolean): Boolean {
        val art = bitmap ?: return false
        val zoomWidth = w * (if (low) 1f else 1.10f)
        val scale = max(zoomWidth / art.width, h / art.height)
        val bw = art.width * scale
        val bh = art.height * scale
        val extraX = max(0f, bw - w)
        val progress = if (camMax > 0f) (cam / camMax).coerceIn(0f, 1f) else 0.5f
        // Keep the center of the composition visible. Low mode stays still.
        val travel = if (low) 0f else min(extraX, w * 0.22f)
        val left = -extraX * 0.5f + (0.5f - progress) * travel
        val top = -max(0f, bh - h) * 0.42f
        dst.set(left, top, left + bw, top + bh)
        c.drawBitmap(art, null, dst, paint)
        return true
    }
}
