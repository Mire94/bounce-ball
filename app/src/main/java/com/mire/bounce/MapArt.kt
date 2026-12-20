package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.PorterDuff
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.atan
import kotlin.math.sin
import kotlin.math.sqrt

/** Modern, original foreground materials; strictly visual, no collision state. */
internal class MapArt(private val resources: Resources) {
    private enum class Material(val body: Int, val rim: Int, val edge: Int, val tunnel: Int, val base: Int, val cap: Int, val accent: Int) {
        FOREST(R.drawable.mat_forest_body, R.drawable.mat_forest_rim, R.drawable.mat_forest_edge, R.drawable.mat_forest_tunnel, 0xff504335.toInt(), 0xff708e42.toInt(), 0xffa1cb6a.toInt()),
        CITY(R.drawable.mat_city_body, R.drawable.mat_city_rim, R.drawable.mat_city_edge, R.drawable.mat_city_tunnel, 0xff3b4149.toInt(), 0xffa8a394.toInt(), 0xfff5bb58.toInt()),
        MOUNTAIN(R.drawable.mat_mountain_body, R.drawable.mat_mountain_rim, R.drawable.mat_mountain_edge, R.drawable.mat_mountain_tunnel, 0xff495562.toInt(), 0xffbbbfc7.toInt(), 0xffb6e3f6.toInt()),
        ROOFTOP(R.drawable.mat_rooftop_body, R.drawable.mat_rooftop_rim, R.drawable.mat_rooftop_edge, R.drawable.mat_rooftop_tunnel, 0xff323c4a.toInt(), 0xff687f8c.toInt(), 0xff62e9ec.toInt()),
        VILLAGE(R.drawable.mat_village_body, R.drawable.mat_village_rim, R.drawable.mat_village_edge, R.drawable.mat_village_tunnel, 0xff8a6543.toInt(), 0xffcba366.toInt(), 0xfff6d49a.toInt()),
        ISLAND(R.drawable.mat_island_body, R.drawable.mat_island_rim, R.drawable.mat_island_edge, R.drawable.mat_island_tunnel, 0xffa98458.toInt(), 0xffdbc89d.toInt(), 0xff7bd8ce.toInt())
    }

    private class Texture(bitmap: Bitmap, yMode: Shader.TileMode, xMode: Shader.TileMode) {
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        // Bodies are packaged with periodic seams, while other artwork can
        // use mirrored repeats to avoid discontinuous texture edges.
        val shader = BitmapShader(bitmap, xMode, yMode)
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shape = Path()
    private val roofLine = Path()
    // Reusable gradient masks avoid off-screen layers or per-frame bitmaps.
    private val fadeIn = LinearGradient(0f, 0f, 1f, 0f, 0x00000000, Color.WHITE, Shader.TileMode.CLAMP)
    private val fadeOut = LinearGradient(0f, 0f, 1f, 0f, Color.WHITE, 0x00000000, Shader.TileMode.CLAMP)
    private val fallbackFadeIn = LinearGradient(0f, 0f, 1f, 0f, 0x00141920, 0xff141920.toInt(), Shader.TileMode.CLAMP)
    private val fallbackFadeOut = LinearGradient(0f, 0f, 1f, 0f, 0xff141920.toInt(), 0x00141920, Shader.TileMode.CLAMP)
    private val roofShade = LinearGradient(0f, 0f, 0f, 1f,
        intArrayOf(0x590e1620, 0x260e1620, 0x000e1620),
        floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private var wall: Texture? = null
    private var wallIn: Shader? = null
    private var wallOut: Shader? = null
    private val matrix = Matrix()
    private val sawShade = RadialGradient(-0.28f, -0.36f, 1.35f,
        intArrayOf(0xffeef4fa.toInt(), 0xffa6b4c0.toInt(), 0xff4e5e6d.toInt()),
        floatArrayOf(0f, 0.54f, 1f), Shader.TileMode.CLAMP)
    private var material = Material.FOREST
    private var loaded: Backdrop? = null
    private var sampled = false
    private var body: Texture? = null
    private var rim: Texture? = null
    private var edge: Texture? = null
    private var water: Texture? = null
    private var lava: Texture? = null
    private var pit: Texture? = null
    private var metal: Texture? = null
    private var ts = 1f
    private var camera = 0f
    private var low = false

    private fun load(id: Int, low: Boolean, yMode: Shader.TileMode = Shader.TileMode.MIRROR, alpha: Boolean = false, xMode: Shader.TileMode = Shader.TileMode.MIRROR): Texture? {
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = if (low) 2 else 1
                inPreferredConfig = if (low && !alpha) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeResource(resources, id, opts) ?: return null
            Texture(bitmap, yMode, xMode)
        } catch (_: RuntimeException) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /** Only the current themed material set and four shared hazard textures are resident. */
    fun prepare(scene: Backdrop, low: Boolean) {
        if (loaded == scene && sampled == low) return
        paint.shader = null
        val reloadCommon = loaded == null || sampled != low
        material = when (scene) {
            Backdrop.FOREST -> Material.FOREST
            Backdrop.CITY -> Material.CITY
            Backdrop.MOUNTAIN -> Material.MOUNTAIN
            Backdrop.ROOFTOP -> Material.ROOFTOP
            Backdrop.VILLAGE -> Material.VILLAGE
            Backdrop.ISLAND -> Material.ISLAND
        }
        body = null
        rim = null
        edge = null
        wall = null; wallIn = null; wallOut = null
        if (reloadCommon) {
            water = null; lava = null; pit = null; metal = null
            water = load(R.drawable.mat_water, low)
            lava = load(R.drawable.mat_lava, low)
            pit = load(R.drawable.mat_pit, low)
            metal = load(R.drawable.mat_metal, low)
        }
        body = load(material.body, low, Shader.TileMode.REPEAT, xMode = Shader.TileMode.REPEAT)
        rim = load(material.rim, low, Shader.TileMode.CLAMP)
        edge = load(material.edge, low, Shader.TileMode.CLAMP, alpha = true)
        wall = load(material.tunnel, low, Shader.TileMode.CLAMP)
        wall?.let {
            try {
                wallIn = ComposeShader(it.shader, fadeIn, PorterDuff.Mode.DST_IN)
                wallOut = ComposeShader(it.shader, fadeOut, PorterDuff.Mode.DST_IN)
            } catch (_: RuntimeException) {
                wallIn = null; wallOut = null
            }
        }
        loaded = scene
        sampled = low
    }

    fun clear() {
        paint.shader = null
        body = null; rim = null; edge = null; wall = null; wallIn = null; wallOut = null; water = null; lava = null; pit = null; metal = null
        loaded = null
    }

    private fun place(tex: Texture?, width: Float, height: Float, x: Float, y: Float) {
        if (tex == null) return
        matrix.setScale(width / tex.width, height / tex.height)
        matrix.postTranslate(x, y)
        tex.shader.setLocalMatrix(matrix)
    }

    /** World-anchored textures scroll with the physical blocks, not the camera. */
    fun beginFrame(tileSize: Float, camX: Float, time: Float, lowGraphics: Boolean) {
        ts = tileSize
        camera = camX
        low = lowGraphics
        // Seam-matched, non-mirrored tiles keep the material grain natural.
        place(body, ts * 7.2f, ts * 7.2f, -camera, 0f)
        val waterW = ts * 2.6f
        val lavaW = ts * 2.15f
        // Wrap at two texture widths (the period of MIRROR); no animation in Low.
        val waterOffset = if (low) 0f else (time * 0.12f % 2f) * waterW
        val lavaOffset = if (low) 0f else (time * 0.08f % 2f) * lavaW
        place(water, waterW, ts * 1.3f, -camera + waterOffset, 0f)
        place(lava, lavaW, ts * 1.6f, -camera - lavaOffset, 0f)
        place(pit, ts * 2.4f, ts * 2.4f, -camera, 0f)
        place(metal, ts * 1.1f, ts * 1.1f, -camera, 0f)
    }

    private fun fill(tex: Texture?, fallback: Int) {
        paint.style = Paint.Style.FILL
        paint.color = fallback
        paint.shader = tex?.shader
    }

    private fun solid(color: Int) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun flatRim(c: Canvas, l: Float, t: Float, right: Float, depth: Float) {
        place(rim, ts * 1.65f, depth, -camera, t)
        fill(rim, material.cap)
        c.drawRect(l, t, right, t + depth, paint)
        paint.shader = null
    }

    /**
     * Real tunnel presentation: recessed, theme-matched wall art behind the
     * route, with feathered daylight at the portals and a single continuous
     * solid ceiling contour. It is drawn before hazards and the player.
     */
    fun drawTunnels(c: Canvas, layout: TunnelLayout, width: Float, height: Float, worldRows: Int) {
        for (span in layout.spans) {
            val left = span.left * ts - camera
            val right = span.right * ts - camera
            if (right < -ts || left > width + ts) continue
            val fade = minOf(ts * 2.2f, (right - left) * 0.30f)
            val wallTop = maxOf(0f, (span.maxDepth - 0.9f) * ts)
            val wallH = maxOf(ts * 3f, ts * worldRows - wallTop)
            place(wall, wallH * 1.35f, wallH, -camera, wallTop)
            // Three batched draws per wall, including smooth portal fades.
            fill(wall, 0xff141920.toInt())
            c.drawRect(left + fade, 0f, right - fade, height, paint)
            matrix.setScale(fade, 1f)
            matrix.postTranslate(left, 0f)
            fadeIn.setLocalMatrix(matrix)
            fallbackFadeIn.setLocalMatrix(matrix)
            paint.color = Color.WHITE
            paint.shader = wallIn ?: fallbackFadeIn
            c.drawRect(left, 0f, left + fade, height, paint)
            matrix.setScale(fade, 1f)
            matrix.postTranslate(right - fade, 0f)
            fadeOut.setLocalMatrix(matrix)
            fallbackFadeOut.setLocalMatrix(matrix)
            paint.shader = wallOut ?: fallbackFadeOut
            c.drawRect(right - fade, 0f, right, height, paint)
            paint.shader = null

            roofLine.reset()
            roofLine.moveTo(left, layout.depth[span.first] * ts)
            shape.reset()
            shape.moveTo(left, 0f)
            shape.lineTo(left, layout.depth[span.first] * ts)
            for (run in span.runs) {
                val xx = run.last * layout.step * ts - camera
                val yy = layout.depth[run.last] * ts
                roofLine.lineTo(xx, yy)
                shape.lineTo(xx, yy)
            }
            shape.lineTo(right, 0f)
            shape.close()
            // Subtle reflected shade, not a black band dividing the lit arch.
            solid(0x260e1823)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * 0.23f
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = Paint.Cap.ROUND
            c.drawPath(roofLine, paint)
            fill(body, material.base)
            c.drawPath(shape, paint)
            matrix.setScale(1f, maxOf(ts, span.maxDepth * ts))
            roofShade.setLocalMatrix(matrix)
            paint.color = Color.WHITE
            paint.shader = roofShade
            c.drawPath(shape, paint)
            paint.shader = null

            // One continuous, rounded material join along the real roof.
            // No dark gaps or overlapping trim rectangles at each V/shoulder.
            fill(body, material.base)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * 0.18f
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = Paint.Cap.ROUND
            c.drawPath(roofLine, paint)
            solid((material.cap and 0x00ffffff) or 0x79000000)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * 0.095f
            c.drawPath(roofLine, paint)
            if (!low) {
                solid((material.accent and 0x00ffffff) or 0x36000000)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = ts * 0.025f
                c.drawPath(roofLine, paint)
            }
            paint.style = Paint.Style.FILL
        }
    }

    /** Dimmed, recessed vault artwork behind the actual traversable bridge.
     * Both playable lanes use physical grid terrain and stay independent. */
    fun drawSplitPassages(c: Canvas, spans: List<SplitPassage>, width: Float,
                          viewTop: Float, viewBottom: Float) {
        for (span in spans) {
            val l = span.left * ts - camera
            val r = span.right * ts - camera
            val top = span.top * ts
            val floor = span.floor * ts
            if (r < -ts || l > width + ts || floor < viewTop || top > viewBottom) continue
            val ht = floor - top
            val shoulder = minOf((r - l) * 0.30f, ts * 2.8f)
            shape.rewind()
            shape.moveTo(l, floor)
            shape.lineTo(l, top + ts * 2.3f)
            shape.quadTo(l, top + ts * 0.70f, l + shoulder, top + ts * 0.70f)
            shape.lineTo(r - shoulder, top + ts * 0.70f)
            shape.quadTo(r, top + ts * 0.70f, r, top + ts * 2.3f)
            shape.lineTo(r, floor)
            shape.close()
            place(wall, ht * 1.55f, ht, -camera, top)
            fill(wall, material.base)
            c.drawPath(shape, paint)
            solid(0x290a1927)
            c.drawPath(shape, paint)
            solid((material.cap and 0x00ffffff) or 0x60000000)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * 0.15f
            paint.strokeJoin = Paint.Join.ROUND
            c.drawPath(shape, paint)
            if (!low) {
                solid((material.accent and 0x00ffffff) or 0x26000000)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = ts * 0.035f
                c.drawPath(shape, paint)
            }
            paint.style = Paint.Style.FILL
        }
    }

    /**
     * Paint exposed cliff edges with transparent, scene-specific rock, roots,
     * and weathered trim. The longest decorative roots hang below the solid
     * ceiling; the top of every walking surface stays on the collision line.
     * The texture phase follows world coordinates, including across tile seams.
     */
    fun drawStrip(c: Canvas, l: Float, t: Float, right: Float, top: Boolean,
                  bottom: Boolean, leftEdge: Boolean, rightEdge: Boolean) {
        val base = t + ts
        fill(body, material.base)
        // Round every exposed corner a little, including Low graphics.
        // Flat centers and ramp contact surfaces stay on their physics lines.
        val tex = edge
        val round = ts * 0.16f
        val underRound = ts * 0.24f
        val tl = if (top && leftEdge) round else 0f
        val tr = if (top && rightEdge) round else 0f
        val bl = if (bottom && leftEdge) underRound else 0f
        val br = if (bottom && rightEdge) underRound else 0f
        val r = right + if (rightEdge) 0f else 0.5f
        if (tl + tr + bl + br > 0f) {
            shape.reset()
            shape.moveTo(l + tl, t)
            shape.lineTo(r - tr, t)
            shape.quadTo(r, t, r, t + tr)
            shape.lineTo(r, base - br)
            shape.quadTo(r, base, r - br, base)
            shape.lineTo(l + bl, base)
            shape.quadTo(l, base, l, base - bl)
            shape.lineTo(l, t + tl)
            shape.quadTo(l, t, l + tl, t)
            shape.close()
            c.drawPath(shape, paint)
        } else c.drawRect(l, t, r, base + 0.5f, paint)
        paint.shader = null
        if (top) {
            if (tl + tr == 0f) flatRim(c, l, t, r, ts * 0.22f)
            else {
                val depth = ts * 0.22f
                place(rim, ts * 1.65f, depth, -camera, t)
                fill(rim, material.cap)
                shape.reset()
                shape.moveTo(l + tl, t)
                shape.lineTo(r - tr, t)
                shape.quadTo(r, t, r, t + tr)
                shape.lineTo(r, t + depth)
                shape.lineTo(l, t + depth)
                shape.lineTo(l, t + tl)
                shape.quadTo(l, t, l + tl, t)
                shape.close()
                c.drawPath(shape, paint)
                paint.shader = null
            }
        }

        if (tex != null) {
            val inside = ts * 0.23f
            val outside = ts * (if (material == Material.FOREST) 0.23f else 0.14f)
            val topY = t + (if (top) ts * 0.22f else 0f)
            val sideOut = ts * (if (material == Material.FOREST) 0.15f else 0.10f)
            fill(tex, Color.WHITE)
            if (leftEdge) {
                matrix.setScale(ts * 1.65f / tex.width, (inside + sideOut) / tex.height)
                matrix.postTranslate(-t, 0f)
                matrix.postRotate(90f)
                matrix.postTranslate(l + inside, t)
                tex.shader.setLocalMatrix(matrix)
                c.drawRect(l - sideOut, topY, l + inside, base, paint)
            }
            if (rightEdge) {
                matrix.setScale(ts * 1.65f / tex.width, (inside + sideOut) / tex.height)
                matrix.postTranslate(base, 0f)
                matrix.postRotate(-90f)
                matrix.postTranslate(right - inside, base)
                tex.shader.setLocalMatrix(matrix)
                c.drawRect(right - inside, topY, right + sideOut, base, paint)
            }
            if (bottom) {
                place(tex, ts * 1.65f, inside + outside, -camera, base - inside)
                c.drawRect(l, base - inside, right, base + outside, paint)
            }
            paint.shader = null
        } else if (!low) {
            // Keep a depth cue even if an older device cannot decode the trim.
            solid(0x55070d14)
            if (bottom) c.drawRect(l, base - ts * 0.09f, right, base, paint)
            val topY = t + (if (top) ts * 0.22f else 0f)
            if (leftEdge) c.drawRect(l, topY, l + ts * 0.055f, base, paint)
            if (rightEdge) c.drawRect(right - ts * 0.055f, topY, right, base, paint)
        }
    }

    /** Draw the shared physical profile, including the new half-height ramps. */
    fun drawSlope(c: Canvas, ch: Char, col: Int, l: Float, t: Float, leftEdge: Boolean, rightEdge: Boolean) {
        val yL = t + ts * TerrainProfile.left(ch)
        val yR = t + ts * TerrainProfile.right(ch)
        val yB = t + ts
        val thickness = ts * 0.22f
        val grade = TerrainProfile.grade(ch)
        shape.reset()
        shape.moveTo(l, yL)
        shape.lineTo(l + ts, yR)
        shape.lineTo(l + ts, yB)
        shape.lineTo(l, yB)
        shape.close()
        fill(body, material.base)
        c.drawPath(shape, paint)

        // Clip the rim's lower edge to the bottom of the physical profile.
        shape.reset()
        shape.moveTo(l, yL)
        shape.lineTo(l + ts, yR)
        shape.lineTo(l + ts, minOf(yB, yR + thickness))
        if ((yR + thickness > yB) != (yL + thickness > yB)) {
            val x = ((yB - thickness - yL) / (yR - yL)).coerceIn(0f, 1f)
            shape.lineTo(l + ts * x, yB)
        }
        shape.lineTo(l, minOf(yB, yL + thickness))
        shape.close()
        val tex = rim
        if (tex != null) {
            val length = sqrt(1f + grade * grade)
            matrix.setScale(ts * 1.65f / tex.width, thickness / length / tex.height)
            matrix.postTranslate(-col * ts * length, 0f)
            matrix.postRotate(TerrainProfile.tilt(ch))
            matrix.postTranslate(l, yL)
            tex.shader.setLocalMatrix(matrix)
        }
        fill(rim, material.cap)
        c.drawPath(shape, paint)
        paint.shader = null
        if (leftEdge) slopeSide(c, l, minOf(yB, yL + thickness), yB, true)
        if (rightEdge) slopeSide(c, l + ts, minOf(yB, yR + thickness), yB, false)
    }

    private fun slopeSide(c: Canvas, edgeX: Float, yTop: Float, yBottom: Float, leftSide: Boolean) {
        val tex = edge ?: return
        if (yTop >= yBottom) return
        val inside = ts * 0.19f
        val out = ts * 0.10f
        fill(tex, Color.WHITE)
        matrix.setScale(ts * 1.65f / tex.width, (inside + out) / tex.height)
        if (leftSide) {
            matrix.postTranslate(-yTop, 0f)
            matrix.postRotate(90f)
            matrix.postTranslate(edgeX + inside, yTop)
            tex.shader.setLocalMatrix(matrix)
            c.drawRect(edgeX - out, yTop, edgeX + inside, yBottom, paint)
        } else {
            matrix.postTranslate(yBottom, 0f)
            matrix.postRotate(-90f)
            matrix.postTranslate(edgeX - inside, yBottom)
            tex.shader.setLocalMatrix(matrix)
            c.drawRect(edgeX - inside, yTop, edgeX + out, yBottom, paint)
        }
        paint.shader = null
    }

    /** One continuous textured path per visible island. Fine height samples
     * are shared with circular contact; rim follows the very same contour. */
    fun drawCurvedGround(c: Canvas, ground: CurvedTerrain, width: Float, bottom: Float) {
        val step = ts * CurveSamples.STEP
        val firstVisible = maxOf(0, kotlin.math.floor((camera - ts) / step).toInt())
        val lastVisible = kotlin.math.ceil((camera + width + ts) / step).toInt()
        for (span in ground.spans) {
            val first = maxOf(span.first, firstVisible)
            val last = minOf(span.last, lastVisible)
            if (last <= first) continue
            val lx = first * step - camera
            val rx = last * step - camera
            val under = maxOf(bottom + ts * 2f, ground.height[first] * ts + ts * 3f, ground.height[last] * ts + ts * 3f)
            shape.rewind()
            roofLine.rewind()
            shape.moveTo(lx, ground.height[first] * ts)
            roofLine.moveTo(lx, ground.height[first] * ts + ts * .035f)
            for (i in first + 1..last) {
                val x = i * step - camera
                val y = ground.height[i] * ts
                shape.lineTo(x, y)
                roofLine.lineTo(x, y + ts * .035f)
            }
            shape.lineTo(rx, under)
            shape.lineTo(lx, under)
            shape.close()
            fill(body, material.base)
            c.drawPath(shape, paint)
            // A second narrow polygon follows the same sampled contour.
            // Unlike clipping/stroking a whole bitmap, it stays inexpensive.
            shape.rewind()
            shape.moveTo(lx, ground.height[first] * ts)
            for (i in first + 1..last)
                shape.lineTo(i * step - camera, ground.height[i] * ts)
            for (i in last downTo first)
                shape.lineTo(i * step - camera, (ground.height[i] + .18f) * ts)
            shape.close()
            solid((material.cap and 0x00ffffff) or 0xa6000000.toInt())
            c.drawPath(shape, paint)
            solid((material.accent and 0x00ffffff) or 0x82000000.toInt())
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = ts * .045f
            c.drawPath(roofLine, paint)
            paint.style = Paint.Style.FILL
        }
    }

    /** Tapered, continuous one-way deck. Its upper surface stays at physics Y. */
    fun drawPlatformStrip(c: Canvas, l: Float, t: Float, right: Float, leftEnd: Boolean, rightEnd: Boolean) {
        val r = right + (if (rightEnd) 0f else 0.5f)
        val lip = minOf(ts * 0.48f, (r-l)*0.28f)
        val engineered = material == Material.CITY || material == Material.ROOFTOP
        val depth = ts * (if (engineered) .38f else .62f)
        val lowerL = l + (if (leftEnd) lip else 0f)
        val lowerR = r - (if (rightEnd) lip else 0f)
        shape.rewind()
        shape.moveTo(l, t)
        shape.lineTo(r, t)
        shape.cubicTo(r, t + depth * .35f, lowerR + lip * .2f, t + depth, lowerR, t + depth)
        shape.quadTo((l+r)*.5f, t + depth * 1.2f, lowerL, t + depth)
        shape.cubicTo(lowerL - lip * .2f, t + depth, l, t + depth * .35f, l, t)
        shape.close()
        fill(if (engineered) metal else body, material.base)
        c.drawPath(shape, paint)
        c.save()
        c.clipPath(shape)
        flatRim(c, l, t, r, ts * .10f)
        c.restore()
        solid((material.accent and 0x00ffffff) or 0x99000000.toInt())
        c.drawLine(l + lip * .2f, t + ts * .115f, r - lip * .2f, t + ts * .115f, paint)
        if (!low && engineered) {
            solid(0xffd0dbe1.toInt())
            var xx = l + ts * 0.5f
            while (xx < r - ts * 0.2f) {
                c.drawCircle(xx, t + ts * 0.23f, ts * 0.026f, paint)
                xx += ts
            }
        }
    }

    fun drawLiquid(c: Canvas, l: Float, t: Float, surface: Boolean, isLava: Boolean, col: Int, time: Float) {
        val top = t + (if (surface) ts * 0.18f else 0f)
        fill(if (isLava) lava else water, if (isLava) 0xffb93b13.toInt() else 0xff176b98.toInt())
        c.drawRect(l, top, l + ts + 0.5f, t + ts + 0.5f, paint)
        paint.shader = null
        if (!surface) return
        // The bright surface line clearly marks liquid; textured movement is
        // visual only, and leaves the original lethality threshold unchanged.
        solid(if (isLava) 0xffffb147.toInt() else 0xff71d9ed.toInt())
        c.drawRect(l, top, l + ts + 0.5f, top + ts * 0.045f, paint)
        if (!low) {
            val glint = (l + ts * (0.18f + 0.12f * sin(time * 3f + col)))
            solid(if (isLava) 0xbaffec90.toInt() else 0x80e2ffff.toInt())
            c.drawRoundRect(glint, top + ts * 0.07f, glint + ts * 0.47f, top + ts * 0.10f,
                ts * 0.015f, ts * 0.015f, paint)
        }
    }

    fun drawPit(c: Canvas, l: Float, t: Float, exposed: Boolean) {
        fill(pit, 0xff101923.toInt())
        c.drawRect(l, t, l + ts + 0.5f, t + ts + 0.5f, paint)
        solid(0x6003050a)
        c.drawRect(l, t, l + ts + 0.5f, t + ts + 0.5f, paint)
        if (exposed) {
            solid(0xff111823.toInt())
            c.drawRect(l, t, l + ts + 0.5f, t + ts * 0.075f, paint)
        }
    }

    /** Continuation below the original bottom row after the vertical camera shifts.
     * This is decorative only, never a new hazard or collidable tile. */
    fun drawLowerFill(c: Canvas, ch: Char, l: Float, t: Float) {
        fill(when (ch) { '~' -> water; '!' -> lava; else -> pit },
            when (ch) { '~' -> 0xff12435f.toInt(); '!' -> 0xff8c3118.toInt(); else -> 0xff121c29.toInt() })
        c.drawRect(l, t, l + ts + 0.5f, t + ts + 0.5f, paint)
        solid(0x42070f19)
        c.drawRect(l, t, l + ts + 0.5f, t + ts + 0.5f, paint)
    }

    /** Bright silver teeth with a dark backing and a reflective edge in both
     * rendering modes. Artwork dimensions are shared with round collision. */
    fun drawSpikes(c: Canvas, l: Float, t: Float, down: Boolean) {
        val baseTop = t + (if (down) 0f else ts * 0.85f)
        val baseBottom = t + (if (down) ts * 0.15f else ts)
        solid(0xff1d2b3d.toInt())
        c.drawRoundRect(l + ts * 0.05f, baseTop, l + ts * 0.95f, baseBottom,
            ts * 0.027f, ts * 0.027f, paint)
        solid(0xffffc46f.toInt())
        c.drawRect(l + ts * 0.08f, baseTop + ts * 0.04f, l + ts * 0.92f, baseTop + ts * 0.076f, paint)
        val sw = ts * HazardGeometry.SPIKE_WIDTH
        val origin = l + ts * HazardGeometry.SPIKE_FIRST
        val base = t + ts * (if (down) 1f - HazardGeometry.SPIKE_BASE else HazardGeometry.SPIKE_BASE)
        val tip = t + ts * (if (down) 1f - HazardGeometry.SPIKE_TIP else HazardGeometry.SPIKE_TIP)
        shape.reset()
        for (i in 0..2) {
            val sx = origin + i * sw
            shape.moveTo(sx, base)
            shape.lineTo(sx + sw / 2f, tip)
            shape.lineTo(sx + sw, base)
            shape.close()
        }
        // A dark outline separates the bright edge from light sand/snow;
        // a white-blue edge separates the steel from dark rock or concrete.
        solid(0xff233344.toInt())
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(1.5f, ts * 0.052f)
        paint.strokeJoin = Paint.Join.ROUND
        c.drawPath(shape, paint)
        solid(0xff9facbf.toInt())
        c.drawPath(shape, paint)
        shape.reset()
        for (i in 0..2) {
            val sx = origin + i * sw
            shape.moveTo(sx, base)
            shape.lineTo(sx + sw / 2f, tip)
            shape.lineTo(sx + sw * 0.48f, base)
            shape.close()
        }
        solid(0xffe4f6ff.toInt())
        c.drawPath(shape, paint)
        shape.reset()
        for (i in 0..2) {
            val sx = origin + i * sw
            shape.moveTo(sx, base)
            shape.lineTo(sx + sw / 2f, tip)
            shape.lineTo(sx + sw, base)
            shape.close()
        }
        solid(0xfff0fbff.toInt())
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(0.85f, ts * 0.021f)
        c.drawPath(shape, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawSaw(c: Canvas, sawPath: Path, col: Int, l: Float, t: Float, time: Float) {
        val cx = l + ts * HazardGeometry.SAW_X
        val cy = t + ts * HazardGeometry.SAW_Y
        val r = ts * HazardGeometry.SAW_ART_RADIUS
        fill(metal, 0xff52616d.toInt())
        c.drawRect(cx - ts * 0.12f, cy, cx + ts * 0.12f, t + ts, paint)
        c.save()
        c.translate(cx, cy)
        if (!low) c.rotate(time * 180f + col * 29f)
        c.scale(r, r)
        solid(0xff1b2a3b.toInt())
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.15f
        paint.strokeJoin = Paint.Join.ROUND
        c.drawPath(sawPath, paint)
        solid(Color.WHITE)
        if (!low) paint.shader = sawShade else paint.color = 0xffbecddd.toInt()
        c.drawPath(sawPath, paint)
        solid(0xffeafaff.toInt())
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.06f
        c.drawPath(sawPath, paint)
        solid(0xff36434e.toInt())
        c.drawCircle(0f, 0f, 0.59f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.05f
        paint.color = 0xffa7b6c2.toInt()
        c.drawCircle(0f, 0f, 0.47f, paint)
        solid(0xffe2a24f.toInt())
        c.drawCircle(0f, 0f, 0.23f, paint)
        solid(0xff27313b.toInt())
        c.drawCircle(0f, 0f, 0.10f, paint)
        c.restore()
    }

    fun drawSpring(c: Canvas, l: Float, t: Float) {
        fill(metal, 0xff52616d.toInt())
        c.drawRoundRect(l + ts * 0.1f, t + ts * 0.82f, l + ts * 0.9f, t + ts, ts * 0.045f, ts * 0.045f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = ts * 0.085f
        paint.color = 0xffc98b30.toInt()
        val left = l + ts * 0.28f
        val right = l + ts * 0.72f
        for (i in 0..2) {
            val yy = t + ts * (0.78f - i * 0.12f)
            c.drawLine(left, yy, right, yy - ts * 0.06f, paint)
            c.drawLine(right, yy - ts * 0.06f, left, yy - ts * 0.12f, paint)
        }
        solid(0xff8c2c2b.toInt())
        c.drawRoundRect(l + ts * 0.08f, t + ts * 0.40f, l + ts * 0.92f, t + ts * 0.56f, ts * 0.055f, ts * 0.055f, paint)
        solid(0xffe45345.toInt())
        c.drawRoundRect(l + ts * 0.12f, t + ts * 0.40f, l + ts * 0.88f, t + ts * 0.49f, ts * 0.04f, ts * 0.04f, paint)
        solid(0xfffdb99c.toInt())
        c.drawRect(l + ts * 0.19f, t + ts * 0.42f, l + ts * 0.81f, t + ts * 0.445f, paint)
    }
}
