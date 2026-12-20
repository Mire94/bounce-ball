package com.mire.bounce

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal enum class MenuButtonKind { PLAY, LEVELS, SETTINGS, QUIT, BACK, OPTION, LEVEL, RESTART }

/** Original, lightweight illustrated menu. Its landscape is rasterized once per layout. */
internal class MenuArt(private val spiritArt: SpiritArt) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val heavy = Typeface.create("sans-serif-black", Typeface.BOLD)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val navy = Color.rgb(12, 27, 39)
    private val panel = Color.rgb(25, 48, 60)
    private val border = Color.rgb(54, 82, 93)
    private val ivory = Color.rgb(250, 242, 222)
    private val muted = Color.rgb(164, 191, 192)
    private val coral = Color.rgb(255, 119, 92)
    private val azure = Color.rgb(112, 223, 255)
    private val gold = Color.rgb(255, 206, 118)

    private var layout: MenuLayout? = null
    private var lw = -1f
    private var lh = -1f
    private var ll = -1f
    private var lt = -1f
    private var lr = -1f
    private var lb = -1f
    private var lc = -1
    private var heroBitmap: Bitmap? = null
    private var heroW = -1
    private var heroH = -1
    private var lastBest = -1
    private var scoreText = "0"
    private var lastUnlocked = -1
    private var lastTotal = -1
    private var unlockedText = ""
    private var sectionUnlockedText = ""

    fun frame(w: Float, h: Float, il: Float, it: Float, ir: Float, ib: Float, total: Int): MenuLayout {
        if (layout == null || w != lw || h != lh || il != ll || it != lt || ir != lr || ib != lb || total != lc) {
            lw = w; lh = h; ll = il; lt = it; lr = ir; lb = ib; lc = total
            layout = MenuGeometry.calculate(w, h, il, it, ir, ib, total)
        }
        return layout!!
    }

    private fun flat(color: Int) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun rounded(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        flat(color)
        c.drawRoundRect(l, t, r, b, radius, radius, paint)
    }

    private fun rim(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int, thickness: Float) {
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = thickness
        paint.color = color
        c.drawRoundRect(l, t, r, b, radius, radius, paint)
        paint.style = Paint.Style.FILL
    }

    private fun text(c: Canvas, value: String, x: Float, cy: Float, size: Float, width: Float,
                     color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) {
        flat(color)
        paint.typeface = if (bold) heavy else medium
        paint.textSize = max(1f, size)
        val tw = paint.measureText(value)
        if (tw > width && tw > 0f) paint.textSize *= width.coerceAtLeast(1f) / tw
        paint.textAlign = align
        c.drawText(value, x, cy - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun updateProgress(best: Int, unlocked: Int, total: Int) {
        if (best != lastBest) {
            lastBest = best
            scoreText = best.toString()
        }
        if (unlocked != lastUnlocked || total != lastTotal) {
            lastUnlocked = unlocked
            lastTotal = total
            unlockedText = "$unlocked / $total"
            sectionUnlockedText = "$unlockedText unlocked"
        }
    }

    fun drawHome(c: Canvas, frame: MenuLayout, best: Int, unlocked: Int, total: Int, time: Float, low: Boolean) {
        c.drawColor(navy)
        val t = frame.title
        // Oversized two-line title. No release number or filler copy.
        text(c, "BOUNCE", t.left, t.top + t.height * 0.27f, t.height * 0.52f, t.width, ivory, true)
        text(c, "BALL", t.left, t.top + t.height * 0.73f, t.height * 0.60f, t.width, azure, true)

        drawHero(c, frame.hero, time, low)

        updateProgress(best, unlocked, total)
        val p = frame.progress
        val pad = p.height * 0.16f
        val rad = p.height * 0.18f
        rounded(c, p.left, p.top, p.right, p.bottom, rad, panel)
        rim(c, p.left, p.top, p.right, p.bottom, rad, border, max(1f, p.height * 0.012f))
        flat(border)
        c.drawRect(p.cx, p.top + pad, p.cx + max(1f, p.height * 0.012f), p.bottom - pad, paint)
        val cellWidth = p.width * 0.5f - pad * 2f
        text(c, "BEST SCORE", p.left + pad, p.top + p.height * 0.24f, p.height * 0.17f, cellWidth, muted)
        text(c, scoreText, p.left + pad, p.top + p.height * 0.61f, p.height * 0.36f, cellWidth, ivory, true)
        text(c, "LEVELS UNLOCKED", p.cx + pad, p.top + p.height * 0.24f, p.height * 0.17f, cellWidth, muted)
        text(c, unlockedText, p.cx + pad, p.top + p.height * 0.52f, p.height * 0.30f, cellWidth, ivory, true)
        val barLeft = p.cx + pad
        val barRight = p.right - pad
        val barH = p.height * 0.06f
        val barY = p.bottom - pad - barH * 0.5f
        rounded(c, barLeft, barY, barRight, barY + barH, barH * 0.5f, border)
        val fill = (unlocked.toFloat() / max(1, total)).coerceIn(0f, 1f)
        if (fill > 0f) rounded(c, barLeft, barY, barLeft + (barRight - barLeft) * fill, barY + barH, barH * 0.5f, azure)
        val credit = frame.credit
        text(c, "Made by Mire", credit.left, credit.cy, credit.height * 0.48f, credit.width, muted)
    }

    fun drawSection(c: Canvas, frame: MenuLayout, title: String, unlocked: Int = -1, total: Int = 0) {
        c.drawColor(navy)
        val s = frame.safe
        val titleWidth = if (unlocked >= 0) s.width * 0.58f else s.width
        text(c, title, s.left, s.top + s.height * 0.066f, s.height * 0.105f, titleWidth, ivory, true)
        if (unlocked >= 0) {
            updateProgress(max(0, lastBest), unlocked, total)
            text(c, sectionUnlockedText, s.right, s.top + s.height * 0.075f,
                s.height * 0.038f, s.width * 0.37f, muted, align = Paint.Align.RIGHT)
        }
        flat(border)
        val y = s.top + s.height * 0.135f
        c.drawRect(s.left, y, s.right, y + max(1f, s.height * 0.004f), paint)
    }

    fun drawPause(c: Canvas, layout: PauseLayout, editing: Boolean, level: String) {
        val p = layout.panel
        val t = layout.title
        val radius = p.height * 0.065f
        val shade = Color.argb(240, 12, 27, 39)
        rounded(c, p.left, p.top + radius * 0.25f, p.right, p.bottom + radius * 0.25f,
            radius, Color.argb(100, 0, 0, 0))
        rounded(c, p.left, p.top, p.right, p.bottom, radius, shade)
        rim(c, p.left, p.top, p.right, p.bottom, radius, border, max(1f, p.height * 0.005f))
        text(c, if (editing) "Controls" else "Paused", t.left, t.top + t.height * 0.38f,
            t.height * 0.61f, t.width * 0.64f, ivory, true)
        text(c, if (editing) "Live preview below" else level, t.right, t.top + t.height * 0.45f,
            t.height * 0.26f, t.width * 0.36f, azure, align = Paint.Align.RIGHT)
        flat(border)
        c.drawRect(t.left, t.bottom, t.right, t.bottom + max(1f, p.height * 0.004f), paint)
    }

    fun drawButton(c: Canvas, b: RectF, label: String, kind: MenuButtonKind, enabled: Boolean, accent: Int) {
        val h = b.height()
        val w = b.width()
        val radius = h * 0.18f
        val primary = kind == MenuButtonKind.PLAY
        val quiet = kind == MenuButtonKind.QUIT || kind == MenuButtonKind.BACK
        val fill = when {
            primary -> azure
            !enabled -> Color.rgb(18, 34, 45)
            quiet -> navy
            else -> panel
        }
        val ink = if (primary) navy else if (enabled) ivory else Color.rgb(112, 139, 149)
        rounded(c, b.left, b.top, b.right, b.bottom, radius, fill)
        if (!primary) rim(c, b.left, b.top, b.right, b.bottom, radius, if (enabled) border else Color.rgb(38, 58, 67), max(1f, h * 0.022f))

        if (kind == MenuButtonKind.LEVEL) {
            if (enabled) {
                rounded(c, b.left + w * 0.18f, b.bottom - h * 0.16f, b.right - w * 0.18f,
                    b.bottom - h * 0.10f, h * 0.03f, accent)
            } else {
                // Lock pictogram conveys that a tile cannot be selected.
                val unit = h * 0.085f
                val x = b.centerX()
                val y = b.bottom - h * 0.19f
                rounded(c, x - unit, y - unit * 0.15f, x + unit, y + unit, unit * 0.16f, ink)
                paint.style = Paint.Style.STROKE
                paint.color = ink
                paint.strokeWidth = max(1f, unit * 0.26f)
                c.drawRoundRect(x - unit * 0.63f, y - unit * 0.85f, x + unit * 0.63f, y + unit * 0.15f, unit * 0.56f, unit * 0.56f, paint)
            }
            text(c, label, b.centerX(), b.top + h * 0.43f, h * 0.46f, w * 0.76f, ink, true, Paint.Align.CENTER)
            return
        }

        if (kind == MenuButtonKind.OPTION) {
            // Existing settings cycle on tap; a small chevron indicates an action.
            text(c, label, b.left + h * 0.23f, b.centerY(), h * 0.31f, w - h * 0.78f, ink, true)
            icon(c, MenuButtonKind.OPTION, b.right - h * 0.30f, b.centerY(), h * 0.12f, muted)
        } else {
            val iconX = b.left + h * 0.44f
            icon(c, kind, iconX, b.centerY(), h * 0.18f, ink)
            val textLeft = b.left + h * 0.81f
            val available = w - (textLeft - b.left) - h * 0.18f
            text(c, label, textLeft, b.centerY(), h * (if (primary) 0.40f else 0.32f),
                available, ink, true)
        }
    }

    private fun icon(c: Canvas, kind: MenuButtonKind, x: Float, y: Float, s: Float, color: Int) {
        flat(color)
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = max(1f, s * 0.19f)
        path.reset()
        when (kind) {
            MenuButtonKind.PLAY -> {
                path.moveTo(x - s * 0.56f, y - s)
                path.lineTo(x + s, y)
                path.lineTo(x - s * 0.56f, y + s)
                path.close()
                c.drawPath(path, paint)
            }
            MenuButtonKind.LEVELS -> {
                val g = s * 0.22f
                for (row in 0..1) for (col in 0..1) {
                    val l = x - s + col * (s + g * 0.5f)
                    val t = y - s + row * (s + g * 0.5f)
                    c.drawRoundRect(l, t, l + s - g, t + s - g, g * 0.5f, g * 0.5f, paint)
                }
            }
            MenuButtonKind.SETTINGS -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(x - s, y - s * 0.63f, x + s, y - s * 0.63f, paint)
                c.drawLine(x - s, y, x + s, y, paint)
                c.drawLine(x - s, y + s * 0.63f, x + s, y + s * 0.63f, paint)
                flat(color)
                c.drawCircle(x - s * 0.28f, y - s * 0.63f, s * 0.29f, paint)
                c.drawCircle(x + s * 0.36f, y, s * 0.29f, paint)
                c.drawCircle(x - s * 0.21f, y + s * 0.63f, s * 0.29f, paint)
            }
            MenuButtonKind.RESTART -> {
                paint.style = Paint.Style.STROKE
                c.drawArc(x - s * 0.85f, y - s * 0.85f, x + s * 0.85f, y + s * 0.85f,
                    -90f, 290f, false, paint)
                c.drawLine(x - s * 0.8f, y - s * 0.38f, x - s * 0.8f, y - s, paint)
                c.drawLine(x - s * 0.8f, y - s * 0.38f, x - s * 0.15f, y - s * 0.38f, paint)
            }
            MenuButtonKind.QUIT -> {
                paint.style = Paint.Style.STROKE
                c.drawRoundRect(x - s, y - s, x + s * 0.18f, y + s, s * 0.18f, s * 0.18f, paint)
                c.drawLine(x - s * 0.15f, y, x + s, y, paint)
                c.drawLine(x + s, y, x + s * 0.50f, y - s * 0.49f, paint)
                c.drawLine(x + s, y, x + s * 0.50f, y + s * 0.49f, paint)
            }
            MenuButtonKind.BACK -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(x + s, y, x - s, y, paint)
                c.drawLine(x - s, y, x - s * 0.32f, y - s * 0.66f, paint)
                c.drawLine(x - s, y, x - s * 0.32f, y + s * 0.66f, paint)
            }
            else -> {
                paint.style = Paint.Style.STROKE
                c.drawLine(x - s * 0.35f, y - s, x + s * 0.45f, y, paint)
                c.drawLine(x + s * 0.45f, y, x - s * 0.35f, y + s, paint)
            }
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawHero(c: Canvas, box: MenuBox, time: Float, low: Boolean) {
        val scale = min(1f, min(700f / box.width, 420f / box.height))
        val bw = max(1, (box.width * scale).toInt())
        val bh = max(1, (box.height * scale).toInt())
        if (bw != heroW || bh != heroH) {
            heroW = bw; heroH = bh
            heroBitmap = null
            try {
                val bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                bitmap.density = Bitmap.DENSITY_NONE
                drawScenery(Canvas(bitmap), bw.toFloat(), bh.toFloat())
                heroBitmap = bitmap
            } catch (_: OutOfMemoryError) {
                // A decorative bitmap is optional.
            }
        }
        val bitmap = heroBitmap
        if (bitmap != null) {
            rect.set(box.left, box.top, box.right, box.bottom)
            c.drawBitmap(bitmap, null, rect, bitmapPaint)
        } else {
            rounded(c, box.left, box.top, box.right, box.bottom, box.height * 0.055f, panel)
        }

        // One independently animated hero; Low mode leaves the scene still.
        val unit = min(box.width, box.height)
        val br = unit * 0.125f
        val bx = box.left + box.width * 0.52f
        val jump = if (low) 0.035f else abs(sin(time * 1.65f)) * 0.085f
        val by = box.top + box.height * (0.46f - jump)
        flat(Color.argb(90, 10, 26, 34))
        c.drawOval(bx - br * 0.73f, box.top + box.height * 0.638f,
            bx + br * 0.73f, box.top + box.height * 0.661f, paint)
        spiritArt.draw(c, bx, by, br, if (low) 22f else time * 31f)
        rim(c, box.left, box.top, box.right, box.bottom, box.height * 0.055f,
            Color.rgb(80, 111, 119), max(1f, box.height * 0.005f))
    }

    private fun drawScenery(c: Canvas, w: Float, h: Float) {
        // All gradients and paths below execute only when the artwork bitmap is created.
        c.save()
        path.reset()
        rect.set(0f, 0f, w, h)
        path.addRoundRect(rect, h * 0.055f, h * 0.055f, Path.Direction.CW)
        c.clipPath(path)
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(Color.rgb(25, 56, 85), Color.rgb(87, 145, 155), Color.rgb(238, 170, 127)),
            floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, paint)
        flat(Color.rgb(255, 211, 138))
        c.drawCircle(w * 0.79f, h * 0.24f, min(w, h) * 0.115f, paint)
        flat(Color.argb(120, 254, 228, 178))
        c.drawRect(w * 0.63f, h * 0.18f, w * 0.76f, h * 0.19f, paint)
        c.drawRect(w * 0.80f, h * 0.32f, w * 0.95f, h * 0.33f, paint)

        ridge(c, w, h, floatArrayOf(0f,.56f,.14f,.30f,.25f,.49f,.40f,.24f,.57f,.53f,.72f,.32f,.88f,.49f,1f,.37f), Color.rgb(87, 119, 137))
        ridge(c, w, h, floatArrayOf(0f,.70f,.12f,.55f,.23f,.63f,.42f,.45f,.55f,.61f,.71f,.48f,.84f,.65f,1f,.52f), Color.rgb(46, 89, 108))
        ridge(c, w, h, floatArrayOf(0f,.80f,.12f,.67f,.25f,.76f,.39f,.63f,.60f,.82f,.77f,.66f,1f,.75f), Color.rgb(29, 69, 85))
        flat(Color.rgb(29, 68, 83))
        c.drawRect(0f, h * 0.90f, w, h, paint)
        flat(Color.argb(140, 143, 203, 194))
        for (i in 0..5) {
            val left = w * (i * 0.19f - 0.02f)
            val y = h * (0.93f + (i % 2) * 0.034f)
            c.drawRect(left, y, left + w * 0.12f, y + h * 0.006f, paint)
        }

        island(c, 0f, h * 0.77f, w * 0.34f, h * 0.28f)
        island(c, w * 0.39f, h * 0.65f, w * 0.26f, h * 0.13f)
        island(c, w * 0.72f, h * 0.72f, w * 0.32f, h * 0.33f)

        // Spring, rings, spike teeth and finish flag echo the actual level mechanics.
        val sx = w * 0.22f
        val sy = h * 0.77f
        val u = h * 0.027f
        rounded(c, sx - u * 1.35f, sy - u * 0.50f, sx + u * 1.35f, sy, u * 0.20f, Color.rgb(160, 65, 49))
        paint.style = Paint.Style.STROKE
        paint.color = gold
        paint.strokeWidth = u * 0.37f
        path.reset()
        path.moveTo(sx - u, sy - u * 0.6f)
        path.lineTo(sx + u, sy - u * 1.2f)
        path.lineTo(sx - u, sy - u * 1.8f)
        path.lineTo(sx + u, sy - u * 2.4f)
        c.drawPath(path, paint)
        rounded(c, sx - u * 1.35f, sy - u * 2.7f, sx + u * 1.35f, sy - u * 2.3f, u * 0.18f, coral)
        ring(c, w * 0.33f, h * 0.56f, h * 0.025f)
        ring(c, w * 0.41f, h * 0.43f, h * 0.025f)
        ring(c, w * 0.65f, h * 0.45f, h * 0.023f)
        flat(ivory)
        for (i in 0..2) {
            val x = w * 0.745f + i * h * 0.031f
            path.reset()
            path.moveTo(x, h * 0.72f); path.lineTo(x + h * 0.016f, h * 0.675f); path.lineTo(x + h * 0.031f, h * 0.72f)
            path.close()
            c.drawPath(path, paint)
        }
        val fx = w * 0.91f
        flat(Color.rgb(240, 228, 197))
        c.drawRect(fx, h * 0.48f, fx + h * 0.009f, h * 0.72f, paint)
        flat(coral)
        path.reset()
        path.moveTo(fx, h * 0.48f); path.lineTo(fx + h * 0.11f, h * 0.515f); path.lineTo(fx, h * 0.555f)
        path.close()
        c.drawPath(path, paint)
        c.restore()
    }

    private fun ridge(c: Canvas, w: Float, h: Float, coords: FloatArray, color: Int) {
        flat(color)
        path.reset()
        path.moveTo(0f, h)
        var i = 0
        while (i < coords.size) {
            path.lineTo(coords[i] * w, coords[i + 1] * h)
            i += 2
        }
        path.lineTo(w, h)
        path.close()
        c.drawPath(path, paint)
    }

    private fun island(c: Canvas, x: Float, y: Float, w: Float, h: Float) {
        flat(Color.rgb(61, 60, 63))
        path.reset()
        path.moveTo(x, y); path.lineTo(x + w, y)
        path.lineTo(x + w * 0.83f, y + h); path.lineTo(x + w * 0.19f, y + h)
        path.close()
        c.drawPath(path, paint)
        flat(Color.rgb(92, 76, 69))
        path.reset()
        path.moveTo(x + w * 0.06f, y + h * 0.20f)
        path.lineTo(x + w * 0.95f, y + h * 0.20f)
        path.lineTo(x + w * 0.70f, y + h * 0.83f)
        path.lineTo(x + w * 0.26f, y + h * 0.83f)
        path.close()
        c.drawPath(path, paint)
        flat(Color.rgb(72, 128, 101))
        c.drawRect(x, y, x + w, y + h * 0.14f, paint)
        flat(Color.rgb(167, 199, 128))
        c.drawRect(x, y, x + w, y + h * 0.045f, paint)
        flat(Color.argb(75, 33, 40, 49))
        c.drawRect(x + w * 0.12f, y + h * 0.37f, x + w * 0.79f, y + h * 0.40f, paint)
        c.drawRect(x + w * 0.26f, y + h * 0.63f, x + w * 0.68f, y + h * 0.67f, paint)
    }

    private fun ring(c: Canvas, x: Float, y: Float, r: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = r * 0.36f
        paint.color = gold
        c.drawCircle(x, y, r, paint)
        paint.style = Paint.Style.FILL
    }
}
