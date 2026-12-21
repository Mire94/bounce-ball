package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LightingColorFilter
import android.graphics.PorterDuff
import android.graphics.LinearGradient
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

    private enum class HazardStyle(
        val shadow: Int, val spikeBody: Int, val spikeFace: Int, val edge: Int,
        val bladeDark: Int, val blade: Int, val accent: Int, val mount: Int
    ) {
        FOREST(0xff34241d.toInt(), 0xff75443f.toInt(), 0xffd06b70.toInt(), 0xffffead4.toInt(), 0xff783e29.toInt(), 0xffb88b4b.toInt(), 0xffffd38d.toInt(), 0xff52602e.toInt()),
        ISLAND(0xff40262d.toInt(), 0xffa9495d.toInt(), 0xfff89586.toInt(), 0xfffff3d7.toInt(), 0xff842a46.toInt(), 0xffe57d78.toInt(), 0xffffd5a0.toInt(), 0xffb77d58.toInt()),
        VILLAGE(0xff34251e.toInt(), 0xff654653.toInt(), 0xffc28c8f.toInt(), 0xfffff0d9.toInt(), 0xff6b4333.toInt(), 0xffa78457.toInt(), 0xffffdaa0.toInt(), 0xff6a4530.toInt()),
        MOUNTAIN(0xff203449.toInt(), 0xff507ba8.toInt(), 0xff92e1f7.toInt(), 0xfff5fcff.toInt(), 0xff315995.toInt(), 0xff83caeb.toInt(), 0xffe8faff.toInt(), 0xff45728b.toInt()),
        CITY(0xff222a35.toInt(), 0xff687789.toInt(), 0xffc3d2df.toInt(), 0xfffff3d3.toInt(), 0xff526273.toInt(), 0xffaebfcc.toInt(), 0xffffe18b.toInt(), 0xff384a5f.toInt()),
        ROOFTOP(0xff261939.toInt(), 0xff713f9f.toInt(), 0xffd68ce5.toInt(), 0xffffeaff.toInt(), 0xff543483.toInt(), 0xffa16cce.toInt(), 0xffff96d7.toInt(), 0xff35456e.toInt());

        val bladeShade = RadialGradient(-0.28f, -0.36f, 1.35f,
            intArrayOf(edge, blade, bladeDark), floatArrayOf(0f, 0.54f, 1f), Shader.TileMode.CLAMP)
    }

    private class Texture(val bitmap: Bitmap, yMode: Shader.TileMode, xMode: Shader.TileMode) {
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        // Bodies are packaged with periodic seams, while other artwork can
        // use mirrored repeats to avoid discontinuous texture edges.
        val shader = BitmapShader(bitmap, xMode, yMode)
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val shape = Path()
    private val roofLine = Path()
    private val roomPath = Path()
    private val terrainClip = Path()
    private val detailPath = Path()
    private val roofShade = LinearGradient(0f, 0f, 0f, 1f,
        intArrayOf(0x590e1620, 0x260e1620, 0x000e1620),
        floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    private var wall: Texture? = null
    private val roomGrade = LightingColorFilter(0xffc4c8c9.toInt(), 0x00040608)
    private val roomStops = intArrayOf(0x00ffffff, 0x1affffff, 0x80ffffff.toInt(),
        0xe5ffffff.toInt(), 0xffffffff.toInt(), 0xffffffff.toInt(),
        0xe5ffffff.toInt(), 0x80ffffff.toInt(), 0x1affffff, 0x00ffffff)
    private val roomPositions = FloatArray(roomStops.size)
    private val matrix = Matrix()
    private var hazardStyle = HazardStyle.FOREST
    private var material = Material.FOREST
    private var loaded: Backdrop? = null
    private var sampled = false
    private var body: Texture? = null
    private var deepBody: Texture? = null
    private var rim: Texture? = null
    private var curvedRim: Texture? = null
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
        hazardStyle = HazardStyle.valueOf(material.name)
        body = null
        deepBody = null
        rim = null
        curvedRim = null
        edge = null
        wall = null
        if (reloadCommon) {
            water = null; lava = null; pit = null; metal = null
            water = load(R.drawable.mat_water, low)
            lava = load(R.drawable.mat_lava, low)
            pit = load(R.drawable.mat_pit, low)
            metal = load(R.drawable.mat_metal, low)
        }
        body = load(material.body, low, Shader.TileMode.REPEAT, xMode = Shader.TileMode.REPEAT)
        // Reuse the already decoded pixels at a different scale/phase for
        // deeper strata. This costs only a shader, not another bitmap.
        deepBody = body?.let { Texture(it.bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
        rim = load(material.rim, low, Shader.TileMode.CLAMP)
        curvedRim = rim?.let { Texture(it.bitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR) }
        edge = load(material.edge, low, Shader.TileMode.CLAMP, alpha = true)
        wall = load(material.tunnel, low, Shader.TileMode.MIRROR)
        loaded = scene
        sampled = low
    }

    fun clear() {
        paint.shader = null
        body = null; deepBody = null; rim = null; curvedRim = null; edge = null; wall = null; water = null; lava = null; pit = null; metal = null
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
        place(deepBody, ts * 10.6f, ts * 10.6f, -camera + ts * 3.1f, ts * 2.5f)
        place(curvedRim, ts * 2.4f, ts * .80f, -camera, 0f)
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

    private fun roomTop(x: Float, roof: TunnelLayout?, flatTop: Float): Float =
        roof?.surface(x) ?: flatTop

    /** The backdrop follows the real passage ceiling, not a fictitious
     * diagonal from the deck to the floor. At open ends a short alpha
     * transition reveals the unchanged outdoor scenery through the opening. */
    private fun drawRoom(c: Canvas, left: Float, right: Float, flatTop: Float,
                         roof: TunnelLayout?, ground: CurvedTerrain,
                         width: Float, viewTop: Float, viewBottom: Float) {
        val sx = left * ts - camera
        val ex = right * ts - camera
        if (ex < -ts || sx > width + ts || right-left < 2f) return
        val lo = maxOf(left, (camera - ts) / ts)
        val hi = minOf(right - .001f, (camera + width + ts) / ts)
        if (hi <= lo) return
        val count = kotlin.math.ceil((hi-lo) / CurveSamples.STEP).toInt().coerceAtLeast(1)
        var top = Float.POSITIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        roomPath.rewind()
        for (i in 0..count) {
            val xx = lo + (hi-lo)*i/count
            val floor = ground.surface(xx)
            if (!floor.isFinite()) return
            // The wall meets the actual underside even in deep valleys.
            // A tiny overlap is hidden by the roof/deck drawn above it.
            val yy = (roomTop(xx, roof, flatTop)-.045f).coerceAtMost(floor-.04f)
            top = minOf(top, yy)
            bottom = maxOf(bottom, floor)
            if (i == 0) roomPath.moveTo(xx*ts-camera, yy*ts)
            else roomPath.lineTo(xx*ts-camera, yy*ts)
        }
        for (i in count downTo 0) {
            val xx = lo+(hi-lo)*i/count
            roomPath.lineTo(xx*ts-camera,(ground.surface(xx)+.05f)*ts)
        }
        roomPath.close()
        if (top*ts > viewBottom || bottom*ts < viewTop) return
        // Stable wall scale and phase, independent of scrolling/culling.
        // MIRROR vertically avoids the stretched last-row stripe from CLAMP.
        val mid = (left+right)*.5f
        val anchor = roomTop(mid, roof, flatTop)
        val wallH = ts*(ground.surface(mid)-anchor).coerceIn(5.5f,9f)
        place(wall, wallH*2.25f, wallH, sx, anchor*ts)
        // Smooth entrance/exit dissolve on the exact room silhouette. One
        // draw, no hard strips, no offscreen full-screen layer. The wider
        // fade at rock shoulders blends the tall roof into the exterior.
        val fade = minOf(.30f, (if (roof != null) 5.0f else 2.2f)/(right-left))
        roomPositions[0] = 0f
        roomPositions[1] = fade*.2f
        roomPositions[2] = fade*.5f
        roomPositions[3] = fade*.8f
        roomPositions[4] = fade
        roomPositions[5] = 1f-fade
        roomPositions[6] = 1f-fade*.8f
        roomPositions[7] = 1f-fade*.5f
        roomPositions[8] = 1f-fade*.2f
        roomPositions[9] = 1f
        val mask = LinearGradient(sx,0f,ex,0f,roomStops,roomPositions,Shader.TileMode.CLAMP)
        val texture = wall
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.alpha = 255
        if (texture != null) {
            paint.shader = ComposeShader(texture.shader, mask, PorterDuff.Mode.DST_IN)
            paint.colorFilter = roomGrade
        } else {
            val colors = IntArray(roomStops.size) { (roomStops[it] and 0xff000000.toInt()) or
                (material.base and 0x00ffffff) }
            paint.shader = LinearGradient(sx,0f,ex,0f,colors,roomPositions,Shader.TileMode.CLAMP)
        }
        c.drawPath(roomPath, paint)
        paint.colorFilter = null
        paint.shader = null
    }

    /**
     * Details on SOLID terrain only: exposed roots, sediment seams,
     * stone joints, fractured slate and structural panels. Everything is
     * clipped to the exact fill silhouette; no accidental walkable ledges.
     * Decorations are world-anchored and culled to the view.
     */
    private fun drawFaceDetails(c: Canvas, clip: Path, first: Float, last: Float,
                                width: Float, viewTop: Float, viewBottom: Float,
                                ceiling: Boolean, sample: (Float) -> Float) {
        val start = maxOf(first+.35f,(camera-ts)/ts)
        val end = minOf(last-.25f,(camera+width+ts)/ts)
        if (end <= start) return
        val direction = if (ceiling) -1f else 1f
        val pitch = if (material == Material.CITY || material == Material.ROOFTOP) 3.15f else 2.65f
        c.save()
        c.clipPath(clip)
        var n = kotlin.math.floor(start/pitch).toInt()
        while (n*pitch < end) {
            val xx = n*pitch+.35f
            n++
            if (xx < start || xx >= end) continue
            val surface = sample(xx)
            if (!surface.isFinite()) continue
            val x = xx*ts-camera
            val y = (surface+direction*.95f)*ts
            if (y < viewTop-ts*7f || y > viewBottom+ts*7f) continue
            c.save()
            c.translate(x,y)
            c.scale(ts,ts*direction)
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            when (material) {
                Material.FOREST -> {
                    // Tapered roots with branching fibres and moss highlights.
                    detailPath.rewind()
                    detailPath.moveTo(-.35f,-.8f)
                    detailPath.cubicTo(.28f,.2f,-.6f,1.45f,.5f,2.75f)
                    detailPath.cubicTo(-.15f,2.0f,-.84f,1.0f,-.55f,.15f)
                    detailPath.close()
                    solid(0x88402c23.toInt());c.drawPath(detailPath,paint)
                    solid(0x806b5438.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=.075f
                    c.drawPath(detailPath,paint)
                    c.drawLine(-.36f,.9f,-1.04f,1.7f,paint)
                    c.drawLine(-.12f,1.55f,.75f,2.1f,paint)
                    solid(0x807b9452.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=.065f
                    c.drawLine(-.33f,-.15f,-.38f,.65f,paint)
                }
                Material.ISLAND -> {
                    // Compact sediment bands and embedded shell fossils.
                    for (j in 0..2) {
                        val yy=.40f+j*.69f
                        detailPath.rewind();detailPath.moveTo(-1.40f,yy)
                        detailPath.quadTo(-.2f,yy-.33f,1.35f,yy+.12f)
                        solid(if (j==1) 0x788c7451 else 0x66cabb91)
                        paint.style=Paint.Style.STROKE;paint.strokeWidth=if(j==1).20f else .08f
                        c.drawPath(detailPath,paint)
                    }
                    solid(0x99ded1af.toInt())
                    paint.style=Paint.Style.STROKE;paint.strokeWidth=.055f
                    c.drawOval(-.27f,1.14f,.25f,1.50f,paint)
                    for(j in 0..3)c.drawLine(-.02f,1.48f,-.22f+j*.13f,1.20f,paint)
                }
                Material.VILLAGE -> {
                    // Buried retaining masonry and worn mortar, not platforms.
                    for (j in 0..3) {
                        val yy=j*.63f
                        solid(0x76382c21);paint.style=Paint.Style.STROKE;paint.strokeWidth=.07f
                        c.drawLine(-1.34f,yy,1.34f,yy,paint)
                        val joint=if(j%2==0) -.35f else .5f
                        c.drawLine(joint,yy,joint,yy+.63f,paint)
                        solid(0x72d1ba8f);paint.style=Paint.Style.STROKE;paint.strokeWidth=.025f
                        c.drawLine(-1.34f,yy+.055f,1.34f,yy+.055f,paint)
                    }
                }
                Material.MOUNTAIN -> {
                    // Angular rock strata and mineral fractures.
                    for(j in 0..2) {
                        val yy=j*.87f
                        detailPath.rewind();detailPath.moveTo(-1.35f,yy+.26f)
                        detailPath.lineTo(-.6f,yy-.18f)
                        detailPath.lineTo(.23f,yy+.14f)
                        detailPath.lineTo(1.35f,yy-.36f)
                        solid(0x9b293743.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=.15f
                        c.drawPath(detailPath,paint)
                        solid(0x82b9d4dc.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=.035f
                        c.drawPath(detailPath,paint)
                    }
                    solid(0x907babc0.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=.052f
                    c.drawLine(.15f,.1f,-.45f,1.2f,paint);c.drawLine(-.45f,1.2f,.25f,2.2f,paint)
                }
                Material.CITY, Material.ROOFTOP -> {
                    // Recessed concrete/steel panel seams, bracing and bolts.
                    val steel=material==Material.ROOFTOP
                    solid(if(steel) 0x663d4f5c else 0x51434a4d)
                    c.drawRoundRect(-1.43f,.12f,1.43f,2.65f,.13f,.13f,paint)
                    solid(0x9c17252b.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=.09f
                    c.drawRoundRect(-1.43f,.12f,1.43f,2.65f,.13f,.13f,paint)
                    c.drawLine(-1.3f,2.0f,1.3f,2.0f,paint)
                    solid(if(steel) 0x8d6c98a4.toInt() else 0x888c9696.toInt())
                    for (bx in floatArrayOf(-1.22f,1.22f)) {
                        c.drawCircle(bx,.33f,.07f,paint);c.drawCircle(bx,2.43f,.07f,paint)
                    }
                    solid(0x7a151f27)
                    c.drawRoundRect(-.48f,.60f,.48f,1.58f,.07f,.07f,paint)
                    solid(0x856a7d80.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=.06f
                    for(j in 0..4)c.drawLine(-.38f,.74f+j*.16f,.38f,.74f+j*.16f,paint)
                }
            }
            c.restore()
        }
        c.restore()
        paint.style=Paint.Style.FILL
        paint.shader=null
    }

    /** The recessed room ends at integrated material shoulders near each actual roof
     * shoulder, rather than a rectangular cave texture fading into daylight. */
    fun drawTunnels(c: Canvas, layout: TunnelLayout, ground: CurvedTerrain,
                    width: Float, viewTop: Float, viewBottom: Float) {
        for (span in layout.spans) {
            val left = span.left * ts - camera
            val right = span.right * ts - camera
            if (right < -ts || left > width + ts) continue
            drawRoom(c, span.left, span.right, 0f,
                layout, ground, width, viewTop, viewBottom)

            roofLine.rewind()
            roofLine.moveTo(left, layout.depth[span.first] * ts)
            shape.rewind()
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
            fill(body, material.base)
            c.drawPath(shape, paint)
            matrix.setScale(1f, maxOf(ts, span.maxDepth * ts))
            roofShade.setLocalMatrix(matrix)
            paint.color = Color.WHITE
            paint.shader = roofShade
            c.drawPath(shape, paint)
            drawFaceDetails(c, shape, span.left, span.right, width, viewTop, viewBottom, true) { layout.surface(it) }
            // Continuous rock/metal rim with no black join beneath it.
            fill(body, material.base)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * .19f
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = Paint.Cap.ROUND
            c.drawPath(roofLine, paint)
            solid((material.cap and 0x00ffffff) or 0x93000000.toInt())
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = ts * .085f
            c.drawPath(roofLine, paint)
            paint.style = Paint.Style.FILL
        }
    }

    /** A real room under a bridge: the artwork starts at the deck underside
     * and follows the deep rolling valley rather than a flat floor rectangle. */
    fun drawSplitPassages(c: Canvas, spans: List<DeckRoom>, ground: CurvedTerrain,
                          width: Float, viewTop: Float, viewBottom: Float) {
        val engineered = material == Material.CITY || material == Material.ROOFTOP
        val deckDepth = if (engineered) .38f else .62f
        for (span in spans) {
            // Round deck caps taper inward, so their wall starts/ends
            // a little inside the visible physical ends as well.
            val inset = minOf(.65f, (span.right-span.left)*.16f)
            drawRoom(c, span.left+inset, span.right-inset, span.top + deckDepth,
                null, ground, width, viewTop, viewBottom)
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
            var under = bottom + ts * 2f
            for (i in first..last) under = maxOf(under, (ground.height[i] + 3f) * ts)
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
            terrainClip.set(shape)
            // Deeper terrain has a different texture phase and a winding
            // mineral/structural layer. This follows the landscape rather
            // than stamping uniform rectangles under the surface.
            shape.rewind()
            val engineered = material == Material.CITY || material == Material.ROOFTOP
            for (i in first..last) {
                val world = i * CurveSamples.STEP
                val z = if (engineered) 1.15f + .16f * sin(world * .55f)
                    else 1.25f + .36f * sin(world * .49f) + .18f * sin(world * 1.16f)
                val xx = i * step - camera
                val yy = (ground.height[i] + z) * ts
                if (i == first) shape.moveTo(xx, yy) else shape.lineTo(xx, yy)
            }
            shape.lineTo(rx, under)
            shape.lineTo(lx, under)
            shape.close()
            fill(deepBody, material.base)
            c.drawPath(shape, paint)
            solid(0x260c1820)
            c.drawPath(shape, paint)
            // A gentle irregular seam supplies depth without adding objects
            // or per-tile bitmaps; it is not a walkable surface.
            if (!low) {
                detailPath.rewind()
                for (i in first..last) {
                    val world = i * CurveSamples.STEP
                    val z = if (engineered) 1.15f + .16f * sin(world * .55f)
                        else 1.25f + .36f * sin(world * .49f) + .18f * sin(world * 1.16f)
                    val xx = i * step - camera
                    val yy = (ground.height[i] + z) * ts
                    if (i == first) detailPath.moveTo(xx, yy) else detailPath.lineTo(xx, yy)
                }
                solid((material.cap and 0x00ffffff) or 0x46000000)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = ts * .085f
                paint.strokeJoin = Paint.Join.ROUND
                c.drawPath(detailPath, paint)
                paint.style = Paint.Style.FILL
            }
            drawFaceDetails(c, terrainClip, span.first*CurveSamples.STEP, span.last*CurveSamples.STEP,
                width, bottom-ts*12f, bottom, false) { ground.surface(it) }
            // A second narrow polygon follows the same sampled contour.
            // Unlike clipping/stroking a whole bitmap, it stays inexpensive.
            shape.rewind()
            shape.moveTo(lx, ground.height[first] * ts)
            for (i in first + 1..last)
                shape.lineTo(i * step - camera, ground.height[i] * ts)
            for (i in last downTo first)
                shape.lineTo(i * step - camera, (ground.height[i] + .18f) * ts)
            shape.close()
            // A world-anchored textured skin instead of a flat coloured ribbon.
            // Share the existing rim bitmap; no new texture allocations.
            fill(curvedRim, material.cap)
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
        val lip = minOf(ts * 0.72f, (r-l)*0.22f)
        val engineered = material == Material.CITY || material == Material.ROOFTOP
        val depth = ts * (if (engineered) .38f else .62f)
        val lowerL = l + (if (leftEnd) lip else 0f)
        val lowerR = r - (if (rightEnd) lip else 0f)
        shape.rewind()
        shape.moveTo(l, t)
        shape.lineTo(r, t)
        if (rightEnd) shape.cubicTo(r, t + depth * .35f, lowerR + lip * .2f, t + depth, lowerR, t + depth)
        else shape.lineTo(r, t + depth)
        // Constant underside keeps the same silhouette even while the
        // camera clips a longer strip. Rounded ends belong only to real ends.
        shape.lineTo(lowerL, t + depth)
        if (leftEnd) shape.cubicTo(lowerL - lip * .2f, t + depth, l, t + depth * .35f, l, t)
        else shape.lineTo(l, t)
        shape.close()
        fill(if (engineered) metal else body, material.base)
        c.drawPath(shape, paint)
        c.save()
        c.clipPath(shape)
        // Vary the actual walkable deck by chapter, not just its background.
        // Detail is clipped to the existing collision-matched silhouette;
        // decoration cannot add invisible supports or new hit areas.
        drawDeckCladding(c, l, t, r, depth, engineered)
        flatRim(c, l, t, r, ts * .10f)
        c.restore()
        solid((material.accent and 0x00ffffff) or 0x99000000.toInt())
        c.drawLine(l + (if (leftEnd) lip * .2f else 0f), t + ts * .115f,
            r - (if (rightEnd) lip * .2f else 0f), t + ts * .115f, paint)
        if (!low && engineered) {
            solid(0xffd0dbe1.toInt())
            var xx = l + ts * 0.5f
            while (xx < r - ts * 0.2f) {
                c.drawCircle(xx, t + ts * 0.23f, ts * 0.026f, paint)
                xx += ts
            }
        }
    }

    private fun drawDeckCladding(c: Canvas, l: Float, t: Float, r: Float,
                                 depth: Float, engineered: Boolean) {
        val top = t + ts * .10f
        val bottom = t + depth
        // The same tessellation phase is used when camera culling truncates
        // a long strip, preventing seams from sliding across the bridge.
        val cell = ts * (if (engineered) .75f else .65f)
        var x = kotlin.math.floor((l + camera) / cell) * cell - camera
        when (material) {
            Material.FOREST, Material.ISLAND -> {
                // Old rootwood and salt-worn planks, braced on the underside.
                solid(if (material == Material.FOREST) 0xc64d3826.toInt() else 0xc6896546.toInt())
                c.drawRect(l, top, r, bottom, paint)
                while (x < r) {
                    solid(if (material == Material.FOREST) 0xa3a18259.toInt() else 0xadd7b57d.toInt())
                    c.drawRect(x + ts * .045f, top, x + cell - ts * .055f, top + depth * .42f, paint)
                    if (!low) {
                        solid(0x9736261b.toInt())
                        paint.strokeWidth = ts * .032f
                        c.drawLine(x + cell * .22f, bottom, x + cell * .77f, top, paint)
                    }
                    x += cell
                }
            }
            Material.VILLAGE -> {
                // Weathered stone bridge voussoirs and an even tread.
                while (x < r) {
                    solid(0x82795e45.toInt())
                    c.drawRect(x + ts * .025f, top, x + cell - ts * .035f, bottom, paint)
                    if (!low) {
                        solid(0x9cddbc8c.toInt())
                        paint.strokeWidth = ts * .035f
                        c.drawLine(x + cell * .10f, top + ts * .06f, x + cell * .85f, top + ts * .06f, paint)
                    }
                    x += cell
                }
            }
            Material.MOUNTAIN -> {
                // An icy ledge with clear frosted tread and crystal facets.
                solid(0x657ca8cd.toInt())
                c.drawRect(l, top, r, bottom, paint)
                if (!low) while (x < r) {
                    solid(0x82d4f4ff.toInt())
                    paint.strokeWidth = ts * .025f
                    c.drawLine(x + cell * .12f, top, x + cell * .45f, bottom, paint)
                    x += cell
                }
            }
            Material.CITY, Material.ROOFTOP -> {
                // Steel beam / skybridge lattice, with no posts obstructing
                // the visible lower route or hiding collectibles.
                solid(0x99131f2d.toInt())
                c.drawRect(l, top + depth * .26f, r, bottom, paint)
                while (x < r) {
                    solid(if (material == Material.CITY) 0xb7aeb6be.toInt() else 0xb083d9e8.toInt())
                    paint.strokeWidth = ts * .038f
                    c.drawLine(x, bottom - ts * .03f, x + cell * .5f, top, paint)
                    c.drawLine(x + cell * .5f, top, x + cell, bottom - ts * .03f, paint)
                    x += cell
                }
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

    /** Themed cladding and details stay inside the original tooth envelope. */
    fun drawSpikes(c: Canvas, l: Float, t: Float, down: Boolean) {
        val style = hazardStyle
        val baseTop = t + (if (down) 0f else ts * 0.85f)
        val baseBottom = t + (if (down) ts * 0.15f else ts)
        solid(style.shadow)
        c.drawRoundRect(l + ts * 0.05f, baseTop, l + ts * 0.95f, baseBottom,
            ts * 0.027f, ts * 0.027f, paint)
        solid(style.mount)
        c.drawRect(l + ts * 0.08f, baseTop + ts * 0.027f, l + ts * 0.92f, baseBottom - ts * 0.032f, paint)
        solid(style.accent)
        c.drawRect(l + ts * 0.09f, baseTop + ts * 0.054f, l + ts * 0.91f, baseTop + ts * 0.078f, paint)

        val sw = ts * HazardGeometry.SPIKE_WIDTH
        val origin = l + ts * HazardGeometry.SPIKE_FIRST
        val base = t + ts * (if (down) 1f - HazardGeometry.SPIKE_BASE else HazardGeometry.SPIKE_BASE)
        val tip = t + ts * (if (down) 1f - HazardGeometry.SPIKE_TIP else HazardGeometry.SPIKE_TIP)
        shape.reset()
        detailPath.reset()
        for (i in 0..2) {
            val sx = origin + i * sw
            shape.moveTo(sx, base)
            shape.lineTo(sx + sw / 2f, tip)
            shape.lineTo(sx + sw, base)
            shape.close()
            detailPath.moveTo(sx, base)
            detailPath.lineTo(sx + sw / 2f, tip)
            detailPath.lineTo(sx + sw * 0.50f, base)
            detailPath.close()
        }
        solid(style.shadow)
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = maxOf(1.5f, ts * 0.052f)
        c.drawPath(shape, paint)
        solid(style.spikeBody)
        c.drawPath(shape, paint)
        solid(style.spikeFace)
        c.drawPath(detailPath, paint)
        solid(style.edge)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(0.85f, ts * 0.021f)
        c.drawPath(shape, paint)
        paint.style = Paint.Style.FILL
        for (i in 0..2) drawToothDetail(c, style, origin + (i + 0.5f) * sw, sw, base, tip)
    }

    private fun drawToothDetail(c: Canvas, style: HazardStyle, x: Float, width: Float, base: Float, tip: Float) {
        val h = tip - base
        solid(style.accent)
        paint.strokeWidth = maxOf(0.75f, ts * 0.018f)
        when (style) {
            HazardStyle.FOREST -> {
                c.drawLine(x - width * .21f, base + h * .18f, x + width * .14f, base + h * .47f, paint)
                c.drawLine(x - width * .13f, base + h * .44f, x + width * .08f, base + h * .66f, paint)
            }
            HazardStyle.ISLAND -> {
                c.drawCircle(x + width * .19f, base + h * .20f, width * .080f, paint)
                c.drawCircle(x + width * .07f, base + h * .43f, width * .064f, paint)
                c.drawCircle(x - width * .08f, base + h * .28f, width * .047f, paint)
            }
            HazardStyle.VILLAGE -> {
                c.drawCircle(x, base + h * .20f, width * .115f, paint)
                c.drawLine(x + width * .15f, base + h * .17f, x + width * .06f, base + h * .60f, paint)
            }
            HazardStyle.MOUNTAIN -> {
                c.drawLine(x - width * .08f, base + h * .13f, x + width * .09f, base + h * .39f, paint)
                c.drawLine(x + width * .09f, base + h * .39f, x, base + h * .70f, paint)
            }
            HazardStyle.CITY -> {
                c.drawLine(x - width * .28f, base + h * .22f, x + width * .28f, base + h * .22f, paint)
                c.drawLine(x - width * .20f, base + h * .36f, x + width * .20f, base + h * .36f, paint)
            }
            HazardStyle.ROOFTOP -> {
                c.drawLine(x - width * .20f, base + h * .20f, x + width * .12f, base + h * .43f, paint)
                c.drawLine(x + width * .12f, base + h * .43f, x - width * .10f, base + h * .48f, paint)
                c.drawLine(x - width * .10f, base + h * .48f, x + width * .02f, base + h * .75f, paint)
            }
        }
    }

    fun drawSaw(c: Canvas, sawPath: Path, col: Int, l: Float, t: Float, time: Float) {
        val style = hazardStyle
        val cx = l + ts * HazardGeometry.SAW_X
        val cy = t + ts * HazardGeometry.SAW_Y
        val r = ts * HazardGeometry.SAW_ART_RADIUS
        solid(style.shadow)
        c.drawRect(cx - ts * .12f, cy, cx + ts * .12f, t + ts, paint)
        solid(style.mount)
        c.drawRect(cx - ts * .07f, cy, cx + ts * .07f, t + ts, paint)
        c.save()
        c.translate(cx, cy)
        if (!low) c.rotate(time * 180f + col * 29f)
        c.scale(r, r)
        solid(style.shadow)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .15f
        paint.strokeJoin = Paint.Join.ROUND
        c.drawPath(sawPath, paint)
        solid(style.blade)
        if (!low) paint.shader = style.bladeShade
        c.drawPath(sawPath, paint)
        solid(style.edge)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .06f
        c.drawPath(sawPath, paint)
        solid(style.bladeDark)
        c.drawCircle(0f, 0f, .59f, paint)
        drawSawFace(c, style)
        solid(style.edge)
        c.drawCircle(0f, 0f, .19f, paint)
        solid(style.shadow)
        c.drawCircle(0f, 0f, .08f, paint)
        c.restore()
    }

    /** Inset, repeated inlay; the outer teeth always remain the damage cue. */
    private fun drawSawFace(c: Canvas, style: HazardStyle) {
        val spokes = when (style) {
            HazardStyle.FOREST, HazardStyle.VILLAGE -> 4
            HazardStyle.ISLAND, HazardStyle.CITY -> 6
            HazardStyle.MOUNTAIN, HazardStyle.ROOFTOP -> 3
        }
        c.save()
        solid(style.accent)
        for (i in 0 until spokes) {
            when (style) {
                HazardStyle.FOREST -> c.drawOval(-.095f, -.55f, .095f, -.24f, paint)
                HazardStyle.ISLAND -> {
                    paint.strokeWidth = .052f
                    c.drawLine(-.05f, -.25f, .12f, -.52f, paint)
                    c.drawCircle(.12f, -.52f, .045f, paint)
                }
                HazardStyle.VILLAGE -> {
                    c.drawRect(-.07f, -.48f, .07f, -.21f, paint)
                    c.drawCircle(0f, -.48f, .085f, paint)
                }
                HazardStyle.MOUNTAIN -> {
                    detailPath.reset()
                    detailPath.moveTo(0f, -.57f)
                    detailPath.lineTo(.15f, -.36f)
                    detailPath.lineTo(0f, -.22f)
                    detailPath.lineTo(-.15f, -.36f)
                    detailPath.close()
                    c.drawPath(detailPath, paint)
                }
                HazardStyle.CITY -> c.drawCircle(0f, -.45f, .075f, paint)
                HazardStyle.ROOFTOP -> {
                    detailPath.reset()
                    detailPath.moveTo(-.22f, -.48f)
                    detailPath.quadTo(.15f, -.54f, .28f, -.24f)
                    detailPath.quadTo(.04f, -.34f, 0f, -.18f)
                    detailPath.close()
                    c.drawPath(detailPath, paint)
                }
            }
            c.rotate(360f / spokes)
        }
        c.restore()
    }

    /** Physical-looking floor debris and hanging structural loads. The
     * visible core matches HazardGeometry.hitsBarrier in tile units. */
    fun drawBarrier(c: Canvas, l: Float, t: Float, hanging: Boolean) {
        c.save();c.translate(l,t);c.scale(ts,ts)
        val style=hazardStyle
        val top=if(hanging) 0f else .65f
        val bottom=if(hanging) .84f else 1f
        solid(style.shadow);c.drawRoundRect(.06f,top,.94f,bottom,.045f,.045f,paint)
        solid(style.mount);c.drawRect(.08f,top+.055f,.92f,bottom-.045f,paint)
        val metalWorld=material==Material.CITY||material==Material.ROOFTOP
        if(hanging) {
            // Suspended load with a visible fastening beam and warning edge.
            solid(style.bladeDark);c.drawRect(.09f,.10f,.91f,.66f,paint)
            solid(style.blade);c.drawRect(.15f,.17f,.85f,.61f,paint)
            solid(style.shadow);c.drawRect(.08f,.68f,.92f,.84f,paint)
            solid(style.accent);c.drawRect(.10f,.72f,.90f,.78f,paint)
            solid(style.edge)
            c.drawCircle(.22f,.25f,.048f,paint);c.drawCircle(.78f,.25f,.048f,paint)
            for(j in 0..2) {
                solid(style.bladeDark);c.drawRect(.27f+j*.15f,.31f,.31f+j*.15f,.54f,paint)
            }
        } else {
            // Three interlocked pieces of rubble, thorn timber or metal scrap.
            for(j in 0..2) {
                val a=.08f+j*.28f
                shape.rewind();shape.moveTo(a,.91f);shape.lineTo(a+.045f,.73f)
                shape.lineTo(a+.15f,.65f);shape.lineTo(a+.28f,.78f)
                shape.lineTo(a+.28f,.95f);shape.close()
                solid(if(metalWorld) style.blade else style.spikeBody);c.drawPath(shape,paint)
                solid(style.edge);paint.style=Paint.Style.STROKE;paint.strokeWidth=.025f
                c.drawLine(a+.05f,.74f,a+.15f,.67f,paint)
            }
            solid(style.accent);c.drawRect(.08f,.93f,.92f,.97f,paint)
        }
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
