package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.LightingColorFilter
import android.graphics.Matrix
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Rect
import android.graphics.RectF

/** Static scene props behind the collision grid. Only the current world atlas
 * is decoded. Low graphics uses the same scenery at quarter pixel count. */
internal class LevelDecor(private val resources: Resources) {
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val ambientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }
    // Mild world-specific ambient colour; preserve original alpha and
    // emissive detail. A covered prop is darker, never see-through.
    private val outdoorGrades = intArrayOf(0xffe9f2d7.toInt(), 0xffe9f4f0.toInt(),
        0xffffe7cd.toInt(), 0xffdceaff.toInt(), 0xffe9e2d7.toInt(), 0xffc6d8f1.toInt())
        .map { LightingColorFilter(it, 0x00050403) }
    private val coveredGrades = intArrayOf(0xffa6b99b.toInt(), 0xffa6c0bc.toInt(),
        0xffbba18b.toInt(), 0xff9aafc8.toInt(), 0xffaca99f.toInt(), 0xff92afc7.toInt())
        .map { LightingColorFilter(it, 0x00030203) }
    private val contactShadow = RadialGradient(0f, 0f, 1f,
        intArrayOf(0x82091012.toInt(), 0x40091012, 0x00091012),
        floatArrayOf(0f,.58f,1f), Shader.TileMode.CLAMP)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = contactShadow }
    private val shadowMatrix = Matrix()
    private val src = Rect()
    private val dst = RectF()
    private var atlas: Bitmap? = null
    private var scene: Backdrop? = null
    private var sampled = false
    private var level = 0
    private var ground = CurvedTerrain("")

    fun prepare(backdrop: Backdrop, low: Boolean) {
        if (scene == backdrop && sampled == low) return
        scene = backdrop
        sampled = low
        atlas = null
        val id = when (backdrop) {
            Backdrop.FOREST -> R.drawable.props_forest
            Backdrop.ISLAND -> R.drawable.props_island
            Backdrop.VILLAGE -> R.drawable.props_village
            Backdrop.MOUNTAIN -> R.drawable.props_mountain
            Backdrop.CITY -> R.drawable.props_city
            Backdrop.ROOFTOP -> R.drawable.props_rooftop
        }
        atlas = try {
            BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = if (low) 2 else 1
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        } catch (_: RuntimeException) { null }
          catch (_: OutOfMemoryError) { null }
    }

    fun load(index: Int, terrain: CurvedTerrain) {
        level = index
        ground = terrain
    }

    fun clear() {
        atlas = null
        scene = null
    }

    fun draw(c: Canvas, ts: Float, cam: Float, width: Float, viewTop: Float, viewBottom: Float) {
        val art = atlas
        if (art != null) {
            val cell = art.width / 3
            val rowHeight = art.height / 3
            val world = chapterOf(level)
            bitmapPaint.alpha = 255
            for (prop in LEVEL_PROPS[level]) {
                val h = prop.height * ts
                val anchor = PROP_ANCHORS[chapterOf(level)][prop.cell]
                val scale = h / (anchor.bottom - anchor.top)
                val left = (anchor.anchor - anchor.left) * scale
                val right = (anchor.right - anchor.anchor) * scale
                val x = prop.x * ts - cam
                val y = prop.floor * ts
                if (x + right < 0f || x - left > width || y < viewTop || y - h > viewBottom) continue
                val fx = cell / 256f
                val fy = rowHeight / 192f
                val col = prop.cell % 3
                val row = prop.cell / 3
                src.set(col * cell + (anchor.left * fx).toInt(), row * rowHeight + (anchor.top * fy).toInt(),
                    col * cell + kotlin.math.ceil(anchor.right * fx).toInt(),
                    row * rowHeight + kotlin.math.ceil(anchor.bottom * fy).toInt())
                dst.set(x - left, y - h, x + right, y)
                // Anchor the contact shadow to the same real surface used by
                // physics. Terrain and deck art paint over the lower half.
                if (!sampled) {
                    val footX = (anchor.footLeft + anchor.footRight) * .5f
                    val center = prop.x + (footX-anchor.anchor)*scale/ts
                    val surface = if (prop.deck >= 0) prop.deck.toFloat() else ground.surface(center)
                    if (surface.isFinite()) {
                        val rx = maxOf(ts*.16f, (anchor.footRight-anchor.footLeft)*scale*.63f)
                        val ry = ts*.105f
                        val xx = center*ts-cam
                        val yy = surface*ts
                        shadowMatrix.setScale(rx,ry)
                        shadowMatrix.postTranslate(xx,yy)
                        contactShadow.setLocalMatrix(shadowMatrix)
                        c.drawRect(xx-rx,yy-ry,xx+rx,yy+ry,shadowPaint)
                    }
                }
                bitmapPaint.colorFilter = if (prop.covered != 0) coveredGrades[world] else outdoorGrades[world]
                c.drawBitmap(art, src, dst, bitmapPaint)
            }
            bitmapPaint.colorFilter = null
        }
    }

    /** Theme-specific background motes. A fixed budget, no allocated particles,
     * no collision and no effects in Low mode. They are behind solid terrain. */
    fun drawAtmosphere(c: Canvas, ts: Float, cam: Float, width: Float, viewTop: Float,
                       viewBottom: Float, time: Float) {
        if (sampled || scene == null) return
        val world = chapterOf(level)
        val count = if (world == 3) 12 else 8
        val viewHeight = viewBottom - viewTop
        val cycle = 12f
        for (i in 0 until count) {
            val phase = (time * (0.23f + (i % 3) * .035f) + i * 1.713f + level * .27f) % cycle
            val fade = kotlin.math.sin(phase / cycle * Math.PI.toFloat()).coerceAtLeast(0f)
            val f = ((i * .618034f + level * .137f) % 1f + 1f) % 1f
            val xBase = f * (width + ts * 2f) - ts
            val wind = if (world == 3 || world == 5) 1.5f else .45f
            val x = ((xBase + phase * ts * wind - cam * .13f) % (width + ts * 2f) + width + ts * 2f) % (width + ts * 2f) - ts
            val yBase = ((i * .373f + level * .17f) % 1f) * viewHeight
            val rising = if (world == 2 || world == 4) -.4f else .20f
            val y = viewTop + ((yBase + phase * ts * rising) % viewHeight + viewHeight) % viewHeight
            val color = when (world) {
                0 -> 0xffc2ec8a.toInt() // fireflies and drifting seeds
                1 -> 0xffc3f2ed.toInt() // sea mist
                2 -> 0xffffd19b.toInt() // warm chimney motes
                3 -> 0xffe0f6ff.toInt() // snow
                4 -> 0xffd7dbe0.toInt() // dispersed steam
                else -> 0xffa9d9ff.toInt() // wind streams
            }
            ambientPaint.color = color
            ambientPaint.alpha = ((if (world == 3) 122 else 76) * fade).toInt()
            if (world == 1 || world == 4 || world == 5) {
                ambientPaint.strokeWidth = ts * (if (world == 4) .065f else .038f)
                c.drawLine(x, y, x + ts * (if (world == 5) .7f else .40f), y - ts * .06f, ambientPaint)
            } else {
                c.drawCircle(x, y, ts * (if (world == 3) .038f else .028f), ambientPaint)
            }
        }
    }

    /** Subtle, collision-aligned rim highlight makes the active surfaces
     * readable without changing or obscuring the spike/saw art. */
    fun drawLandmark(c: Canvas, ts: Float, cam: Float, width: Float, viewTop: Float, viewBottom: Float) {
        val l = LANDMARKS[level].start * ts - cam
        if (l + 10f * ts < 0f || l > width) return
        markPaint.color = when (chapterOf(level)) {
            0 -> 0x9f9acf76.toInt()
            1 -> 0x9ff8db9a.toInt()
            2 -> 0x9ff6c47d.toInt()
            3 -> 0xb0a5e6ff.toInt()
            4 -> 0xafeac14e.toInt()
            else -> 0x9f9ed7ff.toInt()
        }
        val world = chapterOf(level)
        markPaint.strokeWidth = ts * (if (world == 3) .095f else .045f)
        val start = LANDMARKS[level].start
        for (i in CurveSamples.RATE until 9 * CurveSamples.RATE) {
            val wx = start + i * CurveSamples.STEP
            val x = wx * ts - cam
            val y0 = (ground.surface(wx) + .025f) * ts
            val y1 = (ground.surface(wx + CurveSamples.STEP) + .025f) * ts
            if (!y0.isFinite() || !y1.isFinite() || x+ts < 0f || x > width || minOf(y0,y1)>viewBottom || maxOf(y0,y1)<viewTop) continue
            c.drawLine(x, y0, x + ts * CurveSamples.STEP, y1, markPaint)
        }
    }
}
