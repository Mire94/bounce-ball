package com.mire.bounce

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal enum class MenuButtonKind { PLAY, LEVELS, SETTINGS, SKINS, QUIT, BACK, OPTION, LEVEL, RESTART, DANGER }

/** Original, lightweight illustrated menu. Its landscape is rasterized once per layout. */
internal class MenuArt(private val spiritArt: SpiritArt, private val resources: Resources) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val optionParts = HashMap<String, Pair<String, String>>()
    private val path = Path()
    private val rect = RectF()
    private val heavy = Typeface.create("sans-serif-black", Typeface.BOLD)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val navy = Color.rgb(8, 17, 27)
    private val panel = Color.rgb(20, 36, 49)
    private val border = Color.rgb(49, 77, 91)
    private val ivory = Color.rgb(236, 248, 255)
    private val muted = Color.rgb(167, 193, 205)
    private val coral = Color.rgb(255, 119, 92)
    private val azure = Color.rgb(117, 227, 247)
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
    private var heroAttempted = false
    private val chapterArt = arrayOfNulls<Bitmap>(CHAPTERS.size)
    private val chapterAttempted = BooleanArray(CHAPTERS.size)
    private val chapterRanges = Array(CHAPTERS.size) { i ->
        "Levels ${i * LEVELS_PER_CHAPTER + 1}–${(i + 1) * LEVELS_PER_CHAPTER}"
    }
    private val chapterProgress = Array(CHAPTERS.size) { "" }
    private var chapterProgressUnlocked = -1
    private val stageNumbers = Array(LEVELS.size) { (it + 1).toString() }
    private val stageNames = Array(LEVELS.size) { i ->
        val name = LEVELS[i].name
        val split = name.lastIndexOf(' ')
        if (split > 0) arrayOf(name.substring(0, split), name.substring(split + 1)) else arrayOf(name, "")
    }
    private val backgroundShade = LinearGradient(0f, 0f, 1f, 1f,
        intArrayOf(0xff08111b.toInt(), 0xff122835.toInt(), 0xff08141f.toInt()),
        floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
    private val artScrim = LinearGradient(0f, 0f, 0f, 1f,
        intArrayOf(0x00081224, 0x24081224, 0xee081224.toInt()),
        floatArrayOf(0f, 0.33f, 1f), Shader.TileMode.CLAMP)
    private val homeShade = LinearGradient(0f, 0f, 1f, 0f,
        intArrayOf(0xff08111b.toInt(), 0xf008111b.toInt(), 0x9008111b.toInt(), 0x1808111b),
        floatArrayOf(0f, .33f, .53f, 1f), Shader.TileMode.CLAMP)
    private val spiritGlow = RadialGradient(0f, 0f, 1f,
        intArrayOf(0x8032baff.toInt(), 0x3032a6ff, 0x0032a6ff),
        floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP)
    private val skinGlows = BallSkin.ALL.map { skin ->
        if (skin == BallSkin.BLUE_SPIRIT) spiritGlow else {
            val rgb = skin.accent and 0x00ffffff
            RadialGradient(0f, 0f, 1f, intArrayOf(rgb or 0x80000000.toInt(), rgb or 0x30000000, rgb),
                floatArrayOf(0f, .42f, 1f), Shader.TileMode.CLAMP)
        }
    }

    private var lastRings = -1
    private var lastRingTotal = -1
    private var ringText = ""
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

    private fun updateProgress(unlocked: Int, total: Int) {
        if (unlocked != lastUnlocked || total != lastTotal) {
            lastUnlocked = unlocked
            lastTotal = total
            unlockedText = "$unlocked / $total"
            sectionUnlockedText = "$unlockedText unlocked"
        }
    }

    fun drawHome(c: Canvas, frame: MenuLayout, collected: Int, ringTotal: Int, unlocked: Int, total: Int, time: Float, low: Boolean, equipped: BallSkin) {
        drawBackground(c)
        val landscape = frame.safe.width >= frame.safe.height * 1.25f
        drawHero(c, frame.hero, time, low, equipped, landscape)
        val t = frame.title
        text(c, "Bounce", t.left, t.top + t.height * .27f, t.height * .48f, t.width, ivory, true)
        text(c, "Spirit", t.left, t.top + t.height * .74f, t.height * .55f, t.width, azure, true)
        updateProgress(unlocked, total)
        if (lastRings != collected || lastRingTotal != ringTotal) {
            lastRings = collected
            lastRingTotal = ringTotal
            ringText = "$collected / $ringTotal"
        }
        val p = frame.progress
        text(c, "Levels $unlockedText", p.left, p.top + p.height * .23f,
            p.height * .43f, p.width, muted)
        text(c, "Rings $ringText", p.left, p.top + p.height * .77f,
            p.height * .43f, p.width, gold)
        val credit = frame.credit
        text(c, "Made by Mire", credit.left, credit.cy, credit.height * .49f, credit.width, muted)
    }

    /** Smaller, text-only secondary actions keep the hero and Continue dominant. */
    fun drawUtility(c: Canvas, b: RectF, label: String) {
        val h = b.height()
        rounded(c, b.left, b.top, b.right, b.bottom, h * .20f, 0xb0152632.toInt())
        rim(c, b.left, b.top, b.right, b.bottom, h * .20f, border, max(1f, h * .013f))
        text(c, label, b.centerX(), b.centerY(), h * .32f, b.width() * .86f, ivory, false, Paint.Align.CENTER)
    }

    fun drawSection(c: Canvas, frame: MenuLayout, title: String, unlocked: Int = -1, total: Int = 0) {
        drawBackground(c)
        val s = frame.safe
        val titleWidth = if (unlocked >= 0) s.width * 0.58f else s.width
        text(c, title, s.left, s.top + s.height * 0.066f, s.height * 0.105f, titleWidth, ivory, true)
        if (unlocked >= 0) {
            updateProgress(unlocked, total)
            text(c, sectionUnlockedText, s.right, s.top + s.height * 0.075f,
                s.height * 0.038f, s.width * 0.37f, muted, align = Paint.Align.RIGHT)
        }
        flat(border)
        val y = s.top + s.height * 0.135f
        c.drawRect(s.left, y, s.right, y + max(1f, s.height * 0.004f), paint)
    }

    fun drawSkinSection(c: Canvas, frame: MenuLayout) {
        drawSection(c, frame, "Ball skins")
        val s = frame.safe
        text(c, "Collect every ring in a world to unlock its skin.", s.left,
            s.top + s.height * .177f, s.height * .040f, s.width, muted)
    }

    fun drawSkinCard(c: Canvas, b: RectF, skin: BallSkin, album: SkinAlbum, equipped: Boolean, overrideAccess: Boolean) {
        val h = b.height()
        val w = b.width()
        val radius = min(w, h) * .10f
        val earned = album.isUnlocked(skin)
        val unlocked = earned || overrideAccess
        val accent = if (unlocked) skin.accent else muted
        rounded(c, b.left, b.top, b.right, b.bottom, radius, if (unlocked) panel else navy)
        rim(c, b.left, b.top, b.right, b.bottom, radius, if (equipped) skin.accent else border,
            max(1f, h * (if (equipped) .022f else .008f)))
        val br = min(h * .34f, w * .205f)
        val bx = b.left + br + min(h, w) * .07f
        val by = b.centerY()
        // Show the real sprite even while locked. Never silently equip a preview.
        spiritArt.draw(c, bx, by, br, skin = skin)
        val x = bx + br + min(h, w) * .07f
        val right = b.right - min(h, w) * .07f
        val available = (right - x).coerceAtLeast(1f)
        text(c, skin.title, x, b.top + h * .23f, h * .17f, available, ivory, true)
        val world = if (skin == BallSkin.BLUE_SPIRIT) "Default skin" else CHAPTERS[skin.chapter].name
        text(c, world, x, b.top + h * .42f, h * .125f, available, skin.accent)
        if (skin != BallSkin.BLUE_SPIRIT) {
            text(c, album.ringLabel(skin), x, b.top + h * .61f, h * .12f, available, gold)
            val trackY = b.top + h * .72f
            val barH = h * .037f
            rounded(c, x, trackY, right, trackY + barH, barH * .5f, border)
            val fraction = album.fraction(skin)
            if (fraction > 0f) rounded(c, x, trackY, x + available * fraction, trackY + barH,
                barH * .5f, skin.accent)
        }
        val status = when {
            equipped && !earned -> "Equipped · Override"
            equipped -> "Equipped"
            earned -> "Tap to equip"
            overrideAccess -> "Override access"
            else -> "Locked"
        }
        text(c, status, x, b.top + h * (if (skin == BallSkin.BLUE_SPIRIT) .68f else .88f),
            h * .11f, available, accent, true)
    }

    fun drawPause(c: Canvas, layout: PauseLayout, level: String) {
        val p = layout.panel
        val t = layout.title
        val radius = p.height * .045f
        rounded(c, p.left, p.top + radius * .30f, p.right, p.bottom + radius * .30f,
            radius, Color.argb(100, 0, 0, 0))
        rounded(c, p.left, p.top, p.right, p.bottom, radius, 0xf508111b.toInt())
        rim(c, p.left, p.top, p.right, p.bottom, radius, border, max(1f, p.height * .004f))
        text(c, "Paused", t.cx, t.top + t.height * .36f,
            t.height * .55f, t.width * .90f, ivory, true, Paint.Align.CENTER)
        text(c, level, t.cx, t.top + t.height * .85f,
            t.height * .23f, t.width * .92f, muted, align = Paint.Align.CENTER)
    }

    fun drawResetConfirmation(c: Canvas, frame: MenuLayout) {
        drawSection(c, frame, "Reset progress?")
        val b = frame.safe
        text(c, "Erase unlocked levels, collected rings and skins?", b.cx,
            b.top + b.height * .32f, b.height * .065f, b.width * .90f, ivory, true, Paint.Align.CENTER)
        text(c, "You will return to Level 1. This cannot be undone.", b.cx,
            b.top + b.height * .43f, b.height * .047f, b.width * .90f, muted, align = Paint.Align.CENTER)
        text(c, "Your difficulty and other settings will be kept.", b.cx,
            b.top + b.height * .51f, b.height * .045f, b.width * .90f, muted, align = Paint.Align.CENTER)
    }

    fun drawDifficulty(c: Canvas, b: RectF, mode: Difficulty, selected: Boolean) {
        val h = b.height()
        val w = b.width()
        val radius = h * .14f
        val accent = when (mode) {
            Difficulty.EASY -> Color.rgb(139, 225, 170)
            Difficulty.NORMAL -> azure
            Difficulty.HARD -> gold
            Difficulty.HARDCORE -> coral
        }
        rounded(c, b.left, b.top, b.right, b.bottom, radius, panel)
        if (selected)
            rim(c, b.left, b.top, b.right, b.bottom, radius, accent, max(1f, h * .016f))
        // A small colored edge indicates the mode; the name and exact lives
        // remain readable even on the smallest screen.
        rounded(c, b.left + h * .13f, b.top + h * .19f,
            b.left + h * .17f, b.bottom - h * .19f, h * .02f, accent)
        val x = b.left + h * .26f
        val available = (w - h * .48f).coerceAtLeast(1f)
        text(c, mode.title, x, b.top + h * .35f, h * .30f, available, ivory, true)
        text(c, mode.description, x, b.top + h * .73f, h * .19f, available, accent)
    }

    fun drawButton(c: Canvas, b: RectF, label: String, kind: MenuButtonKind, enabled: Boolean, accent: Int) {
        val h = b.height()
        val w = b.width()
        val radius = h * 0.18f
        val primary = kind == MenuButtonKind.PLAY
        val quiet = kind == MenuButtonKind.QUIT || kind == MenuButtonKind.BACK
        val destructive = kind == MenuButtonKind.DANGER
        val fill = when {
            destructive -> Color.rgb(91, 41, 48)
            primary -> azure
            !enabled -> Color.rgb(18, 34, 45)
            quiet -> Color.rgb(13, 27, 38)
            else -> panel
        }
        val ink = if (destructive) Color.rgb(255, 206, 198) else if (primary) navy else if (enabled) ivory else Color.rgb(112, 139, 149)
        rounded(c, b.left, b.top, b.right, b.bottom, radius, fill)
        if (!primary) rim(c, b.left, b.top, b.right, b.bottom, radius, if (destructive) coral else border, max(1f, h * .012f))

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
            val parts = optionParts.getOrPut(label) { label.substringBefore(":") to label.substringAfter(": ", "") }
            val key = parts.first
            val value = parts.second
            val available = (w - h * .95f).coerceAtLeast(1f)
            text(c, key, b.left + h * .23f, b.centerY(), h * .32f, if (value == "ON" || value == "OFF") available * .90f else available * .52f, ivory)
            // The separate right-aligned value makes each setting readable
            // at a glance. Actual switches show toggle states; other values cycle.
            if (value == "ON" || value == "OFF") {
                val on = value == "ON"
                val right = b.right - h * .24f
                val left = right - h * .70f
                val cy = b.centerY()
                rounded(c, left, cy - h*.19f, right, cy + h*.19f, h*.19f, if (on) azure else border)
                flat(if (on) navy else muted)
                c.drawCircle(if (on) right-h*.19f else left+h*.19f, cy, h*.145f, paint)
            } else {
                text(c, value, b.right - h*.53f, b.centerY(), h*.29f,
                    available*.48f, azure, align = Paint.Align.RIGHT)
                icon(c, MenuButtonKind.OPTION, b.right-h*.25f, b.centerY(), h*.1f, muted)
            }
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
            MenuButtonKind.SKINS -> {
                paint.style = Paint.Style.STROKE
                c.drawCircle(x, y, s * .91f, paint)
                c.drawArc(x-s*.65f,y-s*.90f,x+s*.65f,y+s*.90f,-68f,170f,false,paint)
                c.drawLine(x-s*.70f,y+s*.38f,x+s*.73f,y-s*.29f,paint)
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
            MenuButtonKind.RESTART, MenuButtonKind.DANGER -> {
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

    private fun drawBackground(c: Canvas) {
        c.drawColor(navy)
        c.save()
        c.scale(lw.coerceAtLeast(1f), lh.coerceAtLeast(1f))
        flat(Color.WHITE)
        paint.shader = backgroundShade
        c.drawRect(0f, 0f, 1f, 1f, paint)
        paint.shader = null
        c.restore()
    }

    private fun decode(id: Int, sample: Int): Bitmap? = try {
        BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply {
            inScaled = false
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        })
    } catch (_: RuntimeException) { null }
      catch (_: OutOfMemoryError) { null }

    fun clearArtwork() {
        heroBitmap = null
        heroAttempted = false
        chapterArt.fill(null)
        chapterAttempted.fill(false)
    }

    private fun chapterImage(index: Int): Bitmap? {
        if (!chapterAttempted[index]) {
            chapterAttempted[index] = true
            chapterArt[index] = decode(CHAPTERS[index].backdrop.resourceId, 2)
        }
        return chapterArt[index]
    }

    private fun drawImage(c: Canvas, box: MenuBox, bitmap: Bitmap?, radius: Float, scrim: Boolean) {
        c.save()
        rect.set(box.left, box.top, box.right, box.bottom)
        path.rewind()
        path.addRoundRect(rect, radius, radius, Path.Direction.CW)
        c.clipPath(path)
        if (bitmap != null) {
            val scale = max(box.width / bitmap.width, box.height / bitmap.height)
            val bw = bitmap.width * scale
            val bh = bitmap.height * scale
            rect.set(box.cx - bw * 0.5f, box.cy - bh * 0.5f, box.cx + bw * 0.5f, box.cy + bh * 0.5f)
            c.drawBitmap(bitmap, null, rect, bitmapPaint)
        } else rounded(c, box.left, box.top, box.right, box.bottom, radius, panel)
        if (scrim) {
            c.save()
            c.translate(box.left, box.top)
            c.scale(box.width, box.height)
            flat(Color.WHITE)
            paint.shader = artScrim
            c.drawRect(0f, 0f, 1f, 1f, paint)
            paint.shader = null
            c.restore()
        }
        c.restore()
    }

    fun drawChapter(c: Canvas, b: MenuBox, index: Int, unlocked: Int) {
        if (chapterProgressUnlocked != unlocked) {
            chapterProgressUnlocked = unlocked
            for (i in CHAPTERS.indices) {
                val opened = (unlocked - i * LEVELS_PER_CHAPTER).coerceIn(0, LEVELS_PER_CHAPTER)
                chapterProgress[i] = "$opened / $LEVELS_PER_CHAPTER unlocked"
            }
        }
        val chapter = CHAPTERS[index]
        val h = b.height
        val w = b.width
        val radius = h * 0.075f
        drawImage(c, b, chapterImage(index), radius, true)
        val pad = h * 0.075f
        text(c, chapterRanges[index], b.left + pad, b.top + h * 0.57f, h * 0.11f, w - pad * 2f, chapter.accent, true)
        text(c, chapter.name, b.left + pad, b.top + h * 0.72f, h * 0.15f, w - pad * 2f, ivory, true)
        text(c, chapterProgress[index], b.left + pad, b.top + h * 0.88f, h * 0.105f, w - pad * 2f, muted)
        rim(c, b.left, b.top, b.right, b.bottom, radius, chapter.accent, max(1f, h * 0.012f))
    }

    fun drawChapterBanner(c: Canvas, box: MenuBox, index: Int) {
        val radius = box.height * 0.085f
        drawImage(c, box, chapterImage(index), radius, true)
        text(c, chapterRanges[index], box.left + box.height * 0.12f, box.bottom - box.height * 0.17f,
            box.height * 0.15f, box.width * 0.75f, CHAPTERS[index].accent, true)
        rim(c, box.left, box.top, box.right, box.bottom, radius, CHAPTERS[index].accent, max(1f, box.height * 0.012f))
    }

    fun drawStage(c: Canvas, b: RectF, index: Int, name: String, enabled: Boolean, latest: Boolean, ringLabel: String) {
        val accent = CHAPTERS[chapterOf(index)].accent
        val h = b.height()
        val w = b.width()
        val rad = h * 0.10f
        val ink = if (enabled) ivory else muted
        rounded(c, b.left, b.top, b.right, b.bottom, rad, if (enabled) panel else navy)
        rim(c, b.left, b.top, b.right, b.bottom, rad, if (latest) azure else if (enabled) accent else border,
            max(1f, h * (if (latest) 0.035f else 0.015f)))
        text(c, stageNumbers[index], b.centerX(), b.top + h * 0.28f, h * 0.38f, w * 0.86f,
            if (enabled) accent else muted, true, Paint.Align.CENTER)
        val names = stageNames[index]
        if (names[1].isEmpty()) {
            text(c, name, b.centerX(), b.top + h * 0.62f, h * 0.18f, w * 0.88f, ink, true, Paint.Align.CENTER)
        } else {
            text(c, names[0], b.centerX(), b.top + h * 0.55f, h * 0.15f, w * 0.88f, ink, true, Paint.Align.CENTER)
            text(c, names[1], b.centerX(), b.top + h * 0.72f, h * 0.15f, w * 0.88f, ink, true, Paint.Align.CENTER)
        }
        if (!enabled) text(c, "LOCKED", b.centerX(), b.top + h * 0.90f, h * 0.10f, w * 0.86f,
            muted, true, Paint.Align.CENTER)
        else {
            val color = if (latest) azure else Color.rgb(255, 218, 120)
            text(c, ringLabel, b.centerX(), b.top + h * 0.90f, h * 0.13f, w * 0.86f,
                color, true, Paint.Align.CENTER)
        }
    }

    private fun drawHero(c: Canvas, box: MenuBox, time: Float, low: Boolean, equipped: BallSkin, landscape: Boolean) {
        if (!heroAttempted) {
            heroAttempted = true
            heroBitmap = decode(R.drawable.menu_moonlit, if (low) 2 else 1)
        }
        val radius = box.height * 0.045f
        if (landscape) {
            drawImage(c, MenuBox(0f, 0f, lw, lh), heroBitmap, 0f, false)
            c.save()
            c.scale(lw, lh)
            flat(Color.WHITE)
            paint.shader = homeShade
            c.drawRect(0f, 0f, 1f, 1f, paint)
            paint.shader = null
            c.restore()
        } else drawImage(c, box, heroBitmap, radius, false)
        val unit = min(box.width, box.height)
        val br = unit * 0.185f
        val bx = box.left + box.width * 0.56f
        val by = box.top + box.height * (0.57f - (if (low) 0.03f else abs(sin(time * 1.5f)) * 0.065f))
        if (!low) {
            c.save()
            c.translate(bx, by)
            c.scale(br * 1.9f, br * 1.9f)
            flat(Color.WHITE)
            paint.shader = skinGlows[equipped.ordinal]
            c.drawCircle(0f, 0f, 1f, paint)
            paint.shader = null
            c.restore()
        }
        spiritArt.draw(c, bx, by, br, if (low) 0f else time * 15f, equipped)

    }
}
