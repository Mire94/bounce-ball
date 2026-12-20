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
        intArrayOf(0xb9000509.toInt(), 0x64000509, 0x08000509),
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
    fun drawTunnels(c: Canvas, layout: TunnelLayout, width: Float, height: Float) {
        for (span in layout.spans) {
            val left = span.left * ts - camera
            val right = span.right * ts - camera
            if (right < -ts || left > width + ts) continue
            val fade = minOf(ts * 2.2f, (right - left) * 0.30f)
            val wallTop = maxOf(0f, (span.maxDepth - 0.9f) * ts)
            val wallH = maxOf(ts * 3f, height - wallTop)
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
                val xx = run.last * 0.5f * ts - camera
                val yy = layout.depth[run.last] * ts
                roofLine.lineTo(xx, yy)
                shape.lineTo(xx, yy)
            }
            shape.lineTo(right, 0f)
            shape.close()
            // Shadow underneath the solid boundary gives the passage depth.
            solid(0xa000080c.toInt())
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * 0.30f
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

            // Each collinear run gets a continuous textured overhang, not
            // a border around the old square tiles. Cull runs outside view.
            val tex = edge
            if (tex != null && !low) {
                val inside = ts * 0.29f
                val outside = ts * (if (material == Material.FOREST) 0.19f else 0.11f)
                fill(tex, Color.WHITE)
                for (run in span.runs) {
                    val x1 = run.first * 0.5f * ts - camera
                    val x2 = run.last * 0.5f * ts - camera
                    if (x2 < -ts || x1 > width + ts) continue
                    val y1 = layout.depth[run.first] * ts
                    val y2 = layout.depth[run.last] * ts
                    val length = sqrt(1f + run.grade * run.grade)
                    matrix.setScale(ts * 2.45f / tex.width, (inside + outside) / length / tex.height)
                    matrix.postTranslate(-run.first * 0.5f * ts * length, 0f)
                    matrix.postRotate(atan(run.grade) * 57.29578f)
                    matrix.postTranslate(x1, y1 - inside)
                    tex.shader.setLocalMatrix(matrix)
                    shape.reset()
                    shape.moveTo(x1, maxOf(0f, y1 - inside))
                    shape.lineTo(x2, maxOf(0f, y2 - inside))
                    shape.lineTo(x2, y2 + outside)
                    shape.lineTo(x1, y1 + outside)
                    shape.close()
                    c.drawPath(shape, paint)
                }
                paint.shader = null
            } else {
                // Low retains the full arch and a continuous material bevel,
                // without a separate textured draw for every slope run.
                solid((material.cap and 0x00ffffff) or 0xb0000000.toInt())
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = ts * 0.09f
                c.drawPath(roofLine, paint)
            }
            solid(0x50000810)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * 0.035f
            c.drawPath(roofLine, paint)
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
        // Soften exposed lower corners without changing the playable top.
        val tex = edge
        if (tex != null && bottom && (leftEdge || rightEdge)) {
            val bevel = ts * 0.11f
            shape.reset()
            shape.moveTo(l, t)
            shape.lineTo(right + 0.5f, t)
            shape.lineTo(right + 0.5f, base - (if (rightEdge) bevel else 0f))
            shape.lineTo(right - (if (rightEdge) bevel else 0f), base)
            shape.lineTo(l + (if (leftEdge) bevel else 0f), base)
            shape.lineTo(l, base - (if (leftEdge) bevel else 0f))
            shape.close()
            c.drawPath(shape, paint)
        } else {
            c.drawRect(l, t, right + 0.5f, base + 0.5f, paint)
        }
        paint.shader = null
        if (top) flatRim(c, l, t, right + 0.5f, ts * 0.22f)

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

    /** Tapered, continuous one-way deck. Its upper surface stays at physics Y. */
    fun drawPlatformStrip(c: Canvas, l: Float, t: Float, right: Float, leftEnd: Boolean, rightEnd: Boolean) {
        val r = right + (if (rightEnd) 0f else 0.5f)
        val lip = ts * 0.23f
        val depth = ts * 0.35f
        val lowerL = l + (if (leftEnd) lip else 0f)
        val lowerR = r - (if (rightEnd) lip else 0f)
        shape.reset()
        shape.moveTo(l, t)
        shape.lineTo(r, t)
        shape.lineTo(r, t + ts * 0.11f)
        shape.lineTo(lowerR, t + depth)
        shape.lineTo(lowerL, t + depth)
        shape.lineTo(l, t + ts * 0.11f)
        shape.close()
        val engineered = material == Material.CITY || material == Material.ROOFTOP
        fill(if (engineered) metal else body, material.base)
        c.drawPath(shape, paint)
        paint.shader = null
        flatRim(c, l, t, r, ts * 0.10f)
        solid(0xb81a242b.toInt())
        c.drawRect(lowerL, t + ts * 0.29f, lowerR, t + depth, paint)
        solid(material.accent)
        c.drawRect(lowerL, t + ts * 0.13f, lowerR, t + ts * 0.16f, paint)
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

    /** Same spike base/tip positions as the previous art; steel fill and beveled edge. */
    fun drawSpikes(c: Canvas, l: Float, t: Float, down: Boolean) {
        val baseTop = t + (if (down) 0f else ts * 0.85f)
        val baseBottom = t + (if (down) ts * 0.15f else ts)
        solid(0xff303b49.toInt())
        c.drawRect(l + ts * 0.05f, baseTop, l + ts * 0.95f, baseBottom, paint)
        solid(0xffc59046.toInt())
        c.drawRect(l + ts * 0.07f, baseTop + ts * 0.035f, l + ts * 0.93f, baseTop + ts * 0.074f, paint)
        val sw = ts * 0.8f / 3f
        val base = t + ts * (if (down) 0.14f else 0.86f)
        val tip = t + ts * (if (down) 0.72f else 0.28f)
        for (i in 0..2) {
            val sx = l + ts * 0.1f + i * sw
            shape.reset()
            shape.moveTo(sx, base)
            shape.lineTo(sx + sw / 2f, tip)
            shape.lineTo(sx + sw, base)
            shape.close()
            fill(metal, 0xffc7d1da.toInt())
            c.drawPath(shape, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.color = 0xff263640.toInt()
            paint.strokeWidth = maxOf(1f, ts * 0.025f)
            c.drawPath(shape, paint)
            if (!low) {
                paint.color = 0xbbe6f3fc.toInt()
                paint.strokeWidth = maxOf(0.6f, ts * 0.016f)
                c.drawLine(sx + sw * 0.08f, base, sx + sw * 0.49f, tip + (if (down) -ts * 0.04f else ts * 0.04f), paint)
            }
        }
    }

    fun drawSaw(c: Canvas, sawPath: Path, col: Int, l: Float, t: Float, time: Float) {
        val cx = l + ts * 0.5f
        val cy = t + ts * 0.55f
        val r = ts * 0.37f
        fill(metal, 0xff52616d.toInt())
        c.drawRect(cx - ts * 0.12f, cy, cx + ts * 0.12f, t + ts, paint)
        c.save()
        c.translate(cx, cy)
        if (!low) c.rotate(time * 180f + col * 29f)
        c.scale(r, r)
        solid(Color.WHITE)
        if (!low) paint.shader = sawShade else paint.color = 0xffc2ccd5.toInt()
        c.drawPath(sawPath, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.045f
        paint.color = 0xff344350.toInt()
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
