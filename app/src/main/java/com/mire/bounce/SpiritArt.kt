package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/** One shared, resolution-independent circular blue spirit for game, menu and HUD. */
internal class SpiritArt(resources: Resources) {
    private val orb: Bitmap? = try {
        BitmapFactory.decodeResource(resources, R.drawable.spirit_ball,
            BitmapFactory.Options().apply { inScaled = false })
    } catch (_: OutOfMemoryError) {
        null
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dest = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fallback = RadialGradient(-0.22f, -0.30f, 1.25f,
        intArrayOf(0xFFDFFFFF.toInt(), 0xFF27CBFF.toInt(), 0xFF06368F.toInt()),
        floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP)

    fun draw(c: Canvas, x: Float, y: Float, r: Float, angleDegrees: Float = 0f) {
        val bitmap = orb
        if (bitmap != null) {
            dest.set(x - r, y - r, x + r, y + r)
            val rotate = angleDegrees != 0f
            if (rotate) {
                c.save()
                c.rotate(angleDegrees % 360f, x, y)
            }
            c.drawBitmap(bitmap, null, dest, bitmapPaint)
            if (rotate) c.restore()
        } else {
            c.save()
            c.translate(x, y)
            c.scale(r, r)
            paint.style = Paint.Style.FILL
            paint.shader = fallback
            c.drawCircle(0f, 0f, 1f, paint)
            paint.shader = null
            paint.color = 0xFF99F7FF.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.045f
            c.drawCircle(0f, 0f, 0.97f, paint)
            c.restore()
        }
    }

    /** A short tapered cyan wake. Two cheap round strokes per segment in
     * Smooth, one in Low. World-space history prevents camera-scroll streaks. */
    fun drawTrail(c: Canvas, trail: SpiritTrail, x: Float, y: Float,
                  ts: Float, camera: Float, radius: Float, low: Boolean) {
        var px = x
        var py = y
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val stride = if (low) 2 else 1
        var n = 0
        while (n < trail.count) {
            val i = trail.index(n)
            val tx = trail.xs[i]
            val ty = trail.ys[i]
            val dx = tx - x
            val dy = ty - y
            val strength = trail.strength(i)
            if (strength <= 0f || dx * dx + dy * dy > SpiritTrail.MAX_DISTANCE * SpiritTrail.MAX_DISTANCE) break
            if (!low) {
                paint.color = Color.argb((95f * strength).toInt(), 26, 174, 255)
                paint.strokeWidth = radius * (0.22f + strength * 0.70f)
                c.drawLine(px * ts - camera, py * ts, tx * ts - camera, ty * ts, paint)
            }
            paint.color = Color.argb((180f * strength).toInt(), 138, 240, 255)
            paint.strokeWidth = radius * (0.10f + strength * 0.42f)
            c.drawLine(px * ts - camera, py * ts, tx * ts - camera, ty * ts, paint)
            px = tx
            py = ty
            n += stride
        }
        paint.style = Paint.Style.FILL
    }
}
