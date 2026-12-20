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
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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
    private val italic = Typeface.create("sans-serif-medium", Typeface.ITALIC)
    private val heavyItalic = Typeface.create("sans-serif", Typeface.BOLD_ITALIC)
    private val ribbonMatrix = Matrix()
    private val ribbonGradient = LinearGradient(0f, 0f, 0f, 1f,
        intArrayOf(0xffc4faff.toInt(), 0xff62e7ff.toInt(), 0xff20b6df.toInt()),
        floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
    private val navy = Color.rgb(8, 17, 27)
    private val panel = Color.rgb(20, 36, 49)
    private val border = Color.rgb(72, 119, 139)
    private val ivory = Color.rgb(236, 248, 255)
    private val muted = Color.rgb(167, 193, 205)
    private val coral = Color.rgb(255, 119, 92)
    private val azure = Color.rgb(99, 228, 251)
    private val gold = Color.rgb(255, 206, 118)

    private var layout: MenuLayout? = null
    private var backdrop = MenuBox(0f,0f,1f,1f)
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
    private val cinematic = CinematicMenu()
    private val actionVisual = RectF()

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
            backdrop = MenuBox(0f,0f,w,h)
        }
        return layout!!
    }

    private fun flat(color: Int) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun angular(c: Canvas, l: Float, t: Float, r: Float, b: Float, bevel: Float, color: Int) {
        flat(color)
        AngularUi.cut(path, l, t, r, b, bevel)
        c.drawPath(path, paint)
    }

    private fun angularRim(c: Canvas, l: Float, t: Float, r: Float, b: Float,
                           bevel: Float, color: Int, thickness: Float) {
        flat(color)
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.MITER
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeWidth = thickness
        // Insets keep even the stroke within the touch rectangle.
        val half = thickness * .5f
        AngularUi.cut(path, l+half, t+half, r-half, b-half, bevel)
        c.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    private fun openRail(c: Canvas, b: RectF, color: Int, fill: Int) {
        val h = b.height()
        val inset = max(1f, h*.012f)
        val l = b.left + inset
        val r = b.right - inset
        val t = b.top + h*.055f
        val bottom = b.bottom - inset
        // A very subtle cut fill gives contrast without drawing a closed box.
        if (Color.alpha(fill) > 0) {
            flat(fill)
            AngularUi.sweep(path, l, t, r, bottom)
            c.drawPath(path, paint)
        }
        flat(color)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeJoin = Paint.Join.MITER
        paint.strokeWidth = max(1f, h*.020f)
        AngularUi.rail(path, l, t, r, bottom)
        c.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    /** Bright slanted primary strip with two parallel cyan lead-in strokes. */
    private fun ribbon(c: Canvas, b: RectF) {
        val h = b.height()
        val w = b.width()
        val pad = min(h*.54f, w*.15f)
        val t = b.top + h*.08f
        val bottom = b.bottom - h*.08f
        val l = b.left + pad
        val r = b.right - max(1f, h*.025f)
        flat(azure)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeWidth = max(1f, h*.045f)
        val slash = min(h*.48f, w*.12f)
        val start = b.left + paint.strokeWidth
        c.drawLine(start, bottom, start+slash, t, paint)
        c.drawLine(start+pad*.43f, bottom, start+pad*.43f+slash, t, paint)
        flat(azure)
        ribbonMatrix.setScale(1f, (bottom-t).coerceAtLeast(1f))
        ribbonMatrix.postTranslate(0f, t)
        ribbonGradient.setLocalMatrix(ribbonMatrix)
        paint.shader = ribbonGradient
        AngularUi.sweep(path, l, t, r, bottom)
        c.drawPath(path, paint)
        paint.shader = null
        paint.color = 0xc7e9fdff.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, h*.018f)
        c.drawLine(l+min((bottom-t)*.70f,(r-l)*.24f), t+paint.strokeWidth*.5f, r-paint.strokeWidth, t+paint.strokeWidth*.5f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun text(c: Canvas, value: String, x: Float, cy: Float, size: Float, width: Float,
                     color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT, slanted: Boolean = false) {
        flat(color)
        paint.typeface = if (slanted) (if (bold) heavyItalic else italic) else if (bold) heavy else medium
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
        text(c, "BOUNCE", t.left, t.top + t.height * .27f, t.height * .52f, t.width, ivory, true)
        text(c, "SPIRIT", t.left, t.top + t.height * .74f, t.height * .55f, t.width, azure, true)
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

    /** The approved style B main-menu actions: italic labels and open rails. */
    fun drawHomeAction(c: Canvas, b: RectF, label: String, primary: Boolean) {
        // Preserve the entire existing touch target, but paint a smaller,
        // more cinematic action. Portrait cells keep a little extra width.
        val wide = lw >= lh*1.25f
        val visualW = b.width()*(if(wide) .81f else .93f)
        val visualH = b.height()*.82f
        actionVisual.set(b.left,b.centerY()-visualH*.5f,b.left+visualW,b.centerY()+visualH*.5f)
        val h = actionVisual.height()
        val w = actionVisual.width()
        if (primary) {
            ribbon(c, actionVisual)
            val x = actionVisual.left + min(h*1.48f, w*.31f)
            text(c, label, x, actionVisual.centerY(), h*.48f, actionVisual.right-x-min(h*.75f,w*.18f),
                navy, true, slanted = true)
        } else {
            openRail(c, actionVisual, 0xc775d9e8.toInt(), 0x24112230)
            val x = actionVisual.left + min(h*.88f,w*.22f)
            text(c,label,x,actionVisual.centerY(),h*.48f,actionVisual.right-x-min(h*.25f,w*.10f),
                ivory,true,slanted=true)
        }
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
        val y = s.top + s.height * .135f
        val unit = s.height * .013f
        flat(border)
        c.drawRect(s.left, y, s.right-unit*2f, y + max(1f, s.height*.003f), paint)
        flat(azure)
        c.drawRect(s.left, y, s.left+s.width*.12f, y+max(1f,s.height*.005f),paint)
        paint.strokeWidth = max(1f,s.height*.003f)
        c.drawLine(s.right-unit*2f,y,s.right,y-unit,paint)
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
        val radius = min(w, h) * .13f
        val earned = album.isUnlocked(skin)
        val unlocked = earned || overrideAccess
        val accent = if (unlocked) skin.accent else muted
        angular(c, b.left, b.top, b.right, b.bottom, radius, if (unlocked) panel else navy)
        angularRim(c, b.left, b.top, b.right, b.bottom, radius, if (equipped) skin.accent else border,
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
            angular(c, x, trackY, right, trackY + barH, barH*.35f, border)
            val fraction = album.fraction(skin)
            if (fraction > 0f) angular(c, x, trackY, x + available * fraction, trackY + barH,
                barH * .35f, skin.accent)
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
        val bevel = p.height * .065f
        angular(c, p.left, p.top, p.right, p.bottom, bevel, 0xf008111b.toInt())
        angularRim(c, p.left, p.top, p.right, p.bottom, bevel, border, max(1f,p.height*.004f))
        // One restrained bright edge, matching the selected ribbon.
        flat(azure)
        c.drawRect(p.left + p.width*.09f, p.top, p.left+p.width*.30f,
            p.top+max(1f,p.height*.008f),paint)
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
        val radius = h * .16f
        val accent = when (mode) {
            Difficulty.EASY -> Color.rgb(139, 225, 170)
            Difficulty.NORMAL -> azure
            Difficulty.HARD -> gold
            Difficulty.HARDCORE -> coral
        }
        angular(c, b.left, b.top, b.right, b.bottom, radius, panel)
        if (selected)
            angularRim(c, b.left, b.top, b.right, b.bottom, radius, accent, max(1f, h * .016f))
        // A small colored edge indicates the mode; the name and exact lives
        // remain readable even on the smallest screen.
        angular(c, b.left + h * .13f, b.top + h * .19f,
            b.left + h * .17f, b.bottom - h * .19f, h * .02f, accent)
        val x = b.left + h * .26f
        val available = (w - h * .48f).coerceAtLeast(1f)
        text(c, mode.title, x, b.top + h * .35f, h * .30f, available, ivory, true)
        text(c, mode.description, x, b.top + h * .73f, h * .19f, available, accent)
    }

    fun drawButton(c: Canvas, b: RectF, label: String, kind: MenuButtonKind, enabled: Boolean, accent: Int) {
        val h = b.height()
        val w = b.width()
        val primary = kind == MenuButtonKind.PLAY
        val destructive = kind == MenuButtonKind.DANGER
        val ink = if (destructive) Color.rgb(255, 194, 180) else if (primary) navy
            else if (enabled) ivory else muted
        when {
            primary -> ribbon(c, b)
            destructive -> openRail(c,b,coral,0x453b1b22)
            else -> openRail(c,b,if (enabled) 0xb870b6c8.toInt() else border,0x44142632)
        }

        if (kind == MenuButtonKind.OPTION) {
            val parts = optionParts.getOrPut(label) { label.substringBefore(":") to label.substringAfter(": ", "") }
            val key = parts.first
            val value = parts.second
            val toggle = value == "ON" || value == "OFF"
            val available = (w - h * 1.05f).coerceAtLeast(1f)
            text(c, key, b.left + h*.42f, b.centerY(), h*.35f,
                if (toggle) (w-h*1.66f).coerceAtLeast(1f) else available*.52f, ivory)
            if (toggle) {
                val on = value == "ON"
                val right = b.right - h*.20f
                val left = right - h*.95f
                val cy = b.centerY()
                angular(c, left, cy-h*.20f, right, cy+h*.20f, h*.13f,
                    if (on) 0xff21576a.toInt() else 0xff1e303d.toInt())
                angularRim(c, left, cy-h*.20f, right, cy+h*.20f, h*.13f,
                    if (on) azure else border,max(1f,h*.016f))
                val dx = if (on) right-h*.20f else left+h*.20f
                val q = h*.105f
                flat(if (on) azure else muted)
                path.rewind()
                path.moveTo(dx,cy-q); path.lineTo(dx+q,cy); path.lineTo(dx,cy+q); path.lineTo(dx-q,cy)
                path.close(); c.drawPath(path,paint)
                text(c, value, if (on) left+h*.36f else right-h*.36f,cy,h*.21f,h*.47f,
                    if (on) azure else muted,true,Paint.Align.CENTER)
            } else {
                text(c,value,b.right-h*.52f,b.centerY(),h*.30f,
                    available*.46f,azure,align=Paint.Align.RIGHT)
                icon(c,MenuButtonKind.OPTION,b.right-h*.23f,b.centerY(),h*.10f,muted)
            }
        } else if (kind == MenuButtonKind.LEVEL) {
            // This legacy action is not used by the illustrated level grid.
            text(c,label,b.centerX(),b.centerY(),h*.40f,w*.76f,ink,true,Paint.Align.CENTER)
        } else {
            val iconX = b.left + min(h*(if(primary) 1.05f else .55f), w*.28f)
            icon(c,kind,iconX,b.centerY(),h*.17f,ink)
            val x = b.left + min(h*(if(primary) 1.43f else .90f),w*.40f)
            text(c,label,x,b.centerY(),h*(if(primary) .42f else .34f),
                (b.right-x-min(h*.40f,w*.14f)).coerceAtLeast(1f),ink,true,slanted=true)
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
        AngularUi.cut(path, box.left, box.top, box.right, box.bottom, radius)
        c.clipPath(path)
        if (bitmap != null) {
            val scale = max(box.width / bitmap.width, box.height / bitmap.height)
            val bw = bitmap.width * scale
            val bh = bitmap.height * scale
            rect.set(box.cx - bw * 0.5f, box.cy - bh * 0.5f, box.cx + bw * 0.5f, box.cy + bh * 0.5f)
            c.drawBitmap(bitmap, null, rect, bitmapPaint)
        } else angular(c, box.left, box.top, box.right, box.bottom, radius, panel)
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
        val radius = h * .12f
        drawImage(c, b, chapterImage(index), radius, true)
        val pad = h * .13f
        text(c, chapterRanges[index], b.left + pad, b.top + h * 0.57f, h * 0.11f, w - pad * 2f, chapter.accent, true)
        text(c, chapter.name, b.left + pad, b.top + h * 0.72f, h * 0.15f, w - pad * 2f, ivory, true)
        text(c, chapterProgress[index], b.left + pad, b.top + h * 0.88f, h * 0.105f, w - pad * 2f, muted)
        angularRim(c, b.left, b.top, b.right, b.bottom, radius, chapter.accent, max(1f, h * 0.012f))
    }

    fun drawChapterBanner(c: Canvas, box: MenuBox, index: Int) {
        val radius = box.height * .12f
        drawImage(c, box, chapterImage(index), radius, true)
        text(c, chapterRanges[index], box.left + box.height * .15f, box.bottom - box.height * 0.17f,
            box.height * 0.15f, box.width * 0.75f, CHAPTERS[index].accent, true)
        angularRim(c, box.left, box.top, box.right, box.bottom, radius, CHAPTERS[index].accent, max(1f, box.height * 0.012f))
    }

    fun drawStage(c: Canvas, b: RectF, index: Int, name: String, enabled: Boolean, latest: Boolean, ringLabel: String) {
        val accent = CHAPTERS[chapterOf(index)].accent
        val h = b.height()
        val w = b.width()
        val rad = h * .16f
        val ink = if (enabled) ivory else muted
        angular(c, b.left, b.top, b.right, b.bottom, rad, if (enabled) panel else navy)
        angularRim(c, b.left, b.top, b.right, b.bottom, rad, if (latest) azure else if (enabled) accent else border,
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
        if (landscape) {
            // The underlying art stays intact; the canopy mesh creates local
            // wind movement while a slow covered camera drifts behind the UI.
            cinematic.forest(c,heroBitmap,backdrop,time,low)
            cinematic.motes(c,box,time,low)
            c.save()
            c.scale(lw,lh)
            flat(Color.WHITE)
            paint.shader=homeShade
            c.drawRect(0f,0f,1f,1f,paint)
            paint.shader=null
            c.restore()
        } else {
            c.save()
            AngularUi.cut(path,box.left,box.top,box.right,box.bottom,box.height*.10f)
            c.clipPath(path)
            cinematic.forest(c,heroBitmap,box,time,low)
            cinematic.motes(c,box,time,low)
            c.restore()
        }
        val unit=min(box.width,box.height)
        val br=unit*.205f
        val bx=box.left+box.width*.54f
        val by=box.top+box.height*(.55f-.037f*sin(time*1.16f))
        cinematic.aura(c,bx,by,br,time,equipped,low)
        // Actual equipped ball, rotating in both graphics modes.
        spiritArt.draw(c, bx, by, br, time*24f%360f, equipped)
    }
}
