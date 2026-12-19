package com.mire.bounce

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class GameView(context: Context, private val onQuit: () -> Unit) :
    SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private companion object {
        const val STEP = 1f / 120f
        const val HB = 0.4f            // ball radius / half box, in tiles
        const val EPS = 0.001f
        const val GRAVITY = 28f
        const val MAX_FALL = 22f
        const val MAX_VX = 5.2f
        const val SLOPE_CONTROL_ACCEL = 14f
        const val UPHILL_SPEED_PENALTY = 0.9f
        // Passive rolling uses weaker gravity and speed-dependent resistance.
        // From rest the ball tends toward 3 tiles/sec, not the 5.2 control cap.
        const val PASSIVE_SLOPE_ACCEL = 6f
        const val PASSIVE_SLOPE_DRAG = 2f
        const val SLOPE_COAST_BRAKE = 12f
        const val SAW_HIT_RADIUS = 0.30f
        const val JUMP_V = 12f
        const val SPRING_V = 19f

        const val B_PLAY = 1
        const val B_LEVELS = 2
        const val B_SETTINGS = 3
        const val B_QUIT = 4
        const val B_RESUME = 5
        const val B_RESTART = 6
        const val B_MENU = 7
        const val B_MUSIC = 8
        const val B_SFX = 9
        const val B_LIVES = 10
        const val B_CTL = 11
        const val B_HAND = 12
        const val B_ALL = 13
        const val B_BACK = 14
        const val B_GRAPHICS = 15
        const val B_LEVEL_BASE = 100

        val LIFE_OPTIONS = intArrayOf(3, 5, 2)
    }

    private enum class Screen { MENU, LEVELS, SETTINGS, GAME }
    private enum class State { PLAYING, DEAD, LEVEL_DONE, GAME_OVER, WON }

    private class Btn(val id: Int, val label: String, val rect: RectF, val enabled: Boolean = true)

    private data class Theme(
        val skyTop: Int, val skyBot: Int,
        val cloud: Int, val cloudAlpha: Int,
        val far: Int, val mid: Int, val near: Int,
        val groundTop: Int, val ground: Int, val groundDark: Int,
        val deco: Int // 0=hills,1=city,2=mountains,3=night city,4=canyon mesas,5=beach
    )

    private val themes = arrayOf(
        Theme( // 0 meadow day
            Color.rgb(92, 186, 255), Color.rgb(214, 241, 255),
            Color.WHITE, 230,
            Color.rgb(120, 190, 235), Color.rgb(86, 165, 120), Color.rgb(58, 140, 92),
            Color.rgb(108, 196, 72), Color.rgb(174, 112, 66), Color.rgb(120, 72, 40), 0
        ),
        Theme( // 1 city day
            Color.rgb(78, 165, 245), Color.rgb(205, 232, 255),
            Color.WHITE, 225,
            Color.rgb(150, 185, 215), Color.rgb(120, 150, 185), Color.rgb(95, 125, 160),
            Color.rgb(100, 185, 75), Color.rgb(165, 105, 65), Color.rgb(112, 68, 40), 1
        ),
        Theme( // 2 sunset
            Color.rgb(255, 140, 95), Color.rgb(255, 220, 170),
            Color.rgb(255, 235, 210), 200,
            Color.rgb(210, 130, 120), Color.rgb(170, 95, 110), Color.rgb(120, 70, 95),
            Color.rgb(120, 175, 80), Color.rgb(160, 95, 65), Color.rgb(105, 60, 42), 2
        ),
        Theme( // 3 night
            Color.rgb(18, 28, 72), Color.rgb(55, 55, 120),
            Color.rgb(210, 220, 255), 90,
            Color.rgb(35, 45, 90), Color.rgb(28, 38, 78), Color.rgb(20, 28, 62),
            Color.rgb(70, 150, 75), Color.rgb(110, 78, 58), Color.rgb(75, 50, 38), 3
        ),
        Theme( // 4 canyon
            Color.rgb(120, 195, 245), Color.rgb(235, 225, 200),
            Color.rgb(255, 250, 240), 210,
            Color.rgb(210, 170, 130), Color.rgb(195, 130, 90), Color.rgb(165, 95, 65),
            Color.rgb(125, 180, 75), Color.rgb(170, 105, 65), Color.rgb(120, 70, 42), 4
        ),
        Theme( // 5 beach
            Color.rgb(80, 190, 245), Color.rgb(210, 245, 255),
            Color.WHITE, 235,
            Color.rgb(120, 200, 230), Color.rgb(70, 170, 200), Color.rgb(235, 210, 150),
            Color.rgb(110, 195, 85), Color.rgb(190, 150, 95), Color.rgb(140, 105, 65), 5
        )
    )

    private fun themeForLevel(i: Int): Theme = themes[LEVELS[i].theme.coerceIn(0, themes.size - 1)]

    /** Glow shader is built once per screen size/theme and positioned with a canvas translate. */
    private fun skyGlow(w: Float, h: Float, deco: Int): RadialGradient {
        val wi = w.toInt()
        val hi = h.toInt()
        if (glowShader == null || glowW != wi || glowH != hi || glowDeco != deco) {
            glowW = wi
            glowH = hi
            glowDeco = deco
            val glow = when (deco) {
                2 -> Color.argb(120, 255, 190, 120)
                3 -> Color.argb(120, 220, 230, 255)
                else -> Color.argb(100, 255, 245, 180)
            }
            val r = h * if (deco == 3) 0.198f else 0.204f
            glowShader = RadialGradient(0f, 0f, r,
                intArrayOf(glow, Color.argb(0, 255, 255, 255)),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        }
        return glowShader!!
    }

    private fun ballShader(r: Float): RadialGradient {
        if (ballShade == null || abs(ballShadeR - r) > 0.5f) {
            ballShadeR = r
            ballShade = RadialGradient(-r * 0.3f, -r * 0.35f, r * 1.4f,
                intArrayOf(Color.rgb(255, 110, 100), Color.rgb(190, 25, 25)),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        }
        return ballShade!!
    }

    private fun lifeShader(r: Float): RadialGradient {
        if (lifeShade == null || abs(lifeShadeR - r) > 0.5f) {
            lifeShadeR = r
            lifeShade = RadialGradient(-r * 0.3f, -r * 0.3f, r * 1.3f,
                intArrayOf(Color.rgb(255, 150, 140), Color.rgb(200, 35, 45)),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        }
        return lifeShade!!
    }

    /** Stable pseudo-random value for a world column (never changes as the camera moves). */
    private fun hash01(n: Int): Int {
        var v = n
        v = v xor (v shr 16)
        v *= 0x7feb352d
        v = v xor (v shr 15)
        v *= 0x846ca68b.toInt()
        v = v xor (v shr 16)
        return v and 0x7fffffff
    }

    private fun pmod(v: Float, m: Float): Float {
        val r = v % m
        return if (r < 0f) r + m else r
    }

    private fun rebuildControlShades() {
        val buttons = arrayOf(leftBtn, rightBtn, jumpBtn)
        for (k in buttons.indices) {
            val b = buttons[k]
            if (b.isEmpty) continue
            val top = Color.argb(125, 28, 42, 68)
            val bot = Color.argb(155, 16, 24, 42)
            val topP = Color.argb(175, 70, 150, 255)
            val botP = Color.argb(200, 35, 95, 200)
            ctlShades[k] = LinearGradient(b.left, b.top, b.left, b.bottom, top, bot, Shader.TileMode.CLAMP)
            ctlShades[k + 3] = LinearGradient(b.left, b.top, b.left, b.bottom, topP, botP, Shader.TileMode.CLAMP)
        }
    }

    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile private var activityPaused = false

    private val performance = RenderPolicy(
        Build.VERSION.SDK_INT < 26 ||
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
    )
    private val lowGraphics: Boolean get() = performance.lowGraphics
    private var hardwareCanvasEnabled = false
    private var hardwareCanvasUsed = false

    private val menuArt = MenuArt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val skyPaint = Paint()
    private val path = Path()
    // Normalized saw outline: allocate and calculate the teeth once.
    private val sawPath = Path().apply {
        for (i in 0 until 24) {
            val a = i * Math.PI / 12.0
            val radius = if (i % 2 == 0) 1f else 0.70f
            val sx = cos(a).toFloat() * radius
            val sy = sin(a).toFloat() * radius
            if (i == 0) moveTo(sx, sy) else lineTo(sx, sy)
        }
        close()
    }
    private val rect = RectF()

    // Four small static block sprites (top/no top, alternating brick pattern).
    // This cache is bounded to 4 * 128 * 128 * 4 bytes (256 KiB of pixels).
    private val blockPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val blockDst = RectF()
    private val blockSprites = arrayOfNulls<Bitmap>(4)
    private var blockSpriteSize = 0
    private var blockSpriteTheme: Theme? = null
    private var cachedScore = Int.MIN_VALUE
    private var cachedScoreText = ""
    private val levelLabels = Array(LEVELS.size) { "LEVEL ${it + 1}/${LEVELS.size}" }

    // cached drawing resources - created once, reused every frame (avoids GC stutter)
    private var glowW = -1
    private var glowH = -1
    private var glowDeco = -1
    private var glowShader: RadialGradient? = null
    private var ballShadeR = -1f
    private var ballShade: RadialGradient? = null
    private var lifeShadeR = -1f
    private var lifeShade: RadialGradient? = null
    private val starPositions = floatArrayOf(
        0.08f, 0.12f, 0.16f, 0.08f, 0.28f, 0.16f, 0.42f, 0.1f, 0.55f, 0.07f,
        0.63f, 0.15f, 0.9f, 0.11f, 0.12f, 0.28f, 0.36f, 0.22f, 0.72f, 0.2f
    )
    @Volatile private var ctlShades = arrayOfNulls<LinearGradient>(6)
    @Volatile private var goalCol = -1
    @Volatile private var goalRow = -1
    @Volatile private var buttonsSig = -1
    @Volatile private var cachedButtons: List<Btn> = emptyList()

    private val prefs = context.getSharedPreferences("bounce", Context.MODE_PRIVATE)
    private val audio = Audio(context.applicationContext)

    // settings and progress (saved)
    private var musicOn = true
    private var sfxOn = true
    private var lifeSetting = 3
    private var ctlSize = 1
    private var lefty = false
    private var unlockAll = false
    private var unlocked = 1
    private var best = 0

    // screen / game state
    private var screen = Screen.MENU
    private var paused = false
    private var state = State.PLAYING
    private var levelIndex = 0
    private var lives = 3
    private var score = 0
    private var scoreAtStart = 0
    private var grid: Array<CharArray> = arrayOf()
    private var lw = 1
    private var lh = 12
    private var x = 0f
    private var y = 0f
    private var vx = 0f
    private var vy = 0f
    private var angle = 0f
    private var onGround = false
    private var springBoost = false
    private var slopeCoasting = false
    private var coyote = 0f
    private var jumpBuf = 0f
    private var stateTime = 0f
    private var introTime = 0f
    private var time = 0f
    private var hasCp = false
    private var cpX = 0f
    private var cpY = 0f

    // input
    @Volatile private var left = false
    @Volatile private var right = false
    @Volatile private var jump = false
    @Volatile private var jumpPressed = false
    @Volatile private var tapPending = false
    @Volatile private var backPending = false
    @Volatile private var tapX = 0f
    @Volatile private var tapY = 0f
    private val leftBtn = RectF()
    private val rightBtn = RectF()
    private val jumpBtn = RectF()
    private val pauseBtn = RectF()
    private val hudRectA = RectF()
    private val hudRectB = RectF()
    private val hudRectC = RectF()

    // layout/safe insets (keeps HUD/controls off screen edges & notches)
    private var insetL = 0f
    private var insetT = 0f
    private var insetR = 0f
    private var insetB = 0f

    init {
        holder.addCallback(this)
        isFocusable = true
        paint.typeface = Typeface.DEFAULT_BOLD
        loadPrefs()
        audio.setMusic(musicOn)
        audio.setSfx(sfxOn)
        audio.setTrack("menu")
        audio.start()
        loadLevelData(0)
    }

    // ---------------------------------------------------------------- lifecycle

    override fun surfaceCreated(h: SurfaceHolder) {
        hardwareCanvasEnabled = Build.VERSION.SDK_INT >= 26
        hardwareCanvasUsed = false
        running = true
        thread = Thread(this, "BounceRender").also { it.start() }
    }

    override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, hh: Int) {}

    override fun surfaceDestroyed(h: SurfaceHolder) {
        running = false
        thread?.join()
        thread = null
        if (screen == Screen.GAME && state == State.PLAYING) paused = true
        left = false
        right = false
        jump = false
    }

    fun onActivityPause() {
        activityPaused = true
        left = false
        right = false
        jump = false
        jumpPressed = false
        tapPending = false
        audio.pause()
    }

    fun onActivityResume() {
        activityPaused = false
        audio.resume()
    }
    fun onActivityDestroy() = audio.release()

    /** Returns true if the back press was used by the game. */
    fun handleBack(): Boolean {
        if (screen == Screen.MENU) return false
        backPending = true
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateSkyShader(w, h)
        updateInsets()
        val ts = h / 12f
        val m = max(ts * 0.18f, h * 0.02f)
        val top = insetT + m
        val right = w - insetR - m
        val pb = ts * 0.95f
        pauseBtn.set(right - pb, top, right, top + pb)
        layoutControls()
    }

    private fun updateInsets() {
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            val c = rootWindowInsets?.displayCutout
            insetL = (c?.safeInsetLeft ?: 0).toFloat()
            insetT = (c?.safeInsetTop ?: 0).toFloat()
            insetR = (c?.safeInsetRight ?: 0).toFloat()
            insetB = (c?.safeInsetBottom ?: 0).toFloat()
        } else {
            val dm = resources.displayMetrics
            val minPad = (dm.density * 12f)
            insetL = minPad
            insetT = minPad
            insetR = minPad
            insetB = minPad
        }
        // Always keep a small comfort margin even on devices without cutouts.
        val dm = resources.displayMetrics
        val minPad = dm.density * 10f
        insetL = max(insetL, minPad)
        insetT = max(insetT, minPad)
        insetR = max(insetR, minPad)
        insetB = max(insetB, minPad)
    }

    private fun updateSkyShader(w: Int, h: Int) {
        val t = if (screen == Screen.GAME) themeForLevel(levelIndex) else themes[0]
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            t.skyTop, t.skyBot, Shader.TileMode.CLAMP
        )
    }

    private fun layoutControls() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val base = min(h * 0.23f, w * 0.16f)
        val scale = when (ctlSize) {
            0 -> 0.82f
            2 -> 1.18f
            3 -> 1.35f
            else -> 1.0f
        }
        val s = (base * scale).coerceIn(h * 0.14f, min(h * 0.32f, w * 0.26f))
        val gap = s * 0.28f
        val m = max(h * 0.035f, s * 0.22f)
        val bottom = h - insetB - m
        val leftEdge = insetL + m
        val rightEdge = w - insetR - m
        val j = s * 1.25f

        if (!lefty) {
            leftBtn.set(leftEdge, bottom - s, leftEdge + s, bottom)
            rightBtn.set(leftEdge + s + gap, bottom - s, leftEdge + s * 2f + gap, bottom)
            jumpBtn.set(rightEdge - j, bottom - j, rightEdge, bottom)
        } else {
            jumpBtn.set(leftEdge, bottom - j, leftEdge + j, bottom)
            rightBtn.set(rightEdge - s, bottom - s, rightEdge, bottom)
            leftBtn.set(rightEdge - s * 2f - gap, bottom - s, rightEdge - s - gap, bottom)
        }
        rebuildControlShades()
    }

    /** Prefer GPU-backed drawing when the surface supports it; older devices use Canvas normally. */
    private fun lockRenderCanvas(): Canvas? {
        if (!running || !holder.surface.isValid) return null
        if (Build.VERSION.SDK_INT >= 26 && hardwareCanvasEnabled) {
            try {
                val canvas = holder.lockHardwareCanvas()
                hardwareCanvasUsed = true
                return canvas
            } catch (e: RuntimeException) {
                // Do not switch producers on a surface already used by the GPU.
                if (hardwareCanvasUsed || !holder.surface.isValid) return null
                hardwareCanvasEnabled = false
            }
        }
        return try {
            holder.lockCanvas()
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun sleepFor(ns: Long) {
        if (ns <= 0L) return
        try {
            Thread.sleep(ns / 1_000_000L, (ns % 1_000_000L).toInt())
        } catch (_: InterruptedException) {
            // The surface lifecycle controls the running flag.
        }
    }

    override fun run() {
        var last = System.nanoTime()
        var acc = 0f
        while (running) {
            if (activityPaused) {
                if (screen == Screen.GAME && state == State.PLAYING) paused = true
                sleepFor(50_000_000L)
                last = System.nanoTime()
                acc = 0f
                continue
            }

            val now = System.nanoTime()
            val dt = ((now - last) / 1e9f).coerceIn(0f, 0.1f)
            last = now
            acc += dt
            // Retain exactly the original 120 Hz physics step. Bound the work after
            // a stall, rather than letting a slow frame cause a catch-up spiral.
            var steps = 0
            while (acc >= STEP && steps < 12) {
                update(STEP)
                acc -= STEP
                steps++
            }
            if (steps == 12 && acc >= STEP) acc %= STEP

            val playing = screen == Screen.GAME && !paused && state == State.PLAYING
            val frameNs = performance.frameIntervalNs(playing)
            val canvas = lockRenderCanvas()
            if (canvas != null) {
                try {
                    renderFrame(canvas)
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: RuntimeException) {
                        // Surface can disappear during a lifecycle transition.
                    }
                }
                if (playing) performance.observeFrame(System.nanoTime() - now)
            }

            // Measure the complete frame including buffer acquisition and posting.
            // The menu/overlay and low mode use 30 FPS. No busy waiting.
            val remain = frameNs - (System.nanoTime() - now)
            sleepFor(if (canvas == null) max(remain, 8_000_000L) else remain)
        }
    }

    // ---------------------------------------------------------------- prefs

    private fun loadPrefs() {
        musicOn = prefs.getBoolean("music", true)
        sfxOn = prefs.getBoolean("sfx", true)
        performance.setMode(prefs.getInt("graphics", 0))
        lifeSetting = prefs.getInt("lives", 3)
        ctlSize = prefs.getInt("ctl", 1).coerceIn(0, 3)
        lefty = prefs.getBoolean("lefty", false)
        unlockAll = prefs.getBoolean("all", false)
        unlocked = prefs.getInt("unlocked", 1).coerceIn(1, LEVELS.size)
        best = prefs.getInt("best", 0)
    }

    private fun savePrefs() {
        prefs.edit()
            .putBoolean("music", musicOn)
            .putBoolean("sfx", sfxOn)
            .putInt("graphics", performance.mode)
            .putInt("lives", lifeSetting)
            .putInt("ctl", ctlSize)
            .putBoolean("lefty", lefty)
            .putBoolean("all", unlockAll)
            .putInt("unlocked", unlocked)
            .putInt("best", best)
            .apply()
    }

    // ---------------------------------------------------------------- input

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val action = e.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            tapX = e.getX(e.actionIndex)
            tapY = e.getY(e.actionIndex)
            tapPending = true
        }
        var l = false
        var r = false
        var j = false
        if (screen == Screen.GAME && !paused) {
            val ending = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
            val skip = if (action == MotionEvent.ACTION_POINTER_UP) e.actionIndex else -1
            if (!ending) {
                for (i in 0 until e.pointerCount) {
                    if (i == skip) continue
                    val px = e.getX(i)
                    val py = e.getY(i)
                    if (hitBtn(leftBtn, px, py)) l = true
                    if (hitBtn(rightBtn, px, py)) r = true
                    if (hitBtn(jumpBtn, px, py)) j = true
                }
            }
        }
        left = l
        right = r
        if (j && !jump) jumpPressed = true
        jump = j
        return true
    }

    private fun hitBtn(b: RectF, px: Float, py: Float): Boolean {
        val pad = b.height() * 0.08f
        return px >= b.left - pad && px <= b.right + pad && py >= b.top - pad && py <= b.bottom + pad
    }

    // ---------------------------------------------------------------- menus

    private fun isUnlocked(i: Int): Boolean = unlockAll || i < unlocked

    private fun colBtn(
        id: Int, label: String, i: Int, top: Float, bh: Float, step: Float, bw: Float, w: Float
    ): Btn {
        val l = (w - bw) / 2f
        val t = top + i * step
        return Btn(id, label, RectF(l, t, l + bw, t + bh))
    }

    private fun menuFrame(w: Float, h: Float): MenuLayout =
        menuArt.frame(w, h, insetL, insetT, insetR, insetB, LEVELS.size)

    private fun menuBtn(id: Int, label: String, box: MenuBox, enabled: Boolean = true): Btn =
        Btn(id, label, RectF(box.left, box.top, box.right, box.bottom), enabled)

    private fun onOff(b: Boolean): String = if (b) "ON" else "OFF"

    private fun currentButtons(): List<Btn> {
        var sig = screen.ordinal
        sig = sig * 31 + width
        sig = sig * 31 + height
        sig = sig * 31 + insetL.toInt()
        sig = sig * 31 + insetT.toInt()
        sig = sig * 31 + insetR.toInt()
        sig = sig * 31 + insetB.toInt()
        sig = sig * 31 + ctlSize
        sig = sig * 31 + if (lefty) 1 else 0
        sig = sig * 31 + if (musicOn) 1 else 0
        sig = sig * 31 + if (sfxOn) 1 else 0
        sig = sig * 31 + lifeSetting
        sig = sig * 31 + performance.mode
        sig = sig * 31 + if (unlockAll) 1 else 0
        sig = sig * 31 + unlocked
        sig = sig * 31 + best
        sig = sig * 31 + if (paused) 1 else 0
        sig = sig * 31 + state.ordinal
        sig = sig * 31 + levelIndex
        if (sig == buttonsSig) return cachedButtons
        buttonsSig = sig

        val w = width.toFloat()
        val h = height.toFloat()
        val out = ArrayList<Btn>(if (screen == Screen.LEVELS) LEVELS.size else 8)
        if (screen == Screen.GAME) {
            if (paused) {
                val bw = min(w * 0.5f, h * 1.2f)
                out.add(colBtn(B_RESUME, "Resume", 0, h * 0.32f, h * 0.14f, h * 0.17f, bw, w))
                out.add(colBtn(B_RESTART, "Restart level", 1, h * 0.32f, h * 0.14f, h * 0.17f, bw, w))
                out.add(colBtn(B_MENU, "Main menu", 2, h * 0.32f, h * 0.14f, h * 0.17f, bw, w))
            }
            cachedButtons = out
            return out
        }
        if (w <= 0f || h <= 0f) return emptyList()
        val frame = menuFrame(w, h)
        when (screen) {
            Screen.MENU -> {
                out.add(menuBtn(B_PLAY, "Play", frame.play))
                out.add(menuBtn(B_LEVELS, "Levels", frame.levels))
                out.add(menuBtn(B_SETTINGS, "Settings", frame.settings))
                out.add(menuBtn(B_QUIT, "Quit", frame.quit))
            }
            Screen.SETTINGS -> {
                val lifeName = when (lifeSetting) {
                    5 -> "Easy"
                    3 -> "Normal"
                    else -> "Hard"
                }
                val sizeName = when (ctlSize) {
                    0 -> "Small"
                    1 -> "Medium"
                    2 -> "Large"
                    else -> "XL"
                }
                val graphics = when (performance.mode) {
                    1 -> "Smooth (60 FPS)"
                    2 -> "Low (30 FPS)"
                    else -> "Auto"
                }
                val options = frame.options
                out.add(menuBtn(B_MUSIC, "Music: ${onOff(musicOn)}", options[0]))
                out.add(menuBtn(B_SFX, "Sound effects: ${onOff(sfxOn)}", options[1]))
                out.add(menuBtn(B_LIVES, "Lives: $lifeSetting ($lifeName)", options[2]))
                out.add(menuBtn(B_CTL, "Button size: $sizeName", options[3]))
                out.add(menuBtn(B_HAND, "Layout: ${if (lefty) "Left-handed" else "Right-handed"}", options[4]))
                out.add(menuBtn(B_ALL, "All levels: ${if (unlockAll) "Unlocked" else "Locked"}", options[5]))
                out.add(menuBtn(B_GRAPHICS, "Graphics: $graphics", options[6]))
                out.add(menuBtn(B_BACK, "Back", options[7]))
            }
            Screen.LEVELS -> {
                for (i in LEVELS.indices) {
                    out.add(menuBtn(B_LEVEL_BASE + i, "${i + 1}", frame.levelCards[i], isUnlocked(i)))
                }
                out.add(menuBtn(B_BACK, "Back", frame.levelBack))
            }
            else -> {}
        }
        cachedButtons = out
        return out
    }

    private fun handleMenuTap(px: Float, py: Float) {
        for (b in currentButtons()) {
            if (b.enabled && b.rect.contains(px, py)) {
                audio.sfx("click")
                onButton(b.id)
                return
            }
        }
    }

    private fun onButton(id: Int) {
        when (id) {
            B_PLAY -> startGame(0)
            B_LEVELS -> screen = Screen.LEVELS
            B_SETTINGS -> screen = Screen.SETTINGS
            B_QUIT -> onQuit()
            B_RESUME -> paused = false
            B_RESTART -> {
                paused = false
                score = scoreAtStart
                loadLevel()
            }
            B_MENU -> goMenu()
            B_MUSIC -> {
                musicOn = !musicOn
                audio.setMusic(musicOn)
                savePrefs()
            }
            B_SFX -> {
                sfxOn = !sfxOn
                audio.setSfx(sfxOn)
                savePrefs()
            }
            B_LIVES -> {
                val idx = LIFE_OPTIONS.indexOf(lifeSetting)
                lifeSetting = LIFE_OPTIONS[(idx + 1) % LIFE_OPTIONS.size]
                savePrefs()
            }
            B_CTL -> {
                ctlSize = (ctlSize + 1) % 4
                layoutControls()
                savePrefs()
            }
            B_HAND -> {
                lefty = !lefty
                layoutControls()
                savePrefs()
            }
            B_ALL -> {
                unlockAll = !unlockAll
                savePrefs()
            }
            B_GRAPHICS -> {
                performance.setMode((performance.mode + 1) % 3)
                savePrefs()
            }
            B_BACK -> screen = Screen.MENU
            else -> if (id >= B_LEVEL_BASE) startGame(id - B_LEVEL_BASE)
        }
    }

    private fun processBack() {
        when (screen) {
            Screen.GAME -> {
                if (paused) paused = false
                else if (state == State.PLAYING) {
                    paused = true
                    left = false
                    right = false
                    jump = false
                } else goMenu()
            }
            Screen.LEVELS, Screen.SETTINGS -> screen = Screen.MENU
            Screen.MENU -> {}
        }
    }

    // ---------------------------------------------------------------- game flow

    private fun startGame(index: Int) {
        levelIndex = index.coerceIn(0, LEVELS.size - 1)
        lives = lifeSetting
        score = 0
        scoreAtStart = 0
        screen = Screen.GAME
        paused = false
        left = false
        right = false
        jump = false
        loadLevel()
        audio.setTrack("game")
        if (width > 0 && height > 0) updateSkyShader(width, height)
    }

    private fun goMenu() {
        best = max(best, score)
        savePrefs()
        screen = Screen.MENU
        paused = false
        audio.setTrack("menu")
        if (width > 0 && height > 0) updateSkyShader(width, height)
    }

    private fun loadLevel() = loadLevelData(levelIndex)

    private fun loadLevelData(index: Int) {
        val def = LEVELS[index]
        lh = def.rows.size
        lw = def.rows.maxOf { it.length }
        grid = Array(lh) { r ->
            CharArray(lw) { c -> if (c < def.rows[r].length) def.rows[r][c] else ' ' }
        }
        goalCol = -1
        goalRow = -1
        for (r in 0 until lh) {
            for (c in 0 until lw) {
                if (grid[r][c] == 'S') {
                    x = c + 0.5f
                    y = r + 0.5f
                    grid[r][c] = ' '
                } else if (grid[r][c] == 'G') {
                    goalCol = c
                    goalRow = r
                }
            }
        }
        vx = 0f
        vy = 0f
        angle = 0f
        onGround = false
        springBoost = false
        slopeCoasting = false
        coyote = 0f
        jumpBuf = 0f
        jumpPressed = false
        hasCp = false
        state = State.PLAYING
        stateTime = 0f
        introTime = 2.4f
        if (width > 0 && height > 0) updateSkyShader(width, height)
    }

    private fun respawnAtCheckpoint() {
        x = cpX
        y = cpY
        vx = 0f
        vy = 0f
        onGround = false
        springBoost = false
        slopeCoasting = false
        coyote = 0f
        jumpBuf = 0f
        jumpPressed = false
        state = State.PLAYING
        stateTime = 0f
        introTime = 0f
    }

    private fun onTap() {
        when (state) {
            State.DEAD -> if (hasCp) respawnAtCheckpoint() else loadLevel()
            State.LEVEL_DONE -> {
                if (levelIndex + 1 >= LEVELS.size) {
                    state = State.WON
                    stateTime = 0f
                } else {
                    levelIndex++
                    scoreAtStart = score
                    loadLevel()
                }
            }
            State.GAME_OVER, State.WON -> goMenu()
            State.PLAYING -> {}
        }
    }

    private fun die() {
        lives--
        audio.sfx("die")
        if (lives > 0) {
            if (!hasCp) score = scoreAtStart
            state = State.DEAD
        } else {
            state = State.GAME_OVER
            audio.sfx("over")
            best = max(best, score)
            savePrefs()
        }
        stateTime = 0f
    }

    private fun levelComplete() {
        state = State.LEVEL_DONE
        stateTime = 0f
        score += 100
        audio.sfx("win")
        unlocked = max(unlocked, min(LEVELS.size, levelIndex + 2))
        best = max(best, score)
        savePrefs()
    }

    // ---------------------------------------------------------------- physics

    private fun approach(v: Float, target: Float, d: Float): Float =
        if (v < target) min(v + d, target) else max(v - d, target)

    private fun tileAt(col: Int, row: Int): Char =
        if (col in 0 until lw && row in 0 until lh) grid[row][col] else ' '

    private fun isTerrainTile(ch: Char): Boolean = ch == '#' || ch == '/' || ch == '\\'

    /** World-space top edge of a diagonal tile at the requested horizontal position. */
    private fun slopeSurface(row: Int, col: Int, ch: Char, atX: Float): Float {
        val localX = (atX - col).coerceIn(0f, 1f)
        return if (ch == '/') row + 1f - localX else row + localX
    }

    /** Top surface under the overlapping edge of the ball's collision box. */
    private fun floorSurface(row: Int, col: Int): Float = when (val ch = tileAt(col, row)) {
        '#', '=' -> row.toFloat()
        '/' -> slopeSurface(row, col, ch, x + HB)
        '\\' -> slopeSurface(row, col, ch, x - HB)
        else -> Float.POSITIVE_INFINITY
    }

    /**
     * Find the highest surface in a narrow vertical band under the ball.
     * This handles flat ground, continuous ramps, and landing on one-way decks.
     */
    private fun floorInBand(minY: Float, maxY: Float): Float {
        val c0 = max(0, floor(x - HB + EPS).toInt())
        val c1 = min(lw - 1, floor(x + HB - EPS).toInt())
        val r0 = max(0, floor(minY).toInt() - 1)
        val r1 = min(lh - 1, floor(maxY).toInt())
        var result = Float.POSITIVE_INFINITY
        for (row in r0..r1) {
            for (col in c0..c1) {
                val surface = floorSurface(row, col)
                if (surface >= minY && surface <= maxY && surface < result) result = surface
            }
        }
        return result
    }

    /**
     * Return the direction of gravity along the current supporting ramp.
     * Use the same collision surface as floorInBand: a neighboring flat tile
     * wins a tie at the seam, so the ball rests normally on flat ground.
     */
    private fun downhillDirection(): Int {
        if (!onGround) return 0
        val feet = y + HB
        val c0 = max(0, floor(x - HB + EPS).toInt())
        val c1 = min(lw - 1, floor(x + HB - EPS).toInt())
        val r0 = max(0, floor(feet).toInt() - 1)
        val r1 = min(lh - 1, floor(feet).toInt() + 1)
        var downhill = 0
        for (row in r0..r1) {
            for (col in c0..c1) {
                val surface = floorSurface(row, col)
                if (abs(surface - feet) > EPS * 3f) continue
                val ch = tileAt(col, row)
                if (ch == '#' || ch == '=') return 0
                if (ch == '/') downhill = -1
                if (ch == '\\') downhill = 1
            }
        }
        return downhill
    }

    private fun update(dt: Float) {
        time += dt
        val tap = tapPending
        tapPending = false
        if (backPending) {
            backPending = false
            processBack()
            return
        }
        if (screen != Screen.GAME || paused) {
            if (tap) handleMenuTap(tapX, tapY)
            return
        }
        if (state != State.PLAYING) {
            stateTime += dt
            if (tap && stateTime > 0.5f) onTap()
            return
        }
        if (tap && pauseBtn.contains(tapX, tapY)) {
            paused = true
            left = false
            right = false
            jump = false
            audio.sfx("click")
            return
        }
        if (introTime > 0f) introTime -= dt

        val dir = (if (right) 1 else 0) - (if (left) 1 else 0)
        val slope = downhillDirection()
        if (dir == 0 && slope != 0) {
            slopeCoasting = true
            // Rolling gravity builds gradually; resistance increases with speed.
            // Preserve incoming momentum and ease toward the passive terminal speed
            // rather than snapping the ball to a lower speed when input is released.
            val rollingAccel = slope * PASSIVE_SLOPE_ACCEL - vx * PASSIVE_SLOPE_DRAG
            vx = (vx + rollingAccel * dt).coerceIn(-MAX_VX, MAX_VX)
        } else {
            if (dir != 0 || !onGround) slopeCoasting = false
            val accel = if (dir == 0) {
                if (slopeCoasting) SLOPE_COAST_BRAKE else 45f
            } else {
                70f + slope * dir * SLOPE_CONTROL_ACCEL
            }
            // Powered movement and ordinary flat-ground braking are unchanged.
            val target = (dir * MAX_VX + slope * UPHILL_SPEED_PENALTY).coerceIn(-MAX_VX, MAX_VX)
            vx = approach(vx, target, accel * dt)
            if (abs(vx) < EPS) slopeCoasting = false
        }

        if (jumpPressed) {
            jumpPressed = false
            jumpBuf = 0.12f
        }
        jumpBuf -= dt
        coyote -= dt
        if (onGround) coyote = 0.1f
        if (jumpBuf > 0f && coyote > 0f) {
            vy = -JUMP_V
            springBoost = false
            slopeCoasting = false
            jumpBuf = 0f
            coyote = 0f
            onGround = false
            audio.sfx("jump")
        }
        vy += GRAVITY * dt
        // A spring always gives its full launch, even without the jump button.
        if (vy >= 0f) springBoost = false
        if (!springBoost && !jump && vy < 0f) vy += 40f * dt
        if (vy > MAX_FALL) vy = MAX_FALL

        val oldX = x
        val oldGroundY = y
        val followingGround = onGround && vy >= 0f
        x = (x + vx * dt).coerceIn(HB, lw - HB)
        val dx = abs(x - oldX)
        // Walk continuously up/down a ramp before testing the next wall face.
        if (followingGround) {
            val feet = y + HB
            val reach = dx + 2f * EPS
            val support = floorInBand(feet - reach, feet + reach)
            if (support.isFinite()) y = support - HB
        }
        collideX(oldX)
        val travelX = x - oldX
        val travelY = if (followingGround) y - oldGroundY else 0f
        val oldY = y
        y += vy * dt
        onGround = false
        collideY(oldY, abs(x - oldX))
        // Keep the ball visible if a spring launches it above the map.
        if (y < HB) {
            y = HB
            vy = max(vy, 0f)
            springBoost = false
        }
        // Match visual roll to the actual length of travel along the ramp.
        // Flat ground and air keep their horizontal roll; collisions cannot spin
        // the ball in place.
        if (abs(travelX) > EPS) {
            val distance = if (abs(travelY) > EPS) sqrt(travelX * travelX + travelY * travelY) else abs(travelX)
            angle += (if (travelX > 0f) distance else -distance) / HB
        }

        checkTiles()
        if (state == State.PLAYING && y > lh + 2f) die()
    }

    private fun collideX(oldX: Float) {
        val r0 = floor(y - HB + EPS).toInt()
        val r1 = floor(y + HB - EPS).toInt()
        if (x > oldX) {
            val c = floor(x + HB - EPS).toInt()
            if (oldX + HB > c + EPS) return // already above or inside this column
            for (r in r0..r1) {
                val ch = tileAt(c, r)
                // The high vertical face of a falling ramp acts like a wall.
                if (ch == '#' || ch == '\\') {
                    x = c - HB
                    vx = 0f
                    break
                }
            }
        } else if (x < oldX) {
            val c = floor(x - HB + EPS).toInt()
            if (oldX - HB < c + 1f - EPS) return
            for (r in r0..r1) {
                val ch = tileAt(c, r)
                if (ch == '#' || ch == '/') {
                    x = c + 1f + HB
                    vx = 0f
                    break
                }
            }
        }
    }

    private fun collideY(oldY: Float, dx: Float) {
        val c0 = max(0, floor(x - HB + EPS).toInt())
        val c1 = min(lw - 1, floor(x + HB - EPS).toInt())
        if (c0 > c1) return
        if (vy >= 0f) {
            // Only cross a surface from above. The small horizontal allowance
            // lets a falling ball meet a diagonal surface cleanly.
            val landing = floorInBand(oldY + HB - dx - EPS, y + HB + EPS)
            if (landing.isFinite()) {
                y = landing - HB
                vy = 0f
                onGround = true
                springBoost = false
            }
        } else {
            val row = floor(y - HB).toInt()
            for (col in c0..c1) {
                // Floating (=) platforms are intentionally pass-through from below.
                if (isTerrainTile(tileAt(col, row)) && oldY - HB >= row + 1f - EPS) {
                    y = row + 1f + HB
                    vy = 0f
                    springBoost = false
                    return
                }
            }
        }
    }

    private fun hit(l: Float, t: Float, r: Float, b: Float): Boolean =
        x + HB > l && x - HB < r && y + HB > t && y - HB < b

    private fun checkTiles() {
        val r0 = max(0, floor(y - HB).toInt())
        val r1 = min(lh - 1, floor(y + HB).toInt())
        val c0 = max(0, floor(x - HB).toInt())
        val c1 = min(lw - 1, floor(x + HB).toInt())
        for (r in r0..r1) {
            for (c in c0..c1) {
                when (grid[r][c]) {
                    '^' -> if (hit(c + 0.25f, r + 0.55f, c + 0.75f, r + 1f)) { die(); return }
                    'v' -> if (hit(c + 0.25f, r.toFloat(), c + 0.75f, r + 0.45f)) { die(); return }
                    '~', '!', 'x' -> if (y + HB > r + 0.35f) { die(); return }
                    'a' -> {
                        // Teeth are cosmetic; the forgiving circular hit area is fixed.
                        val dx = x - (c + 0.5f)
                        val dy = y - (r + 0.55f)
                        val radius = HB + SAW_HIT_RADIUS
                        if (dx * dx + dy * dy < radius * radius) { die(); return }
                    }
                    'o' -> { grid[r][c] = ' '; score += 10; audio.sfx("ring") }
                    'C' -> {
                        grid[r][c] = 'c'
                        hasCp = true
                        cpX = c + 0.5f
                        cpY = r + 0.5f
                        audio.sfx("ring")
                    }
                    'b' -> if (vy >= 0f && hit(c + 0.08f, r + 0.40f, c + 0.92f, r + 1f)) {
                        vy = -SPRING_V
                        onGround = false
                        springBoost = true
                        slopeCoasting = false
                        coyote = 0f
                        jumpBuf = 0f
                        audio.sfx("spring")
                    }
                    'G' -> { levelComplete(); return }
                    else -> {}
                }
            }
        }
    }
    // ---------------------------------------------------------------- drawing

    private fun renderFrame(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        when (screen) {
            Screen.GAME -> renderGame(c, w, h)
            else -> renderMenus(c, w, h)
        }
    }

    private fun drawSky(c: Canvas, w: Float, h: Float, theme: Theme, cam: Float) {
        if (lowGraphics) {
            drawLowSky(c, w, h, theme, cam)
            return
        }
        c.drawRect(0f, 0f, w, h, skyPaint)

        // sun / moon glow
        if (theme.deco == 3) {
            val mx = w * 0.78f
            val my = h * 0.18f
            val mr = h * 0.09f
            paint.shader = skyGlow(w, h, 3)
            paint.style = Paint.Style.FILL
            c.save()
            c.translate(mx, my)
            c.drawCircle(0f, 0f, mr * 2.2f, paint)
            c.restore()
            paint.shader = null
            paint.color = Color.rgb(245, 246, 225)
            c.drawCircle(mx, my, mr, paint)
            paint.color = theme.skyTop
            c.drawCircle(mx + mr * 0.35f, my - mr * 0.15f, mr * 0.82f, paint)
            // stars
            paint.color = Color.argb(200, 255, 255, 255)
            var i = 0
            while (i < starPositions.size) {
                c.drawCircle(w * starPositions[i], h * starPositions[i + 1], h * 0.006f, paint)
                i += 2
            }
        } else {
            val sx = w * 0.8f
            val sy = h * 0.2f
            val sr = h * 0.085f
            paint.shader = skyGlow(w, h, theme.deco)
            paint.style = Paint.Style.FILL
            c.save()
            c.translate(sx, sy)
            c.drawCircle(0f, 0f, sr * 2.4f, paint)
            c.restore()
            paint.shader = null
            paint.color = if (theme.deco == 2) Color.rgb(255, 210, 120) else Color.rgb(255, 235, 130)
            c.drawCircle(sx, sy, sr, paint)
        }

        // clouds (parallax)
        paint.style = Paint.Style.FILL
        val cloudColor = theme.cloud
        val baseA = theme.cloudAlpha
        for (i in 0 until 6) {
            val speed = 10f + i * 6f
            val cx = pmod(i * 0.27f * w - cam * (0.05f + i * 0.01f) + time * speed, w + 500f) - 250f
            val cy = h * (0.08f + (i % 3) * 0.09f)
            val r = h * (0.04f + (i % 2) * 0.012f)
            val a = (baseA - (i % 3) * 18).coerceIn(40, 255)
            paint.color = Color.argb(a, Color.red(cloudColor), Color.green(cloudColor), Color.blue(cloudColor))
            c.drawCircle(cx, cy, r, paint)
            c.drawCircle(cx + r * 1.1f, cy + r * 0.15f, r * 1.25f, paint)
            c.drawCircle(cx + r * 2.3f, cy - r * 0.05f, r * 0.95f, paint)
            c.drawCircle(cx + r * 3.1f, cy + r * 0.1f, r * 0.75f, paint)
        }

        // distant skyline / hills
        drawBackdrop(c, w, h, theme, cam)
    }

    /** Cheap, opaque backdrop with a single scenery layer and no animated effects. */
    private fun drawLowSky(c: Canvas, w: Float, h: Float, theme: Theme, cam: Float) {
        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = theme.skyBot
        c.drawRect(0f, 0f, w, h, paint)
        paint.color = if (theme.deco == 3) Color.rgb(245, 246, 225) else Color.rgb(255, 225, 130)
        c.drawCircle(w * 0.8f, h * 0.2f, h * 0.075f, paint)
        val groundY = h * 0.88f
        val spacing = h * 0.28f
        val off = cam * 0.12f
        val first = floor(off / spacing).toInt() - 1
        val last = floor((off + w) / spacing).toInt() + 1
        paint.color = theme.far
        if (theme.deco == 1 || theme.deco == 3) {
            for (k in first..last) {
                val bx = k * spacing - off
                val bh = h * (0.12f + (hash01(k + 3) % 5) * 0.035f)
                c.drawRect(bx, groundY - bh, bx + spacing * 0.85f, groundY, paint)
            }
        } else if (theme.deco == 5) {
            paint.color = theme.mid
            c.drawRect(0f, groundY - h * 0.12f, w, groundY, paint)
        } else {
            path.reset()
            path.moveTo(-spacing, groundY)
            for (k in first..last) {
                val bx = k * spacing - off
                val peak = groundY - h * (0.12f + (hash01(k + 11) % 4) * 0.045f)
                path.lineTo(bx, groundY - h * 0.04f)
                path.lineTo(bx + spacing * 0.5f, peak)
            }
            path.lineTo(w + spacing, groundY)
            path.close()
            c.drawPath(path, paint)
        }
        paint.color = theme.near
        c.drawRect(0f, groundY, w, h, paint)
    }

    private fun drawBackdrop(c: Canvas, w: Float, h: Float, theme: Theme, cam: Float) {
        val groundY = h * 0.88f
        when (theme.deco) {
            1, 3 -> drawCity(c, w, h, groundY, theme, cam)      // city / night city
            4 -> drawCanyon(c, w, h, groundY, theme, cam)
            5 -> drawBeach(c, w, h, groundY, theme, cam)
            else -> drawHills(c, w, h, groundY, theme, cam)      // hills / mountains (sunset)
        }
    }

    private fun drawHills(c: Canvas, w: Float, h: Float, groundY: Float, theme: Theme, cam: Float) {
        // Far/mid hills are anchored to world columns: a hill keeps its shape while
        // it scrolls, instead of being re-seeded from zero whenever the camera wraps.
        paint.style = Paint.Style.FILL
        paint.color = theme.far
        path.reset()
        path.moveTo(-50f, groundY)
        val farStep = h * 0.36f
        val farOff = cam * 0.08f
        val farFirst = floor(farOff / farStep).toInt() - 1
        val farLast = floor((farOff + w) / farStep).toInt() + 2
        for (k in farFirst..farLast) {
            val mid = k * farStep - farOff + farStep * 0.5f
            val peak = groundY - h * (0.18f + (hash01(k + 11) % 3) * 0.07f)
            path.quadTo(mid - h * 0.09f, peak, mid + h * 0.09f, groundY - h * 0.08f)
        }
        path.lineTo(w + 50f, groundY)
        path.close()
        c.drawPath(path, paint)

        // mid hills
        paint.color = theme.mid
        path.reset()
        path.moveTo(-50f, groundY)
        val midStep = h * 0.44f
        val midOff = cam * 0.16f
        val midFirst = floor(midOff / midStep).toInt() - 1
        val midLast = floor((midOff + w) / midStep).toInt() + 2
        for (k in midFirst..midLast) {
            val mx = k * midStep - midOff + midStep * 0.5f
            val peak = groundY - h * (0.1f + (hash01(k + 29) % 2) * 0.06f)
            path.quadTo(mx - h * 0.11f, peak, mx + h * 0.11f, groundY - h * 0.04f)
        }
        path.lineTo(w + 50f, groundY)
        path.close()
        c.drawPath(path, paint)

        // near trees/bushes
        val nearOff = cam * 0.28f
        val spacing = h * 0.18f
        val nearFirst = floor(nearOff / spacing).toInt() - 1
        val nearLast = floor((nearOff + w) / spacing).toInt() + 2
        for (k in nearFirst..nearLast) {
            val x = k * spacing - nearOff
            val bh = h * (0.05f + (hash01(k + 47) % 3) * 0.018f)
            val bw = h * 0.06f
            paint.color = theme.near
            c.drawCircle(x, groundY - bh * 0.4f, bw, paint)
            c.drawCircle(x + bw * 0.7f, groundY - bh * 0.2f, bw * 0.8f, paint)
            c.drawCircle(x - bw * 0.7f, groundY - bh * 0.2f, bw * 0.8f, paint)
            // trunk
            paint.color = Color.rgb(110, 75, 45)
            c.drawRect(x - bw * 0.12f, groundY - bh * 0.2f, x + bw * 0.12f, groundY, paint)
        }

        // ground strip
        paint.style = Paint.Style.FILL
        paint.color = theme.ground
        c.drawRect(0f, groundY, w, h, paint)
        paint.color = theme.groundTop
        c.drawRect(0f, groundY, w, groundY + h * 0.025f, paint)
    }

    private fun drawCity(c: Canvas, w: Float, h: Float, groundY: Float, theme: Theme, cam: Float) {
        paint.style = Paint.Style.FILL
        // far buildings
        drawBuildingRow(c, w, h, groundY, theme.far, cam * 0.1f, h * 0.22f, h * 0.14f, 0, theme.deco == 3)
        // mid buildings
        drawBuildingRow(c, w, h, groundY, theme.mid, cam * 0.2f, h * 0.28f, h * 0.11f, 1, theme.deco == 3)
        // near buildings
        drawBuildingRow(c, w, h, groundY, theme.near, cam * 0.32f, h * 0.2f, h * 0.09f, 2, theme.deco == 3)

        // road/ground
        paint.color = theme.ground
        c.drawRect(0f, groundY, w, h, paint)
        paint.color = Color.rgb(90, 90, 100)
        c.drawRect(0f, groundY, w, groundY + h * 0.035f, paint)
        // road dashes
        paint.color = Color.rgb(240, 210, 80)
        val dashStep = h * 0.18f
        val dashOff = cam * 0.5f
        val dashFirst = floor(dashOff / dashStep).toInt() - 1
        val dashLast = floor((dashOff + w) / dashStep).toInt() + 2
        for (k in dashFirst..dashLast) {
            val dx = k * dashStep - dashOff
            c.drawRect(dx, groundY + h * 0.06f, dx + h * 0.08f, groundY + h * 0.075f, paint)
        }
    }

    private fun drawBuildingRow(c: Canvas, w: Float, h: Float, groundY: Float, color: Int,
                                offset: Float, maxH: Float, baseW: Float, seed: Int, lit: Boolean) {
        // Each building's size and window pattern come from its world column, so
        // scrolling reveals new buildings instead of reshuffling the current row.
        val spacing = baseW * 1.15f
        val first = floor(offset / spacing).toInt() - 1
        val last = floor((offset + w) / spacing).toInt() + 2
        val salt = seed * 997
        for (k in first..last) {
            val x = k * spacing - offset
            val h1 = hash01(k * 3 + salt)
            val h2 = hash01(k * 3 + salt + 1)
            val bh = maxH * (0.45f + (h1 % 60) / 100f)
            val bw = baseW * (0.7f + (h2 % 50) / 100f)
            paint.style = Paint.Style.FILL
            paint.color = color
            c.drawRect(x, groundY - bh, x + bw, groundY, paint)
            // windows
            if (lit) {
                val win = Color.rgb(255, 235, 140)
                val winOff = Color.rgb(60, 70, 110)
                val cols = max(1, (bw / (h * 0.03f)).toInt())
                val rows = max(1, (bh / (h * 0.04f)).toInt())
                val ww = bw / (cols * 2f + 1f)
                val wh = bh / (rows * 2.5f + 1f)
                for (rr in 0 until rows) {
                    for (cc in 0 until cols) {
                        val on = ((h1 + rr * 13 + cc * 7) % 3) != 0
                        paint.color = if (on) win else winOff
                        val wx = x + ww + cc * ww * 2f
                        val wy = groundY - bh + wh + rr * wh * 2.2f
                        c.drawRect(wx, wy, wx + ww, wy + wh, paint)
                    }
                }
            } else {
                paint.color = Color.argb(60, 255, 255, 255)
                val cols = max(1, (bw / (h * 0.03f)).toInt())
                val rows = max(1, (bh / (h * 0.04f)).toInt())
                val ww = bw / (cols * 2f + 1f)
                val wh = bh / (rows * 2.5f + 1f)
                for (rr in 0 until rows) {
                    for (cc in 0 until cols) {
                        val wx = x + ww + cc * ww * 2f
                        val wy = groundY - bh + wh + rr * wh * 2.2f
                        c.drawRect(wx, wy, wx + ww, wy + wh, paint)
                    }
                }
            }
            // roof detail for some
            if (h2 % 3 == 0) {
                paint.color = color
                c.drawRect(x + bw * 0.35f, groundY - bh - h * 0.03f, x + bw * 0.65f, groundY - bh, paint)
            }
        }
    }

    private fun drawCanyon(c: Canvas, w: Float, h: Float, groundY: Float, theme: Theme, cam: Float) {
        paint.style = Paint.Style.FILL
        // far mesas
        drawMesaRow(c, w, h, groundY, theme.far, cam * 0.08f, h * 0.25f, h * 0.28f, 0)
        drawMesaRow(c, w, h, groundY, theme.mid, cam * 0.18f, h * 0.18f, h * 0.22f, 3)
        // ground
        paint.color = theme.ground
        c.drawRect(0f, groundY, w, h, paint)
        paint.color = theme.groundTop
        c.drawRect(0f, groundY, w, groundY + h * 0.025f, paint)
        // cacti
        val nearOff = cam * 0.3f
        val spacing = h * 0.25f
        val first = floor(nearOff / spacing).toInt() - 1
        val last = floor((nearOff + w) / spacing).toInt() + 2
        for (k in first..last) {
            val x = k * spacing - nearOff
            drawCactus(c, x, groundY, h * (0.07f + (hash01(k + 71) % 2) * 0.02f), theme.near)
        }
    }

    private fun drawMesaRow(c: Canvas, w: Float, h: Float, groundY: Float, color: Int, offset: Float, maxH: Float, baseW: Float, seed: Int) {
        val spacing = baseW * 1.3f
        val first = floor(offset / spacing).toInt() - 1
        val last = floor((offset + w) / spacing).toInt() + 2
        val salt = seed * 313
        for (k in first..last) {
            val x = k * spacing - offset
            val h1 = hash01(k * 2 + salt)
            val h2 = hash01(k * 2 + salt + 1)
            val mh = maxH * (0.5f + (h1 % 50) / 100f)
            val mw = baseW * (0.6f + (h2 % 50) / 100f)
            val topW = mw * 0.55f
            val cx = x + mw / 2f
            path.reset()
            path.moveTo(x, groundY)
            path.lineTo(cx - topW / 2f, groundY - mh)
            path.lineTo(cx + topW / 2f, groundY - mh)
            path.lineTo(x + mw, groundY)
            path.close()
            paint.color = color
            c.drawPath(path, paint)
            // flat top highlight
            paint.color = Color.argb(40, 255, 255, 255)
            c.drawRect(cx - topW / 2f, groundY - mh, cx + topW / 2f, groundY - mh + h * 0.015f, paint)
        }
    }

    private fun drawCactus(c: Canvas, x: Float, groundY: Float, size: Float, color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(60, 130, 70)
        val sw = size * 0.22f
        c.drawRoundRect(x - sw / 2f, groundY - size, x + sw / 2f, groundY, sw / 2f, sw / 2f, paint)
        // arms
        c.drawRoundRect(x - sw * 1.8f, groundY - size * 0.65f, x - sw / 2f, groundY - size * 0.5f, sw / 3f, sw / 3f, paint)
        c.drawRoundRect(x - sw * 1.8f, groundY - size * 0.85f, x - sw * 1.3f, groundY - size * 0.5f, sw / 3f, sw / 3f, paint)
        c.drawRoundRect(x + sw / 2f, groundY - size * 0.55f, x + sw * 1.8f, groundY - size * 0.4f, sw / 3f, sw / 3f, paint)
        c.drawRoundRect(x + sw * 1.3f, groundY - size * 0.75f, x + sw * 1.8f, groundY - size * 0.4f, sw / 3f, sw / 3f, paint)
    }

    private fun drawBeach(c: Canvas, w: Float, h: Float, groundY: Float, theme: Theme, cam: Float) {
        paint.style = Paint.Style.FILL
        // distant water band
        paint.color = theme.mid
        c.drawRect(0f, groundY - h * 0.12f, w, groundY, paint)
        // waves
        paint.color = Color.argb(120, 255, 255, 255)
        val waveStep = h * 0.3f
        val waveOff = cam * 0.2f
        val waveFirst = floor(waveOff / waveStep).toInt() - 1
        val waveLast = floor((waveOff + w) / waveStep).toInt() + 2
        for (k in waveFirst..waveLast) {
            val wx = k * waveStep - waveOff
            c.drawRect(wx, groundY - h * 0.06f, wx + h * 0.12f, groundY - h * 0.05f, paint)
        }
        // far hills/island
        paint.color = theme.far
        path.reset()
        path.moveTo(w * 0.55f, groundY - h * 0.1f)
        path.quadTo(w * 0.7f, groundY - h * 0.28f, w * 0.85f, groundY - h * 0.1f)
        path.close()
        c.drawPath(path, paint)

        // sand ground
        paint.color = theme.near
        c.drawRect(0f, groundY, w, h, paint)
        paint.color = theme.groundTop
        c.drawRect(0f, groundY, w, groundY + h * 0.02f, paint)

        // palms (anchored to world columns so they never re-seed while scrolling)
        val nearOff = cam * 0.3f
        val spacing = h * 0.35f
        val first = floor(nearOff / spacing).toInt() - 1
        val last = floor((nearOff + w) / spacing).toInt() + 2
        for (k in first..last) {
            val x = k * spacing - nearOff
            drawPalm(c, x, groundY, h * (0.16f + (hash01(k + 89) % 2) * 0.03f))
        }
    }

    private fun drawPalm(c: Canvas, x: Float, groundY: Float, size: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size * 0.08f
        paint.color = Color.rgb(140, 100, 55)
        path.reset()
        path.moveTo(x, groundY)
        path.quadTo(x + size * 0.08f, groundY - size * 0.5f, x - size * 0.05f, groundY - size)
        c.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(55, 150, 70)
        val topX = x - size * 0.05f
        val topY = groundY - size
        for (k in 0 until 5) {
            val ang = -2.2f + k * 1.1f
            val lx = topX + kotlin.math.cos(ang) * size * 0.55f
            val ly = topY + kotlin.math.sin(ang) * size * 0.28f + size * 0.1f
            path.reset()
            path.moveTo(topX, topY)
            path.quadTo((topX + lx) / 2f, (topY + ly) / 2f - size * 0.08f, lx, ly)
            path.quadTo((topX + lx) / 2f, (topY + ly) / 2f + size * 0.04f, topX, topY)
            c.drawPath(path, paint)
        }
    }
    private fun renderMenus(c: Canvas, w: Float, h: Float) {
        val frame = menuFrame(w, h)
        val visibleUnlocked = if (unlockAll) LEVELS.size else unlocked
        when (screen) {
            Screen.MENU -> menuArt.drawHome(c, frame, best, visibleUnlocked, LEVELS.size, time, lowGraphics)
            Screen.LEVELS -> menuArt.drawSection(c, frame, "Select level", visibleUnlocked, LEVELS.size)
            Screen.SETTINGS -> menuArt.drawSection(c, frame, "Settings")
            else -> return
        }
        for (b in currentButtons()) {
            val kind = when {
                b.id >= B_LEVEL_BASE -> MenuButtonKind.LEVEL
                b.id == B_PLAY -> MenuButtonKind.PLAY
                b.id == B_LEVELS -> MenuButtonKind.LEVELS
                b.id == B_SETTINGS -> MenuButtonKind.SETTINGS
                b.id == B_QUIT -> MenuButtonKind.QUIT
                b.id == B_BACK -> MenuButtonKind.BACK
                else -> MenuButtonKind.OPTION
            }
            val accent = if (b.id >= B_LEVEL_BASE) themeForLevel(b.id - B_LEVEL_BASE).skyTop else Color.TRANSPARENT
            menuArt.drawButton(c, b.rect, b.label, kind, b.enabled, accent)
        }
    }

    private fun drawUiBtn(c: Canvas, b: Btn) {
        val rad = b.rect.height() * 0.3f
        // shadow
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(50, 0, 0, 0)
        rect.set(b.rect.left + 3f, b.rect.top + 4f, b.rect.right + 3f, b.rect.bottom + 4f)
        c.drawRoundRect(rect, rad, rad, paint)

        val base = if (!b.enabled) Color.rgb(170, 175, 180)
            else if (b.id >= B_LEVEL_BASE) {
                val idx = b.id - B_LEVEL_BASE
                val th = themeForLevel(idx)
                if (idx < unlocked - 1) Color.rgb(120, 200, 130) else th.skyTop
            } else Color.rgb(255, 250, 240)
        paint.color = base
        c.drawRoundRect(b.rect, rad, rad, paint)

        // top sheen
        paint.color = Color.argb(55, 255, 255, 255)
        rect.set(b.rect.left + 4f, b.rect.top + 3f, b.rect.right - 4f, b.rect.centerY())
        c.drawRoundRect(rect, rad, rad, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(3f, b.rect.height() * 0.05f)
        paint.color = if (b.enabled) Color.rgb(35, 45, 80) else Color.rgb(120, 120, 130)
        c.drawRoundRect(b.rect, rad, rad, paint)

        // level number color marker for level buttons
        if (b.id >= B_LEVEL_BASE && b.enabled) {
            val idx = b.id - B_LEVEL_BASE
            val th = themeForLevel(idx)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(60, Color.red(th.skyTop), Color.green(th.skyTop), Color.blue(th.skyTop))
            c.drawRoundRect(b.rect, rad, rad, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = if (b.enabled) Color.rgb(25, 35, 70) else Color.rgb(120, 120, 130)
        fitText(c, b.label, b.rect.centerX(), b.rect.centerY(), b.rect.width() * 0.88f, b.rect.height() * 0.45f)
    }

    private fun fitText(c: Canvas, text: String, cx: Float, cy: Float, maxW: Float, size: Float) {
        paint.textSize = size
        val tw = paint.measureText(text)
        if (tw > maxW) paint.textSize = size * maxW / tw
        paint.textAlign = Paint.Align.CENTER
        c.drawText(text, cx, cy - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun renderGame(c: Canvas, w: Float, h: Float) {
        val ts = h / lh
        val theme = themeForLevel(levelIndex)
        val camX = (x * ts - w / 2f).coerceIn(0f, max(0f, lw * ts - w))

        drawSky(c, w, h, theme, camX)

        val c0 = max(0, floor(camX / ts).toInt())
        val c1 = min(lw - 1, floor((camX + w) / ts).toInt())

        // Only visible objects are submitted. Low mode combines adjacent blocks
        // into one ground strip; smooth mode uses four reusable block sprites.
        if (!lowGraphics) {
            drawBgProps(c, w, h, ts, camX, theme)
            ensureBlockSprites(ts, theme)
        }
        for (r in 0 until lh) {
            var col = c0
            while (col <= c1) {
                val ch = grid[r][col]
                if (lowGraphics && ch == '#') {
                    val exposed = blockTopExposed(col, r)
                    val start = col
                    do {
                        col++
                    } while (col <= c1 && grid[r][col] == '#' && blockTopExposed(col, r) == exposed)
                    drawGroundStrip(c, start * ts - camX, r * ts, col * ts - camX, ts, theme, exposed)
                    continue
                }
                if (ch != ' ' && ch != 'S') {
                    drawTile(c, ch, col, r, col * ts - camX, r * ts, ts, theme)
                }
                col++
            }
        }

        if (!lowGraphics) drawGoalGlow(c, ts, camX)

        if (state != State.DEAD && state != State.GAME_OVER) {
            val shadowY = if (lowGraphics) null else findShadowSurfaceY(x, y, ts)
            drawBallAt(c, x * ts - camX, y * ts, HB * ts, angle, shadowY, shadowY != null)
        }

        drawHud(c, w, h, ts, theme)
        drawControls(c)
        drawOverlay(c, w, h, ts)
    }

    private fun drawBgProps(c: Canvas, w: Float, h: Float, ts: Float, camX: Float, theme: Theme) {
        // subtle distant props anchored to world for depth
        paint.style = Paint.Style.FILL
        // Cull the decorative world columns before looping, not after.
        val minWorldCol = max(2, floor((camX * 0.5f - w * 0.1f - 100f) / ts).toInt())
        val maxWorldCol = min(lw - 3, floor((camX * 0.5f - w * 0.1f + w + 100f) / ts).toInt())
        var i = 2 + ((minWorldCol - 2) / 7) * 7
        while (i <= maxWorldCol) {
            val wx = i * ts - camX * 0.5f + w * 0.1f
            if (wx > -100f && wx < w + 100f) {
                when (theme.deco) {
                    1, 3 -> {
                        // small streetlight
                        paint.color = Color.argb(60, 60, 70, 90)
                        c.drawRect(wx - ts * 0.04f, h * 0.55f, wx + ts * 0.04f, h * 0.88f, paint)
                        paint.color = if (theme.deco == 3) Color.argb(120, 255, 240, 160) else Color.argb(50, 255, 255, 200)
                        c.drawCircle(wx, h * 0.54f, ts * 0.12f, paint)
                    }
                    4 -> {
                        paint.color = Color.argb(70, 120, 85, 50)
                        c.drawCircle(wx, h * 0.82f, ts * 0.25f, paint)
                    }
                    5 -> {
                        // small buoy/post
                        paint.color = Color.argb(70, 180, 120, 80)
                        c.drawRect(wx - ts * 0.05f, h * 0.72f, wx + ts * 0.05f, h * 0.88f, paint)
                    }
                    else -> {
                        paint.color = Color.argb(55, 40, 120, 50)
                        c.drawCircle(wx, h * 0.84f, ts * 0.3f, paint)
                        c.drawCircle(wx + ts * 0.2f, h * 0.86f, ts * 0.22f, paint)
                    }
                }
            }
            i += 7
        }
    }

    private fun drawGoalGlow(c: Canvas, ts: Float, camX: Float) {
        if (goalCol < 0) return
        val gx = goalCol * ts - camX + ts / 2f
        if (gx < -ts * 2f || gx > width + ts * 2f) return
        val gy = goalRow * ts + ts / 2f
        val pulse = 0.5f + 0.5f * sin(time * 4f)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb((40 + 40 * pulse).toInt(), 100, 255, 140)
        c.drawCircle(gx, gy, ts * (0.8f + 0.15f * pulse), paint)
    }

    private fun drawTile(c: Canvas, ch: Char, col: Int, r: Int, l: Float, t: Float, ts: Float, theme: Theme) {
        when (ch) {
            '#' -> drawBlock(c, col, r, l, t, ts, theme)
            '=' -> drawPlatform(c, col, r, l, t, ts, theme)
            '/' , '\\' -> drawSlope(c, ch, l, t, ts, theme)
            '^' -> drawSpikeUp(c, l, t, ts)
            'v' -> drawSpikeDown(c, l, t, ts)
            '~' -> drawWater(c, col, r, l, t, ts)
            '!' -> drawLava(c, col, r, l, t, ts)
            'a' -> drawSaw(c, col, l, t, ts)
            'x' -> drawPit(c, col, r, l, t, ts)
            'o' -> drawRing(c, col, l, t, ts)
            'b' -> drawSpring(c, l, t, ts)
            'G' -> drawGoal(c, col, r, l, t, ts)
            'C', 'c' -> drawCheckpoint(c, ch, l, t, ts)
        }
    }

    private fun drawBlock(c: Canvas, col: Int, r: Int, l: Float, t: Float, ts: Float, theme: Theme) {
        val topExposed = blockTopExposed(col, r)
        val alternate = (r + col) % 2 == 0
        val index = (if (topExposed) 2 else 0) + (if (alternate) 1 else 0)
        val sprite = blockSprites[index]
        if (sprite != null) {
            blockDst.set(l, t, l + ts + 0.5f, t + ts + 0.5f)
            c.drawBitmap(sprite, null, blockDst, blockPaint)
        } else {
            drawBlockArt(c, l, t, ts, theme, topExposed, alternate)
        }
    }

    private fun blockTopExposed(col: Int, row: Int): Boolean =
        row == 0 || !isTerrainTile(grid[row - 1][col])

    private fun ensureBlockSprites(ts: Float, theme: Theme) {
        val size = ts.toInt().coerceIn(16, 128)
        if (size == blockSpriteSize && theme == blockSpriteTheme) return
        blockSpriteSize = size
        blockSpriteTheme = theme
        // Release references rather than recycling bitmaps still in a GPU display list.
        blockSprites.fill(null)
        try {
            for (i in blockSprites.indices) {
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                bitmap.density = Bitmap.DENSITY_NONE
                paint.shader = null
                drawBlockArt(Canvas(bitmap), 0f, 0f, size.toFloat(), theme, i >= 2, i % 2 == 1)
                blockSprites[i] = bitmap
            }
        } catch (_: OutOfMemoryError) {
            // Tiny cache is optional; direct drawing remains available.
            blockSprites.fill(null)
        }
    }

    private fun drawGroundStrip(c: Canvas, l: Float, t: Float, right: Float, ts: Float, theme: Theme, exposed: Boolean) {
        paint.style = Paint.Style.FILL
        paint.color = theme.ground
        c.drawRect(l, t, right + 1f, t + ts + 1f, paint)
        if (exposed) {
            paint.color = theme.groundTop
            c.drawRect(l, t, right + 1f, t + ts * 0.20f, paint)
        }
    }

    private fun drawBlockArt(c: Canvas, l: Float, t: Float, ts: Float, theme: Theme, topExposed: Boolean, alternate: Boolean) {
        // body
        paint.style = Paint.Style.FILL
        paint.color = theme.ground
        c.drawRect(l, t, l + ts + 1f, t + ts + 1f, paint)
        // darker bottom shading
        paint.color = theme.groundDark
        c.drawRect(l, t + ts * 0.65f, l + ts + 1f, t + ts + 1f, paint)
        // brick lines
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, ts * 0.04f)
        paint.color = Color.argb(70, 0, 0, 0)
        c.drawRect(l, t, l + ts, t + ts, paint)
        c.drawLine(l, t + ts * 0.5f, l + ts, t + ts * 0.5f, paint)
        val mid = if (alternate) ts * 0.5f else ts * 0.25f
        c.drawLine(l + mid, t, l + mid, t + ts * 0.5f, paint)
        val mid2 = if (alternate) ts * 0.25f else ts * 0.5f
        c.drawLine(l + mid2, t + ts * 0.5f, l + mid2, t + ts, paint)

        if (topExposed) {
            // grass cap
            paint.style = Paint.Style.FILL
            paint.color = theme.groundTop
            c.drawRect(l - 1f, t, l + ts + 2f, t + ts * 0.22f, paint)
            // grass tufts
            paint.color = Color.argb(120, 255, 255, 255)
            c.drawRect(l + ts * 0.1f, t + ts * 0.04f, l + ts * 0.35f, t + ts * 0.1f, paint)
            c.drawRect(l + ts * 0.6f, t + ts * 0.05f, l + ts * 0.82f, t + ts * 0.11f, paint)
            // grass edge highlight
            paint.color = Color.argb(90, 0, 0, 0)
            c.drawRect(l, t + ts * 0.2f, l + ts + 1f, t + ts * 0.26f, paint)
        }
    }

    /** Thin, distinct ledges communicate that these platforms can be jumped through. */
    private fun drawPlatform(c: Canvas, col: Int, row: Int, l: Float, t: Float, ts: Float, theme: Theme) {
        paint.style = Paint.Style.FILL
        paint.color = theme.groundDark
        c.drawRect(l, t, l + ts + 1f, t + ts * 0.26f, paint)
        paint.color = theme.groundTop
        c.drawRect(l, t, l + ts + 1f, t + ts * 0.09f, paint)
        paint.color = Color.rgb(218, 220, 224)
        c.drawCircle(l + ts * 0.5f, t + ts * 0.17f, ts * 0.045f, paint)
        paint.color = theme.groundDark
        if (tileAt(col - 1, row) != '=') {
            c.drawRect(l, t, l + ts * 0.10f, t + ts * 0.33f, paint)
        }
        if (tileAt(col + 1, row) != '=') {
            c.drawRect(l + ts * 0.90f, t, l + ts, t + ts * 0.33f, paint)
        }
    }

    private fun drawSlope(c: Canvas, ch: Char, l: Float, t: Float, ts: Float, theme: Theme) {
        path.reset()
        if (ch == '/') {
            // Ramp rises from left to right.
            path.moveTo(l, t + ts)
            path.lineTo(l + ts, t)
            path.lineTo(l + ts, t + ts)
        } else {
            // Ramp falls from left to right.
            path.moveTo(l, t)
            path.lineTo(l, t + ts)
            path.lineTo(l + ts, t + ts)
        }
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = theme.ground
        c.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, ts * 0.035f)
        paint.color = theme.groundDark
        c.drawPath(path, paint)
        paint.strokeWidth = max(2f, ts * 0.12f)
        paint.color = theme.groundTop
        if (ch == '/') c.drawLine(l, t + ts, l + ts, t, paint)
        else c.drawLine(l, t, l + ts, t + ts, paint)
    }

    private fun drawSpikeUp(c: Canvas, l: Float, t: Float, ts: Float) {
        // base
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(130, 130, 140)
        c.drawRect(l + ts * 0.05f, t + ts * 0.85f, l + ts * 0.95f, t + ts, paint)
        // spikes
        val spikes = 3
        val sw = ts * 0.8f / spikes
        for (i in 0 until spikes) {
            val sx = l + ts * 0.1f + i * sw
            path.reset()
            path.moveTo(sx, t + ts * 0.86f)
            path.lineTo(sx + sw / 2f, t + ts * 0.28f)
            path.lineTo(sx + sw, t + ts * 0.86f)
            path.close()
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(210, 215, 225)
            c.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1f, ts * 0.03f)
            paint.color = Color.rgb(90, 95, 110)
            c.drawPath(path, paint)
        }
    }

    private fun drawSpikeDown(c: Canvas, l: Float, t: Float, ts: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(130, 130, 140)
        c.drawRect(l + ts * 0.05f, t, l + ts * 0.95f, t + ts * 0.15f, paint)
        val spikes = 3
        val sw = ts * 0.8f / spikes
        for (i in 0 until spikes) {
            val sx = l + ts * 0.1f + i * sw
            path.reset()
            path.moveTo(sx, t + ts * 0.14f)
            path.lineTo(sx + sw / 2f, t + ts * 0.72f)
            path.lineTo(sx + sw, t + ts * 0.14f)
            path.close()
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(210, 215, 225)
            c.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1f, ts * 0.03f)
            paint.color = Color.rgb(90, 95, 110)
            c.drawPath(path, paint)
        }
    }

    private fun drawWater(c: Canvas, col: Int, row: Int, l: Float, t: Float, ts: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(190, 30, 140, 220)
        val surface = tileAt(col, row - 1) != '~'
        c.drawRect(l, t + (if (surface) ts * 0.18f else 0f), l + ts + 1f, t + ts + 1f, paint)
        if (!surface) return
        // surface wave
        val wob = if (lowGraphics) 0f else sin(time * 3f + col * 0.8f) * ts * 0.06f
        paint.color = Color.argb(210, 90, 190, 245)
        c.drawRect(l, t + ts * 0.18f + wob, l + ts + 1f, t + ts * 0.36f + wob, paint)
        paint.color = Color.argb(120, 200, 240, 255)
        c.drawRect(l + ts * 0.1f, t + ts * 0.24f + wob, l + ts * 0.45f, t + ts * 0.3f + wob, paint)
        if (lowGraphics) return
        // bubbles
        paint.color = Color.argb(80, 220, 245, 255)
        val by = t + ts * (0.6f - ((time * 0.4f + col * 0.2f) % 0.4f))
        c.drawCircle(l + ts * 0.6f, by, ts * 0.05f, paint)
    }

    private fun drawLava(c: Canvas, col: Int, row: Int, l: Float, t: Float, ts: Float) {
        val surface = tileAt(col, row - 1) != '!'
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(184, 48, 20)
        c.drawRect(l, t + (if (surface) ts * 0.18f else 0f), l + ts + 1f, t + ts + 1f, paint)
        if (surface) {
            paint.color = Color.rgb(255, 148, 34)
            c.drawRect(l, t + ts * 0.18f, l + ts + 1f, t + ts * 0.36f, paint)
            paint.color = Color.rgb(255, 218, 91)
            val shimmer = if (lowGraphics) 0f else sin(time * 4f + col) * ts * 0.04f
            c.drawRect(l + ts * 0.08f, t + ts * 0.23f + shimmer, l + ts * 0.63f, t + ts * 0.30f + shimmer, paint)
        }
    }

    /** Stationary hazard with rotating teeth, not a physically moving enemy. */
    private fun drawSaw(c: Canvas, col: Int, l: Float, t: Float, ts: Float) {
        val cx = l + ts * 0.5f
        val cy = t + ts * 0.55f
        val radius = ts * 0.37f
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(70, 72, 81)
        c.drawRect(cx - ts * 0.12f, cy, cx + ts * 0.12f, t + ts, paint)
        c.save()
        c.translate(cx, cy)
        if (!lowGraphics) c.rotate(time * 180f + col * 29f)
        c.scale(radius, radius)
        paint.color = Color.rgb(218, 222, 230)
        c.drawPath(sawPath, paint)
        c.restore()
        paint.color = Color.rgb(85, 89, 101)
        c.drawCircle(cx, cy, radius * 0.60f, paint)
        paint.color = Color.rgb(236, 102, 55)
        c.drawCircle(cx, cy, radius * 0.25f, paint)
    }

    private fun drawPit(c: Canvas, col: Int, row: Int, l: Float, t: Float, ts: Float) {
        // Dark, clearly visible lethal pit tile used for open voids between platforms.
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(18, 24, 42)
        c.drawRect(l, t, l + ts + 1f, t + ts + 1f, paint)
        paint.color = Color.rgb(35, 44, 68)
        c.drawRect(l + ts * 0.12f, t + ts * 0.2f, l + ts * 0.88f, t + ts, paint)
        if (tileAt(col, row - 1) != 'x') {
            paint.color = Color.argb(120, 105, 115, 140)
            c.drawRect(l, t, l + ts + 1f, t + ts * 0.08f, paint)
        }
        paint.color = Color.argb(150, 8, 12, 24)
        val notch = if (col % 2 == 0) 0.28f else 0.72f
        c.drawRect(l + ts * notch, t + ts * 0.25f, l + ts * (notch + 0.08f), t + ts * 0.86f, paint)
    }

    private fun drawRing(c: Canvas, col: Int, l: Float, t: Float, ts: Float) {
        val pulse = if (lowGraphics) 1f else 1f + 0.12f * sin(time * 5f + col)
        val cx = l + ts / 2f
        val cy = t + ts / 2f
        val r = ts * 0.24f * pulse
        // glow
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(50, 255, 220, 80)
        c.drawCircle(cx, cy, r * 1.7f, paint)
        // ring
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = ts * 0.1f
        paint.color = Color.rgb(255, 200, 40)
        c.drawCircle(cx, cy, r, paint)
        paint.strokeWidth = ts * 0.04f
        paint.color = Color.rgb(255, 245, 170)
        c.drawCircle(cx, cy, r - ts * 0.03f, paint)
        // sparkle
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(200, 255, 255, 255)
        c.drawCircle(cx - r * 0.35f, cy - r * 0.35f, ts * 0.04f, paint)
    }

    private fun drawSpring(c: Canvas, l: Float, t: Float, ts: Float) {
        // base
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(80, 80, 90)
        c.drawRoundRect(l + ts * 0.1f, t + ts * 0.82f, l + ts * 0.9f, t + ts + 1f, ts * 0.05f, ts * 0.05f, paint)
        // coil
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = ts * 0.07f
        paint.color = Color.rgb(255, 170, 30)
        val left = l + ts * 0.28f
        val right = l + ts * 0.72f
        for (i in 0..2) {
            val yy = t + ts * (0.78f - i * 0.12f)
            c.drawLine(left, yy, right, yy - ts * 0.06f, paint)
            c.drawLine(right, yy - ts * 0.06f, left, yy - ts * 0.12f, paint)
        }
        // cap
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(230, 50, 50)
        c.drawRoundRect(l + ts * 0.08f, t + ts * 0.4f, l + ts * 0.92f, t + ts * 0.56f, ts * 0.06f, ts * 0.06f, paint)
        paint.color = Color.rgb(255, 120, 120)
        c.drawRect(l + ts * 0.15f, t + ts * 0.43f, l + ts * 0.55f, t + ts * 0.48f, paint)
    }

    private fun drawGoal(c: Canvas, col: Int, r: Int, l: Float, t: Float, ts: Float) {
        // pole
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(190, 190, 200)
        c.drawRoundRect(l + ts * 0.42f, t, l + ts * 0.58f, t + ts + 1f, ts * 0.04f, ts * 0.04f, paint)
        paint.color = Color.rgb(140, 140, 150)
        c.drawRect(l + ts * 0.5f, t, l + ts * 0.58f, t + ts + 1f, paint)
        // flag on top segment
        if (r == 0 || grid[r - 1][col] != 'G') {
            val wave = sin(time * 4f) * ts * 0.06f
            path.reset()
            path.moveTo(l + ts * 0.58f, t + ts * 0.05f)
            path.lineTo(l + ts * 1.05f, t + ts * 0.28f + wave)
            path.lineTo(l + ts * 0.58f, t + ts * 0.52f)
            path.close()
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(60, 210, 100)
            c.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1f, ts * 0.03f)
            paint.color = Color.rgb(30, 130, 60)
            c.drawPath(path, paint)
            // knob
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(255, 215, 80)
            c.drawCircle(l + ts * 0.5f, t + ts * 0.02f, ts * 0.08f, paint)
        }
        // base
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(120, 120, 130)
        c.drawRect(l + ts * 0.2f, t + ts * 0.9f, l + ts * 0.8f, t + ts + 1f, paint)
    }

    private fun drawCheckpoint(c: Canvas, ch: Char, l: Float, t: Float, ts: Float) {
        val active = ch == 'c'
        // pole
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(150, 150, 160)
        c.drawRect(l + ts * 0.44f, t + ts * 0.1f, l + ts * 0.54f, t + ts + 1f, paint)
        // flag
        path.reset()
        path.moveTo(l + ts * 0.54f, t + ts * 0.12f)
        path.lineTo(l + ts * 0.95f, t + ts * 0.3f)
        path.lineTo(l + ts * 0.54f, t + ts * 0.48f)
        path.close()
        paint.color = if (active) Color.rgb(70, 210, 110) else Color.rgb(255, 150, 40)
        c.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1f, ts * 0.03f)
        paint.color = if (active) Color.rgb(30, 130, 60) else Color.rgb(180, 90, 10)
        c.drawPath(path, paint)
        // base
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(120, 120, 130)
        c.drawRect(l + ts * 0.25f, t + ts * 0.9f, l + ts * 0.75f, t + ts + 1f, paint)
    }
    private fun findShadowSurfaceY(worldX: Float, ballY: Float, ts: Float): Float? {
        val col = floor(worldX).toInt()
        if (col !in 0 until lw) return null
        var row = max(0, floor(ballY + HB).toInt() - 1)
        while (row < lh) {
            when (val tile = grid[row][col]) {
                '#' -> return row * ts
                '=' -> if (row >= ballY + HB - EPS) return row * ts
                '/', '\\' -> return slopeSurface(row, col, tile, worldX) * ts
                '~', '!' -> return row * ts + ts * 0.18f // water surface
                'x' -> return null // no cast shadow over an open pit
            }
            row++
        }
        return null
    }

    private fun drawBallAt(
        c: Canvas, bx: Float, by: Float, br: Float, ang: Float,
        shadowY: Float? = null, drawShadow: Boolean = true
    ) {
        // The shadow stays on the terrain below the ball and softens as the ball rises.
        if (drawShadow && !lowGraphics) {
            val surfaceY = shadowY ?: (by + br)
            val height = max(0f, surfaceY - (by + br))
            val air = (height / (br * 7f)).coerceIn(0f, 1f)
            val rx = br * (0.82f + air * 0.28f)
            val ry = br * (0.16f + air * 0.08f)
            val alpha = (72f - air * 48f).toInt()
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(alpha, 0, 0, 0)
            c.drawOval(bx - rx, surfaceY - ry, bx + rx, surfaceY + ry, paint)
        }

        // body
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(225, 40, 40)
        c.drawCircle(bx, by, br, paint)
        // shading (cached shader positioned via canvas translate)
        if (!lowGraphics) {
            paint.shader = ballShader(br)
            c.save()
            c.translate(bx, by)
            c.drawCircle(0f, 0f, br, paint)
            c.restore()
            paint.shader = null
        }

        c.save()
        c.rotate(Math.toDegrees(ang.toDouble()).toFloat(), bx, by)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = br * 0.18f
        paint.color = Color.rgb(120, 10, 10)
        c.drawLine(bx - br * 0.7f, by, bx + br * 0.7f, by, paint)
        c.drawLine(bx, by - br * 0.7f, bx, by + br * 0.7f, paint)
        c.restore()

        // highlight
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(180, 255, 255, 255)
        c.drawCircle(bx - br * 0.35f, by - br * 0.38f, br * 0.22f, paint)
        paint.color = Color.argb(70, 255, 255, 255)
        c.drawCircle(bx - br * 0.15f, by - br * 0.15f, br * 0.45f, paint)

        // outline
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = br * 0.08f
        paint.color = Color.rgb(100, 10, 10)
        c.drawCircle(bx, by, br, paint)
    }

    private fun drawHud(c: Canvas, w: Float, h: Float, ts: Float, theme: Theme) {
        val m = max(ts * 0.18f, h * 0.02f)
        val top = insetT + m
        val leftEdge = insetL + m
        val rightEdge = w - insetR - m
        val pillH = ts * 0.72f

        fun pill(r: RectF, alpha: Int = 115) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(55, 0, 0, 0)
            c.drawRoundRect(r.left, r.top + ts * 0.04f, r.right, r.bottom + ts * 0.04f, r.height() / 2f, r.height() / 2f, paint)
            paint.color = Color.argb(alpha, 18, 28, 48)
            c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1.5f, ts * 0.025f)
            paint.color = Color.argb(70, 255, 255, 255)
            c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, paint)
        }

        // lives pill
        val livesW = max(ts * 1.7f, ts * 0.55f + lives * ts * 0.46f + ts * 0.35f)
        val livesRect = hudRectA.apply { set(leftEdge, top, leftEdge + livesW, top + pillH) }
        pill(livesRect)
        for (i in 0 until lives) {
            val lx = livesRect.left + ts * 0.42f + i * ts * 0.46f
            val ly = livesRect.centerY()
            val lr = ts * 0.15f
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(235, 60, 70)
            c.drawCircle(lx, ly, lr, paint)
            if (!lowGraphics) {
                paint.shader = lifeShader(lr)
                c.save()
                c.translate(lx, ly)
                c.drawCircle(0f, 0f, lr, paint)
                c.restore()
                paint.shader = null
            }
            paint.color = Color.argb(170, 255, 255, 255)
            c.drawCircle(lx - lr * 0.3f, ly - lr * 0.35f, lr * 0.32f, paint)
        }

        // score pill (left of pause)
        if (cachedScore != score) {
            cachedScore = score
            cachedScoreText = score.toString()
        }
        val scoreText = cachedScoreText
        paint.style = Paint.Style.FILL
        paint.textSize = ts * 0.36f
        paint.textAlign = Paint.Align.LEFT
        val scoreLabelW = paint.measureText("SCORE ")
        val scoreNumW = paint.measureText(scoreText)
        val scoreW = scoreLabelW + scoreNumW + ts * 0.6f
        val scoreRect = hudRectB.apply { set(pauseBtn.left - m * 0.7f - scoreW, top, pauseBtn.left - m * 0.7f, top + pillH) }
        pill(scoreRect)
        val textY = scoreRect.centerY() - (paint.ascent() + paint.descent()) / 2f
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(190, 235, 242, 255)
        paint.textAlign = Paint.Align.LEFT
        c.drawText("SCORE ", scoreRect.left + ts * 0.28f, textY, paint)
        paint.color = Color.rgb(255, 226, 120)
        c.drawText(scoreText, scoreRect.left + ts * 0.28f + scoreLabelW, textY, paint)

        // level pill (center, clamped to available space)
        val levelText = levelLabels[levelIndex]
        paint.textSize = ts * 0.34f
        val lw = paint.measureText(levelText) + ts * 0.7f
        val maxCenterW = max(ts * 1.8f, scoreRect.left - livesRect.right - m * 1.2f)
        val levelW = min(lw, maxCenterW)
        val cx = (livesRect.right + scoreRect.left) / 2f
        val levelRect = hudRectC.apply { set(cx - levelW / 2f, top, cx + levelW / 2f, top + pillH) }
        if (levelRect.width() > ts * 1.2f) {
            pill(levelRect, 100)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            fitText(c, levelText, levelRect.centerX(), levelRect.centerY(), levelRect.width() - ts * 0.3f, ts * 0.34f)
        }

        // pause button (modern)
        val pr = pauseBtn.height() * 0.32f
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(55, 0, 0, 0)
        c.drawRoundRect(pauseBtn.left, pauseBtn.top + ts * 0.04f, pauseBtn.right, pauseBtn.bottom + ts * 0.04f, pr, pr, paint)
        paint.color = Color.argb(135, 24, 34, 58)
        c.drawRoundRect(pauseBtn, pr, pr, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1.5f, ts * 0.025f)
        paint.color = Color.argb(90, 255, 255, 255)
        c.drawRoundRect(pauseBtn, pr, pr, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(245, 248, 255)
        val bw = pauseBtn.width() * 0.11f
        val bh = pauseBtn.height() * 0.42f
        val gap = bw * 0.9f
        c.drawRoundRect(pauseBtn.centerX() - gap - bw, pauseBtn.centerY() - bh / 2f,
            pauseBtn.centerX() - gap, pauseBtn.centerY() + bh / 2f, bw * 0.4f, bw * 0.4f, paint)
        c.drawRoundRect(pauseBtn.centerX() + gap, pauseBtn.centerY() - bh / 2f,
            pauseBtn.centerX() + gap + bw, pauseBtn.centerY() + bh / 2f, bw * 0.4f, bw * 0.4f, paint)

        // level intro banner
        if (state == State.PLAYING && introTime > 0f && !paused) {
            val a = min(1f, introTime / 0.6f)
            val name = LEVELS[levelIndex].name
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = ts * 0.62f
            val tw = paint.measureText(name)
            val bw2 = tw + ts * 1.2f
            val bh2 = ts * 1.0f
            val by = h * 0.2f
            rect.set(w / 2f - bw2 / 2f, by, w / 2f + bw2 / 2f, by + bh2)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb((150 * a).toInt(), 15, 22, 40)
            c.drawRoundRect(rect, bh2 / 2f, bh2 / 2f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1.5f, ts * 0.025f)
            paint.color = Color.argb((100 * a).toInt(), 255, 255, 255)
            c.drawRoundRect(rect, bh2 / 2f, bh2 / 2f, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb((255 * a).toInt(), 255, 255, 255)
            c.drawText(name, w / 2f, by + bh2 * 0.66f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawControls(c: Canvas) {
        drawCtl(c, leftBtn, left, 0)
        drawCtl(c, rightBtn, right, 1)
        drawCtl(c, jumpBtn, jump, 2)
    }

    private fun drawCtl(c: Canvas, b: RectF, pressed: Boolean, kind: Int) {
        val rad = b.height() * 0.32f
        val cx = b.centerX()
        val cy = b.centerY()
        val r = b.height() / 2f
        val shadow = b.height() * 0.05f

        // shadow
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(55, 0, 0, 0)
        if (kind == 2) c.drawCircle(cx, cy + shadow, r, paint)
        else c.drawRoundRect(b.left, b.top + shadow, b.right, b.bottom + shadow, rad, rad, paint)

        // body (glass/dark modern) - gradients cached by layoutControls()
        val shade = ctlShades[kind + if (pressed) 3 else 0]
        if (!lowGraphics && shade != null) paint.shader = shade
        else paint.color = if (pressed) Color.argb(175, 70, 150, 255) else Color.argb(125, 28, 42, 68)
        if (kind == 2) c.drawCircle(cx, cy, r, paint) else c.drawRoundRect(b, rad, rad, paint)
        paint.shader = null

        // top highlight
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(if (pressed) 45 else 70, 255, 255, 255)
        if (kind == 2) {
            c.drawOval(cx - r * 0.72f, cy - r * 0.82f, cx + r * 0.72f, cy + r * 0.1f, paint)
        } else {
            rect.set(b.left + b.width() * 0.08f, b.top + b.height() * 0.08f, b.right - b.width() * 0.08f, b.centerY())
            c.drawRoundRect(rect, rad * 0.7f, rad * 0.7f, paint)
        }

        // border
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(2f, b.height() * 0.035f)
        paint.color = if (pressed) Color.argb(210, 150, 210, 255) else Color.argb(120, 210, 225, 255)
        if (kind == 2) c.drawCircle(cx, cy, r - paint.strokeWidth / 2f, paint)
        else c.drawRoundRect(b, rad, rad, paint)

        // icon
        val s = b.height() * 0.2f
        path.reset()
        when (kind) {
            0 -> { // left arrow
                path.moveTo(cx - s, cy); path.lineTo(cx + s * 0.75f, cy - s); path.lineTo(cx + s * 0.75f, cy + s)
            }
            1 -> { // right arrow
                path.moveTo(cx + s, cy); path.lineTo(cx - s * 0.75f, cy - s); path.lineTo(cx - s * 0.75f, cy + s)
            }
            else -> { // jump arrow + dot hint
                path.moveTo(cx, cy - s * 1.05f); path.lineTo(cx - s, cy + s * 0.35f); path.lineTo(cx + s, cy + s * 0.35f)
            }
        }
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(235, 245, 250, 255)
        c.drawPath(path, paint)

        if (kind == 2) {
            // small "jump" label
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = b.height() * 0.17f
            paint.color = Color.argb(190, 225, 238, 255)
            c.drawText("JUMP", cx, cy + s * 1.15f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawOverlay(c: Canvas, w: Float, h: Float, ts: Float) {
        if (paused) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(140, 10, 15, 30)
            c.drawRect(0f, 0f, w, h, paint)
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = ts * 1.0f
            c.drawText("Paused", w / 2f, h * 0.24f, paint)
            paint.textSize = ts * 0.35f
            paint.color = Color.argb(200, 220, 230, 255)
            c.drawText("Tap Resume or press Back", w / 2f, h * 0.24f + ts * 0.55f, paint)
            for (b in currentButtons()) drawUiBtn(c, b)
            paint.textAlign = Paint.Align.LEFT
            return
        }
        if (state == State.PLAYING) return
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(150, 10, 15, 30)
        c.drawRect(0f, 0f, w, h, paint)

        val title: String
        val sub: String
        val titleColor: Int
        when (state) {
            State.DEAD -> {
                title = "Ouch!"
                sub = "Lives left: $lives  -  tap to ${if (hasCp) "continue from checkpoint" else "retry"}"
                titleColor = Color.rgb(255, 120, 100)
            }
            State.LEVEL_DONE -> {
                title = "Level Complete!"
                sub = "Score $score  -  tap to continue"
                titleColor = Color.rgb(120, 255, 150)
            }
            State.GAME_OVER -> {
                title = "Game Over"
                sub = "Final score $score  -  tap for menu"
                titleColor = Color.rgb(255, 110, 110)
            }
            else -> {
                title = "You Win!"
                sub = "Final score $score  -  tap for menu"
                titleColor = Color.rgb(255, 230, 100)
            }
        }

        // panel
        val pw = min(w * 0.75f, h * 1.8f)
        val ph = h * 0.32f
        rect.set((w - pw) / 2f, h * 0.33f, (w + pw) / 2f, h * 0.33f + ph)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(170, 20, 30, 55)
        c.drawRoundRect(rect, ts * 0.3f, ts * 0.3f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(2f, ts * 0.04f)
        paint.color = Color.argb(120, 255, 255, 255)
        c.drawRoundRect(rect, ts * 0.3f, ts * 0.3f, paint)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.color = titleColor
        paint.textSize = ts * 1.0f
        c.drawText(title, w / 2f, h * 0.46f, paint)
        paint.color = Color.WHITE
        paint.textSize = ts * 0.42f
        c.drawText(sub, w / 2f, h * 0.46f + ts * 0.8f, paint)
        paint.textAlign = Paint.Align.LEFT
    }
}







