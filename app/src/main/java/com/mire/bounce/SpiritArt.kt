package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.sqrt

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

    // One reusable curve and two cached gradients, shared by every wind
    // strand. The local matrix points the fade down the actual wake.
    private val wind = SpiritWind()
    private val windPath = Path()
    private val windMatrix = Matrix()
    private val windMatrixValues = FloatArray(9)
    private val edgeAX = FloatArray(SpiritTrail.CAPACITY + 1)
    private val edgeAY = FloatArray(SpiritTrail.CAPACITY + 1)
    private val edgeBX = FloatArray(SpiritTrail.CAPACITY + 1)
    private val edgeBY = FloatArray(SpiritTrail.CAPACITY + 1)
    private val windBody = LinearGradient(0f, 0f, 1f, 0f,
        intArrayOf(0xDD299BFF.toInt(), 0xC035C7FF.toInt(), 0x792991FF, 0x002B83FF),
        floatArrayOf(0f, 0.32f, 0.76f, 1f), Shader.TileMode.CLAMP)
    private val windLight = LinearGradient(0f, 0f, 1f, 0f,
        intArrayOf(0xFFF0FFFF.toInt(), 0xF27BEFFF.toInt(), 0xBB3DDFFF.toInt(), 0x0069E9FF),
        floatArrayOf(0f, 0.28f, 0.75f, 1f), Shader.TileMode.CLAMP)

    /**
     * A full-diameter wind wake, animated by the ball's sampled world path.
     * The base has exactly the ball's radius on each side of its centerline;
     * the body narrows to a point and the highlights curl into fine streams.
     * No particle allocations, blur layers, or per-frame shader creation.
     */
    fun drawTrail(c: Canvas, trail: SpiritTrail, x: Float, y: Float,
                  ts: Float, camera: Float, radius: Float, low: Boolean) {
        if (!wind.prepare(trail, x, y)) return
        // Very slow movement creates a short wake hidden naturally behind the
        // circle. Smooth and Low share the same silhouette and actual diameter.
        val last = wind.count - 1
        val hx = x * ts - camera
        val hy = y * ts
        var dx = (wind.xs[last] - x) * ts
        var dy = (wind.ys[last] - y) * ts
        if (dx * dx + dy * dy < 1f) {
            dx = (wind.xs[1] - x) * ts
            dy = (wind.ys[1] - y) * ts
        }
        if (dx * dx + dy * dy < 0.0001f) return
        windMatrixValues[0] = dx
        windMatrixValues[1] = -dy
        windMatrixValues[2] = hx
        windMatrixValues[3] = dy
        windMatrixValues[4] = dx
        windMatrixValues[5] = hy
        windMatrixValues[6] = 0f
        windMatrixValues[7] = 0f
        windMatrixValues[8] = 1f
        windMatrix.setValues(windMatrixValues)
        windBody.setLocalMatrix(windMatrix)
        windLight.setLocalMatrix(windMatrix)

        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        val wakeFade = sqrt(wind.opacity)
        // Let background scenery show through the full-width wake. Reduce
        // the bright inner streams a little further to avoid a white core.
        paint.alpha = (255f * 0.72f * wakeFade).toInt()
        paint.shader = windBody
        // Outer silhouette still starts at exactly the ball diameter.
        ribbon(c, ts, camera, radius, 0f, 1f, 0f)
        paint.shader = windLight
        paint.alpha = (255f * 0.65f * wakeFade).toInt()
        ribbon(c, ts, camera, radius, 0.03f, 0.24f, -0.16f)
        if (!low) {
            // Two thinner, oppositely curved streamlines give the wake the
            // appearance of flowing wind rather than a solid comet tail.
            ribbon(c, ts, camera, radius, -0.62f, 0.12f, 0.22f)
            ribbon(c, ts, camera, radius, 0.60f, 0.11f, -0.25f)
        }
        paint.shader = null
        paint.alpha = 255
    }

    private fun ribbon(c: Canvas, ts: Float, camera: Float, radius: Float,
                       offset: Float, thickness: Float, bend: Float) {
        val count = wind.count
        for (i in 0 until count) {
            val u = wind.distance[i] / wind.length
            // Broad shoulder instead of a skinny line; smooth taper at tip.
            val width = radius * (1f - u * u).coerceAtLeast(0f)
            val shift = (offset + bend * 4f * u * (1f - u)) * width
            val half = thickness * width
            val cx = wind.xs[i] * ts - camera
            val cy = wind.ys[i] * ts
            val ax = wind.nx[i]
            val ay = wind.ny[i]
            edgeAX[i] = cx + ax * (shift + half)
            edgeAY[i] = cy + ay * (shift + half)
            edgeBX[i] = cx + ax * (shift - half)
            edgeBY[i] = cy + ay * (shift - half)
        }
        val last = count - 1
        windPath.rewind()
        // Each boundary is a continuous quadratic spline through the sampled
        // path, not a stack of circles or disconnected thick strokes.
        windPath.moveTo(edgeAX[0], edgeAY[0])
        for (i in 1 until last) {
            windPath.quadTo(edgeAX[i], edgeAY[i],
                (edgeAX[i] + edgeAX[i + 1]) * 0.5f, (edgeAY[i] + edgeAY[i + 1]) * 0.5f)
        }
        windPath.lineTo(edgeAX[last], edgeAY[last])
        for (i in last - 1 downTo 1) {
            windPath.quadTo(edgeBX[i], edgeBY[i],
                (edgeBX[i] + edgeBX[i - 1]) * 0.5f, (edgeBY[i] + edgeBY[i - 1]) * 0.5f)
        }
        windPath.lineTo(edgeBX[0], edgeBY[0])
        windPath.close()
        c.drawPath(windPath, paint)
    }
}
