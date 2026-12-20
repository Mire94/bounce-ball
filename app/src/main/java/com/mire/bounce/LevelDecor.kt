package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface

/** Static scene props behind the collision grid. Only the current world atlas
 * is decoded. Low graphics uses the same scenery at quarter pixel count. */
internal class LevelDecor(private val resources: Resources) {
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        strokeCap = Paint.Cap.ROUND
    }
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
            bitmapPaint.alpha = if (sampled) 183 else 220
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
                val fy = art.height / 192f
                src.set(prop.cell * cell + (anchor.left * fx).toInt(), (anchor.top * fy).toInt(),
                    prop.cell * cell + kotlin.math.ceil(anchor.right * fx).toInt(),
                    kotlin.math.ceil(anchor.bottom * fy).toInt())
                dst.set(x - left, y - h, x + right, y)
                c.drawBitmap(art, src, dst, bitmapPaint)
            }
        }
        // A small in-world sign explains the new local movement rule before
        // the player enters it. No fullscreen popup or extra HUD elements.
        val landmark = LANDMARKS[level]
        val l = landmark.start * ts - cam
        if (l + 4f * ts < 0f || l > width) return
        val baseline = (landmark.floor - 2.8f) * ts
        if (baseline < viewTop || baseline > viewBottom) return
        val title = when (chapterOf(level)) {
            0 -> "Soft moss"
            1 -> if (level % 2 == 0) "Sea breeze >" else "< Sea breeze"
            2 -> "Grippy stone"
            3 -> "Slippery ice"
            4 -> "Moving belt >"
            else -> "Updraft"
        }
        markPaint.textSize = ts * .26f
        markPaint.color = 0xba14232b.toInt()
        val textWidth = markPaint.measureText(title)
        c.drawRoundRect(l + .12f * ts, baseline - .35f * ts,
            l + .45f * ts + textWidth, baseline + .12f * ts, ts * .09f, ts * .09f, markPaint)
        markPaint.color = 0xffe8f3f5.toInt()
        c.drawText(title, l + .28f * ts, baseline, markPaint)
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
