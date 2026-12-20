package com.mire.bounce

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
        const val RING_BODY = 0.34f // includes the pulsing gold stroke
        const val RING_CLEARANCE = 0.035f
        const val RING_PICKUP_RADIUS = 0.28f
        const val HB = 0.4f            // ball radius / hazard half box, in tiles
        const val RAMP_CONTACT_X = HB * 0.70710678f // projection onto 45° incline
        const val SHALLOW_CONTACT_X = HB * 0.44721360f // projection onto 26.6° incline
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
        const val B_FPS = 10
        const val B_CTL = 11
        const val B_HAND = 12
        const val B_ALL = 13
        const val B_BACK = 14
        const val B_GRAPHICS = 15
        const val B_NEW_GAME = 18
        const val B_CHAPTER_BACK = 19
        const val B_RESET_PROGRESS = 20
        const val B_RESET_CANCEL = 21
        const val B_RESET_CONFIRM = 22
        const val B_SKINS = 23
        const val B_ALL_SKINS = 24
        const val B_SKIN_BASE = 400
        const val B_CHAPTER_BASE = 200
        const val B_LEVEL_BASE = 100

        const val B_DIFFICULTY_BASE = 300
    }

    private enum class Screen { MENU, LEVELS, CHAPTER, SKINS, SETTINGS, DIFFICULTY, RESET_CONFIRM, GAME }
    private enum class State { PLAYING, DEAD, LEVEL_DONE, GAME_OVER, WON }

    private class Btn(val id: Int, val label: String, val rect: RectF, val enabled: Boolean = true)

    private data class Theme(
        val skyTop: Int, val skyBot: Int,
        val far: Int, val mid: Int, val near: Int,
        val deco: Int // 0=hills,1=city,2=mountains,3=night city,4=canyon mesas,5=beach
    )

    private val themes = arrayOf(
        Theme( // 0 meadow day
            Color.rgb(92, 186, 255), Color.rgb(214, 241, 255),
            Color.rgb(120, 190, 235), Color.rgb(86, 165, 120), Color.rgb(58, 140, 92),
            0
        ),
        Theme( // 1 city day
            Color.rgb(78, 165, 245), Color.rgb(205, 232, 255),
            Color.rgb(150, 185, 215), Color.rgb(120, 150, 185), Color.rgb(95, 125, 160),
            1
        ),
        Theme( // 2 sunset
            Color.rgb(255, 140, 95), Color.rgb(255, 220, 170),
            Color.rgb(210, 130, 120), Color.rgb(170, 95, 110), Color.rgb(120, 70, 95),
            2
        ),
        Theme( // 3 night
            Color.rgb(18, 28, 72), Color.rgb(55, 55, 120),
            Color.rgb(35, 45, 90), Color.rgb(28, 38, 78), Color.rgb(20, 28, 62),
            3
        ),
        Theme( // 4 canyon
            Color.rgb(120, 195, 245), Color.rgb(235, 225, 200),
            Color.rgb(210, 170, 130), Color.rgb(195, 130, 90), Color.rgb(165, 95, 65),
            4
        ),
        Theme( // 5 beach
            Color.rgb(80, 190, 245), Color.rgb(210, 245, 255),
            Color.rgb(120, 200, 230), Color.rgb(70, 170, 200), Color.rgb(235, 210, 150),
            5
        )
    )

    private fun themeForLevel(i: Int): Theme = themes[LEVELS[i].theme.coerceIn(0, themes.size - 1)]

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

    private fun rebuildControlShades() {
        val buttons = arrayOf(leftBtn, rightBtn, jumpBtn)
        for (k in buttons.indices) {
            val b = buttons[k]
            if (b.isEmpty) continue
            val top = Color.argb(158, 10, 21, 32)
            val bot = Color.argb(193, 10, 21, 32)
            val topP = Color.argb(215, 57, 167, 205)
            val botP = Color.argb(220, 35, 123, 164)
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
    private val fps = FrameRateCounter()
    private var hardwareCanvasEnabled = false
    private var hardwareCanvasUsed = false

    private val spiritArt = SpiritArt(context.resources)
    private val spiritTrail = SpiritTrail()
    private val menuArt = MenuArt(spiritArt, context.resources)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val scenery = LevelScenery(context.resources)
    private val mapArt = MapArt(context.resources)
    private val decor = LevelDecor(context.resources)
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

    private var ringCountText = "0/5"
    private val levelLabels = Array(LEVELS.size) { "LEVEL ${it + 1}/${LEVELS.size}" }
    private val pauseLevelLabels = Array(LEVELS.size) { "Level ${it + 1} · ${LEVELS[it].name}" }

    // cached drawing resources - created once, reused every frame (avoids GC stutter)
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
    private var difficulty = Difficulty.NORMAL
    private var showFps = true
    private var ctlSize = 1
    private var lefty = false
    private var unlockAll = false
    private var unlockAllSkins = false
    private var unlocked = 1
    private val savedRingMasks = IntArray(LEVELS.size)
    private val stageRingLabels = Array(LEVELS.size) { "RINGS 0/${LEVELS[it].ringTotal}" }
    private val allRingTotal = LEVELS.sumOf { it.ringTotal }
    private var albumRings = 0
    private val skinAlbum = SkinAlbum(LEVELS.map { it.ringTotal }.toIntArray(), LEVELS_PER_CHAPTER)
    private var equippedSkin = BallSkin.BLUE_SPIRIT
    private var newlyUnlockedSkin: BallSkin? = null

    // screen / game state
    private var screen = Screen.MENU
    private var selectedChapter = 0
    @Volatile private var paused = false
    private var menuFromPause = false
    private var cachedPauseLayout: PauseLayout? = null
    private var cachedPauseSafe: MenuBox? = null
    private var state = State.PLAYING
    private var levelIndex = 0
    private var lives = Difficulty.NORMAL.lives
    private var rings = 0
    private var ringTotal = 0
    private var runRingMask = 0
    // One small lookup table per loaded map, allocated once on load.
    private var ringBits = IntArray(0)
    private var ringCells = IntArray(0)
    private var ringCentersY = FloatArray(0)
    private var grid: Array<CharArray> = arrayOf()
    private var tunnels = TunnelLayout("0")
    private var ground = CurvedTerrain("")
    private var lw = 1
    private var lh = 12
    private var x = 0f
    private var y = 0f
    private var vx = 0f
    private var vy = 0f
    private var angle = 0f
    private var camY = 0f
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
    private val fpsRect = RectF()
    private val livesLabels = Array(6) { "×$it" }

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
        scenery.clear()
        mapArt.clear()
        decor.clear()
        if (screen == Screen.GAME && state == State.PLAYING) pauseGame()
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
        updateInsets()
        val ts = h / 12f
        val m = max(ts * 0.18f, h * 0.02f)
        val top = insetT + m
        val right = w - insetR - m
        val pb = ts * .86f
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
                fps.reset()
                if (screen == Screen.GAME && state == State.PLAYING) pauseGame()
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
            if (!playing || !showFps) fps.reset()
            // Decode only at scene/quality transitions, before locking the surface.
            if (screen == Screen.GAME) {
                val backdrop = LEVELS[levelIndex].backdrop
                scenery.prepare(backdrop, lowGraphics)
                mapArt.prepare(backdrop, lowGraphics)
                decor.prepare(backdrop, lowGraphics)
            }
            val canvas = lockRenderCanvas()
            if (canvas != null) {
                try {
                    renderFrame(canvas)
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                        if (playing && showFps) fps.recordPostedFrame(System.nanoTime())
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
        difficulty = Difficulty.restore(prefs.getString("difficulty", null), prefs.getInt("lives", 3))
        showFps = prefs.getBoolean("show_fps", true)
        ctlSize = prefs.getInt("ctl", 1).coerceIn(0, 3)
        lefty = prefs.getBoolean("lefty", false)
        unlockAll = prefs.getBoolean("all", false)
        unlockAllSkins = prefs.getBoolean("all_skins", false)
        unlocked = prefs.getInt("unlocked", 1).coerceIn(1, LEVELS.size)
        for (i in LEVELS.indices) {
            val validBits = (1 shl LEVELS[i].ringTotal) - 1
            savedRingMasks[i] = prefs.getInt("ring_mask_v1_$i", 0) and validBits
            val collected = Integer.bitCount(savedRingMasks[i])
            stageRingLabels[i] = "RINGS $collected/${LEVELS[i].ringTotal}"
        }
        albumRings = savedRingMasks.sumOf { Integer.bitCount(it) }
        skinAlbum.update(savedRingMasks)
        equippedSkin = if (unlockAllSkins) BallSkin.fromKey(prefs.getString("ball_skin_v1", null))
            else skinAlbum.restore(prefs.getString("ball_skin_v1", null))
    }

    private fun savePrefs() {
        prefs.edit()
            .putBoolean("music", musicOn)
            .putBoolean("sfx", sfxOn)
            .putInt("graphics", performance.mode)
            .putString("difficulty", difficulty.name)
            .putBoolean("show_fps", showFps)
            .remove("lives")
            .putInt("ctl", ctlSize)
            .putBoolean("lefty", lefty)
            .putBoolean("all", unlockAll)
            .putBoolean("all_skins", unlockAllSkins)
            .putInt("unlocked", unlocked)
            .putString("ball_skin_v1", equippedSkin.key)
            .remove("best") // obsolete point total; retain unlocks and settings
            .apply()
    }

    /** Explicit confirmation is required. Reset progress only, not the
     * user's difficulty, controls, sound, graphics or FPS preferences. */
    private fun resetProgress() {
        if (menuFromPause) goMenu() // discard the paused run only after confirmation
        unlocked = 1
        unlockAll = false
        unlockAllSkins = false
        albumRings = 0
        savedRingMasks.fill(0)
        skinAlbum.update(savedRingMasks)
        equippedSkin = BallSkin.BLUE_SPIRIT
        newlyUnlockedSkin = null
        val edit = prefs.edit()
        for (i in LEVELS.indices) {
            stageRingLabels[i] = "RINGS 0/${LEVELS[i].ringTotal}"
            edit.remove("ring_mask_v1_$i")
        }
        edit.putInt("unlocked", 1).putBoolean("all", false).putBoolean("all_skins", false).remove("ball_skin_v1").remove("best").apply()
        selectedChapter = 0
        levelIndex = 0
        rings = 0
        runRingMask = 0
        ringTotal = LEVELS[0].ringTotal
        updateRingText()
        buttonsSig = -1
        screen = Screen.SETTINGS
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

    private fun canEquip(skin: BallSkin): Boolean = unlockAllSkins || skinAlbum.isUnlocked(skin)

    private fun menuFrame(w: Float, h: Float): MenuLayout =
        menuArt.frame(w, h, insetL, insetT, insetR, insetB, LEVELS.size)

    private fun menuBtn(id: Int, label: String, box: MenuBox, enabled: Boolean = true): Btn =
        Btn(id, label, RectF(box.left, box.top, box.right, box.bottom), enabled)

    private fun onOff(b: Boolean): String = if (b) "ON" else "OFF"

    private fun controlSizeName(): String = when (ctlSize) {
        0 -> "Small"
        1 -> "Medium"
        2 -> "Large"
        else -> "XL"
    }

    private fun controlLayoutName(): String = if (lefty) "Left-handed" else "Right-handed"

    private fun pauseFrame(w: Float, h: Float): PauseLayout {
        val safe = menuFrame(w, h).safe
        if (cachedPauseLayout == null || safe != cachedPauseSafe) {
            cachedPauseSafe = safe
            cachedPauseLayout = PauseGeometry.calculate(safe)
        }
        return cachedPauseLayout!!
    }

    private fun clearInput() {
        left = false
        right = false
        jump = false
        jumpPressed = false
        jumpBuf = 0f
    }

    private fun pauseGame() {
        paused = true
        clearInput()
    }

    private fun resumeGame() {
        clearInput()
        paused = false
    }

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
        sig = sig * 31 + difficulty.ordinal
        sig = sig * 31 + if (showFps) 1 else 0
        sig = sig * 31 + performance.mode
        sig = sig * 31 + if (unlockAll) 1 else 0
        sig = sig * 31 + if (unlockAllSkins) 1 else 0
        sig = sig * 31 + unlocked
        sig = sig * 31 + if (paused) 1 else 0
        sig = sig * 31 + if (menuFromPause) 1 else 0
        sig = sig * 31 + state.ordinal
        sig = sig * 31 + levelIndex
        sig = sig * 31 + selectedChapter
        sig = sig * 31 + albumRings
        sig = sig * 31 + equippedSkin.ordinal
        if (sig == buttonsSig) return cachedButtons
        buttonsSig = sig

        val w = width.toFloat()
        val h = height.toFloat()
        val out = ArrayList<Btn>(if (screen == Screen.LEVELS) LEVELS.size else 8)
        if (screen == Screen.GAME) {
            if (paused && w > 0f && h > 0f) {
                val boxes = pauseFrame(w, h).buttons
                out.add(menuBtn(B_RESUME, "Resume", boxes[0]))
                out.add(menuBtn(B_RESTART, "Restart level", boxes[1]))
                out.add(menuBtn(B_SETTINGS, "Settings", boxes[2]))
                out.add(menuBtn(B_MENU, "Main menu", boxes[3]))
                out.add(menuBtn(B_QUIT, "Quit", boxes[4]))
            }
            cachedButtons = out
            return out
        }
        if (w <= 0f || h <= 0f) return emptyList()
        val frame = menuFrame(w, h)
        when (screen) {
            Screen.MENU -> {
                out.add(menuBtn(B_PLAY, "Continue", frame.play))
                out.add(menuBtn(B_NEW_GAME, "New Game", frame.newGame))
                out.add(menuBtn(B_LEVELS, "Levels", frame.levels))
                out.add(menuBtn(B_SKINS, "Skins", frame.skins))
                out.add(menuBtn(B_SETTINGS, "Settings", frame.settings))
                out.add(menuBtn(B_QUIT, "Quit", frame.quit))
            }
            Screen.SKINS -> {
                for (skin in BallSkin.ALL) {
                    out.add(menuBtn(B_SKIN_BASE + skin.ordinal, skin.title, frame.skinCards[skin.ordinal],
                        canEquip(skin)))
                }
                out.add(menuBtn(B_BACK, "Back", frame.levelBack))
            }
            Screen.DIFFICULTY -> {
                for (mode in Difficulty.MODES) {
                    out.add(menuBtn(B_DIFFICULTY_BASE + mode.ordinal, mode.title, frame.difficultyCards[mode.ordinal]))
                }
                out.add(menuBtn(B_BACK, if (menuFromPause) "Back to pause" else "Back", frame.levelBack))
            }
            Screen.SETTINGS -> {
                val graphics = when (performance.mode) {
                    1 -> "Smooth (60 FPS)"
                    2 -> "Low (30 FPS)"
                    else -> "Auto"
                }
                val options = frame.options
                out.add(menuBtn(B_MUSIC, "Music: ${onOff(musicOn)}", options[0]))
                out.add(menuBtn(B_SFX, "Sound effects: ${onOff(sfxOn)}", options[1]))
                out.add(menuBtn(B_FPS, "FPS counter: ${onOff(showFps)}", options[2]))
                out.add(menuBtn(B_CTL, "Button size: ${controlSizeName()}", options[3]))
                out.add(menuBtn(B_HAND, "Layout: ${controlLayoutName()}", options[4]))
                out.add(menuBtn(B_GRAPHICS, "Graphics: $graphics", options[5]))
                out.add(menuBtn(B_ALL, "Unlock all levels: ${onOff(unlockAll)}", options[6]))
                out.add(menuBtn(B_ALL_SKINS, "Unlock all skins: ${onOff(unlockAllSkins)}", options[7]))
                out.add(menuBtn(B_RESET_PROGRESS, "Reset progress", options[8]))
                out.add(menuBtn(B_BACK, if (menuFromPause) "Back to pause" else "Back", frame.levelBack))
            }
            Screen.RESET_CONFIRM -> {
                out.add(menuBtn(B_RESET_CANCEL, "Cancel", frame.resetActions[0]))
                out.add(menuBtn(B_RESET_CONFIRM, "Reset progress", frame.resetActions[1]))
            }
            Screen.LEVELS -> {
                for (i in CHAPTERS.indices) {
                    out.add(menuBtn(B_CHAPTER_BASE + i, CHAPTERS[i].name, frame.chapterCards[i]))
                }
                out.add(menuBtn(B_BACK, if (menuFromPause) "Back to pause" else "Back", frame.levelBack))
            }
            Screen.CHAPTER -> {
                val first = selectedChapter * LEVELS_PER_CHAPTER
                for (i in 0 until LEVELS_PER_CHAPTER) {
                    val level = first + i
                    out.add(menuBtn(B_LEVEL_BASE + level, LEVELS[level].name, frame.levelCards[i], isUnlocked(level)))
                }
                out.add(menuBtn(B_CHAPTER_BACK, "Worlds", frame.levelBack))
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

    /** Visit the same main-menu destinations without unloading the active run. */
    private fun openMenuPage(target: Screen) {
        if (screen == Screen.GAME && paused) menuFromPause = true
        screen = target
    }

    private fun backFromMenuPage() {
        if (menuFromPause) {
            menuFromPause = false
            menuArt.clearArtwork()
            screen = Screen.GAME // still paused; return to the exact run
        } else screen = Screen.MENU
    }

    private fun onButton(id: Int) {
        when (id) {
            B_PLAY -> startGame(unlocked - 1)
            B_NEW_GAME -> openMenuPage(Screen.DIFFICULTY)
            B_LEVELS -> openMenuPage(Screen.LEVELS)
            B_SKINS -> openMenuPage(Screen.SKINS)
            B_CHAPTER_BACK -> screen = Screen.LEVELS
            B_SETTINGS -> openMenuPage(Screen.SETTINGS)
            B_QUIT -> onQuit()
            B_RESUME -> resumeGame()
            B_RESTART -> {
                resumeGame()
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
            B_FPS -> {
                showFps = !showFps
                fps.reset()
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
            B_ALL_SKINS -> {
                unlockAllSkins = !unlockAllSkins
                // Temporary access never modifies the ring album. Restore a valid skin when disabled.
                if (!canEquip(equippedSkin)) equippedSkin = BallSkin.BLUE_SPIRIT
                savePrefs()
            }
            B_GRAPHICS -> {
                performance.setMode((performance.mode + 1) % 3)
                savePrefs()
            }
            B_RESET_PROGRESS -> if (screen == Screen.SETTINGS) screen = Screen.RESET_CONFIRM
            B_RESET_CANCEL -> if (screen == Screen.RESET_CONFIRM) screen = Screen.SETTINGS
            B_RESET_CONFIRM -> if (screen == Screen.RESET_CONFIRM) resetProgress()
            B_BACK -> backFromMenuPage()
            else -> when (id) {
                in B_SKIN_BASE until B_SKIN_BASE + BallSkin.ALL.size -> {
                    val skin = BallSkin.ALL[id - B_SKIN_BASE]
                    if (screen == Screen.SKINS && canEquip(skin)) {
                        equippedSkin = skin
                        savePrefs()
                    }
                }
                in B_DIFFICULTY_BASE until B_DIFFICULTY_BASE + Difficulty.MODES.size -> {
                    if (screen == Screen.DIFFICULTY) {
                        difficulty = Difficulty.MODES[id - B_DIFFICULTY_BASE]
                        savePrefs()
                        // Start a new run without erasing the existing level/ring album.
                        startGame(0)
                    }
                }
                in B_CHAPTER_BASE until B_CHAPTER_BASE + CHAPTERS.size -> {
                    selectedChapter = id - B_CHAPTER_BASE
                    screen = Screen.CHAPTER
                }
                in B_LEVEL_BASE until B_LEVEL_BASE + LEVELS.size -> {
                    val index = id - B_LEVEL_BASE
                    if (isUnlocked(index)) startGame(index)
                }
                else -> Unit
            }
        }
    }

    private fun processBack() {
        when (screen) {
            Screen.GAME -> {
                if (paused) resumeGame()
                else if (state == State.PLAYING) pauseGame()
                else goMenu()
            }
            Screen.CHAPTER -> screen = Screen.LEVELS
            Screen.RESET_CONFIRM -> screen = Screen.SETTINGS
            Screen.LEVELS, Screen.SKINS, Screen.SETTINGS, Screen.DIFFICULTY -> backFromMenuPage()
            Screen.MENU -> {}
        }
    }

    // ---------------------------------------------------------------- game flow

    private fun startGame(index: Int) {
        menuFromPause = false
        levelIndex = index.coerceIn(0, LEVELS.size - 1)
        lives = difficulty.lives
        screen = Screen.GAME
        menuArt.clearArtwork()
        spiritArt.retain(equippedSkin)
        resumeGame()
        loadLevel()
        audio.setTrack("game")
    }

    private fun goMenu() {
        menuFromPause = false
        savePrefs()
        screen = Screen.MENU
        scenery.clear()
        mapArt.clear()
        decor.clear()
        resumeGame()
        spiritTrail.reset(x, y)
        audio.setTrack("menu")
    }

    private fun loadLevel() = loadLevelData(levelIndex)

    private fun loadLevelData(index: Int) {
        newlyUnlockedSkin = null
        val def = LEVELS[index]
        ringTotal = def.ringTotal
        rings = 0
        runRingMask = 0
        updateRingText()
        lh = def.rows.size
        lw = def.rows.maxOf { it.length }
        grid = Array(lh) { r ->
            CharArray(lw) { c -> if (c < def.rows[r].length) def.rows[r][c] else ' ' }
        }
        tunnels = TunnelLayout(TUNNEL_PROFILES[index])
        ground = CurvedTerrain(CURVED_GROUND[index])
        decor.load(index, ground)
        ringBits = IntArray(lw * lh)
        ringCells = IntArray(ringTotal)
        ringCentersY = FloatArray(ringTotal)
        val originalIds = ORIGINAL_RING_IDS[index]
        // Retain the established album slots across redesigned stages.
        // The bit count/progress persists even though pickup locations changed.
        for (i in originalIds.indices) ringBits[originalIds[i]] = 1 shl i
        var ringIndex = originalIds.size
        goalCol = -1
        goalRow = -1
        for (r in 0 until lh) {
            for (c in 0 until lw) {
                if (grid[r][c] == 'S') {
                    x = c + 0.5f
                    y = r + 0.5f
                    grid[r][c] = ' '
                } else if (grid[r][c] == 'o') {
                    val cell = r * lw + c
                    if (ringBits[cell] == 0) {
                        ringBits[cell] = 1 shl ringIndex
                        ringIndex++
                    }
                    val slot = Integer.numberOfTrailingZeros(ringBits[cell])
                    ringCells[slot] = cell
                    // Use the rounded surface across the full ring, not just the tile center.
                    val floor = ground.feet(c + 0.5f, RING_BODY)
                    ringCentersY[slot] = min(r + 0.5f, floor - RING_BODY - RING_CLEARANCE)
                } else if (grid[r][c] == 'G') {
                    goalCol = c
                    goalRow = r
                }
            }
        }
        spiritTrail.reset(x, y)
        camY = 0f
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
    }

    private fun respawnAtCheckpoint() {
        x = cpX
        y = cpY
        spiritTrail.reset(x, y)
        camY = 0f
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
                    loadLevel()
                }
            }
            State.GAME_OVER, State.WON -> goMenu()
            State.PLAYING -> {}
        }
    }

    private fun die() {
        spiritTrail.reset(x, y)
        audio.sfx("die")
        // Each displayed life is a spare retry. Hard has one retry,
        // Hardcore has none. Never decrement below zero.
        if (lives > 0) {
            lives--
            state = State.DEAD
        } else {
            state = State.GAME_OVER
            audio.sfx("over")
            savePrefs()
        }
        stateTime = 0f
    }

    private fun updateRingText() {
        ringCountText = "$rings/$ringTotal"
    }

    private fun levelComplete() {
        spiritTrail.reset(x, y)
        state = State.LEVEL_DONE
        stateTime = 0f
        audio.sfx("win")
        unlocked = max(unlocked, min(LEVELS.size, levelIndex + 2))
        // A completed attempt adds unique ring identities to this stage's
        // saved album; the same ring can never inflate the persistent total.
        val worldSkin = BallSkin.ALL[chapterOf(levelIndex)]
        val wasUnlocked = skinAlbum.isUnlocked(worldSkin)
        newlyUnlockedSkin = null
        val previous = savedRingMasks[levelIndex]
        val combined = previous or runRingMask
        if (combined != previous) {
            val collected = Integer.bitCount(combined)
            albumRings += collected - Integer.bitCount(previous)
            savedRingMasks[levelIndex] = combined
            stageRingLabels[levelIndex] = "RINGS $collected/$ringTotal"
            prefs.edit().putInt("ring_mask_v1_$levelIndex", combined).apply()
            skinAlbum.update(savedRingMasks)
            if (!wasUnlocked && skinAlbum.isUnlocked(worldSkin)) newlyUnlockedSkin = worldSkin
        }
        savePrefs()
    }

    // ---------------------------------------------------------------- physics

    private fun approach(v: Float, target: Float, d: Float): Float =
        if (v < target) min(v + d, target) else max(v - d, target)

    private fun tileAt(col: Int, row: Int): Char =
        if (col in 0 until lw && row in 0 until lh) grid[row][col] else ' '

    private fun isTerrainTile(ch: Char): Boolean = TerrainProfile.isSolid(ch)

    /** World-space top edge of a diagonal tile at the requested horizontal position. */
    private fun slopeSurface(row: Int, col: Int, ch: Char, atX: Float): Float {
        val localX = (atX - col).coerceIn(0f, 1f)
        return row + TerrainProfile.left(ch) + TerrainProfile.grade(ch) * localX
    }

    /** Horizontal point where the circle touches a finite top edge. */
    private fun topContactX(col: Int, ch: Char): Float {
        val tangentX = when (ch) {
            '/' -> x + RAMP_CONTACT_X
            '\\' -> x - RAMP_CONTACT_X
            'u', 'U' -> x + SHALLOW_CONTACT_X
            'D', 'd' -> x - SHALLOW_CONTACT_X
            else -> x
        }
        return tangentX.coerceIn(col.toFloat(), col + 1f)
    }

    private fun circleReach(offset: Float): Float =
        if (offset == 0f) HB else sqrt(max(0f, HB * HB - offset * offset))

    /**
     * Return the effective feet height for a round ball tangent to the top
     * segment. The old box edge lifted the ball above ramps by ~0.166 tiles
     * perpendicular to the surface. Clamp contact to the segment's endpoints
     * so the circle also rolls smoothly across ramp/flat and ramp/ramp seams.
     */
    private fun floorSurface(row: Int, col: Int): Float {
        val ch = tileAt(col, row)
        if (!isTerrainTile(ch) && ch != '=') return Float.POSITIVE_INFINITY
        val contactX = topContactX(col, ch)
        val offset = abs(x - contactX)
        if (offset >= HB) return Float.POSITIVE_INFINITY
        val surface = if (TerrainProfile.isRamp(ch)) slopeSurface(row, col, ch, contactX)
                      else row.toFloat()
        return surface + HB - circleReach(offset)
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
        val curved = ground.feet(x, HB)
        if (curved >= minY && curved <= maxY) result = curved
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
    private fun downhillDirection(): Float {
        if (!onGround) return 0f
        val feet = y + HB
        if (abs(ground.feet(x, HB) - feet) <= EPS * 3f) {
            val g = ground.contactGrade
            return g / sqrt(1f + g * g)
        }
        val c0 = max(0, floor(x - HB + EPS).toInt())
        val c1 = min(lw - 1, floor(x + HB - EPS).toInt())
        val r0 = max(0, floor(feet).toInt() - 1)
        val r1 = min(lh - 1, floor(feet).toInt() + 1)
        var downhill = 0f
        for (row in r0..r1) {
            for (col in c0..c1) {
                val surface = floorSurface(row, col)
                if (abs(surface - feet) > EPS * 3f) continue
                val ch = tileAt(col, row)
                if (ch == '#' || ch == '=') return 0f
                val grade = TerrainProfile.grade(ch)
                // Opposing slopes can share contact at the bottom of a dip.
                if (downhill * grade < 0f) return 0f
                downhill = grade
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
            pauseGame()
            audio.sfx("click")
            return
        }
        if (introTime > 0f) introTime -= dt

        val dir = (if (right) 1 else 0) - (if (left) 1 else 0)
        val slope = downhillDirection()
        val worldFeature = if (LANDMARKS[levelIndex].contains(x, y)) chapterOf(levelIndex) else -1
        val speedLimit = if (worldFeature == 0 && onGround) MAX_VX * .86f else MAX_VX
        val traction = if (!onGround) 1f else when (worldFeature) {
            2 -> 1.35f // village stone grips when braking or changing direction
            3 -> .34f  // alpine ice carries momentum
            else -> 1f
        }
        val drift = when (worldFeature) {
            1 -> if (levelIndex % 2 == 0) .65f else -.65f
            4 -> if (onGround) .9f else 0f
            else -> 0f
        }
        if (dir == 0 && slope != 0f) {
            slopeCoasting = true
            // Rolling gravity builds gradually; resistance increases with speed.
            // Preserve incoming momentum and ease toward the passive terminal speed
            // rather than snapping the ball to a lower speed when input is released.
            val rollingAccel = slope * PASSIVE_SLOPE_ACCEL - (vx - drift) * PASSIVE_SLOPE_DRAG * traction
            vx = (vx + rollingAccel * dt).coerceIn(-MAX_VX, MAX_VX)
        } else {
            if (dir != 0 || !onGround) slopeCoasting = false
            val accel = if (dir == 0) {
                if (slopeCoasting) SLOPE_COAST_BRAKE else 45f
            } else {
                70f + slope * dir * SLOPE_CONTROL_ACCEL
            }
            // Powered movement and ordinary flat-ground braking are unchanged.
            val target = (dir * speedLimit + slope * UPHILL_SPEED_PENALTY + drift).coerceIn(-speedLimit, speedLimit)
            vx = approach(vx, target, accel * traction * dt)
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
        vy += (if (worldFeature == 5 && !onGround) GRAVITY * .80f else GRAVITY) * dt
        // A spring always gives its full launch, even without the jump button.
        if (vy >= 0f) springBoost = false
        if (!springBoost && !jump && vy < 0f) vy += 40f * dt
        if (vy > MAX_FALL) vy = MAX_FALL

        val oldX = x
        val oldGroundY = y
        val followingGround = onGround && vy >= 0f
        x = (x + vx * dt).coerceIn(HB, lw - HB)
        val requestedX = x
        val dx = abs(x - oldX)
        // Walk continuously up/down a ramp before testing the next wall face.
        if (followingGround) {
            val feet = y + HB
            val reach = dx * 1.55f + 2f * EPS
            val support = floorInBand(feet - reach, feet + reach)
            if (support.isFinite()) y = support - HB
        }
        collideX(oldX)
        if (followingGround && x != requestedX) {
            val feet = oldGroundY + HB
            val reach = abs(x - oldX) * 1.55f + 2f * EPS
            val support = floorInBand(feet - reach, feet + reach)
            y = if (support.isFinite()) support - HB else oldGroundY
        }
        if (x != oldX && ground.blocks(x, y, HB, EPS)) {
            if (followingGround) {
                x = oldX
                y = oldGroundY
            } else {
                var safe = oldX
                var blocked = x
                repeat(7) {
                    val mid = (safe + blocked) * 0.5f
                    if (ground.blocks(mid, y, HB, EPS)) blocked = mid else safe = mid
                }
                x = safe
            }
            vx = 0f
        }
        // Swept horizontal contact with the shaped tunnel shoulder. A jumping
        // ball cannot enter the roof from its sloping side; a grounded ball
        // remains on its real floor profile rather than being pushed into it.
        if (x != oldX && y < tunnels.ceilingLimit(x, HB) - EPS) {
            if (followingGround) {
                x = oldX
                y = oldGroundY
            } else {
                var safe = oldX
                var blocked = x
                repeat(7) {
                    val mid = (safe + blocked) * 0.5f
                    if (y >= tunnels.ceilingLimit(mid, HB) - EPS) safe = mid
                    else blocked = mid
                }
                x = safe
            }
            vx = 0f
        }
        val travelX = x - oldX
        val travelY = if (followingGround) y - oldGroundY else 0f
        val oldY = y
        y += vy * dt
        onGround = false
        collideY(oldY, abs(x - oldX))
        // Exact circular contact with flat or sloped tunnel undersides, and
        // the original screen-top boundary in open sky.
        val ceiling = tunnels.ceilingLimit(x, HB)
        if (y < ceiling) {
            y = ceiling
            vy = max(vy, 0f)
            springBoost = false
            onGround = false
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
        if (state == State.PLAYING) spiritTrail.advance(x, y)
    }

    private fun collideX(oldX: Float) {
        val r0 = floor(y - HB + EPS).toInt()
        val r1 = floor(y + HB - EPS).toInt()
        // A circular ball may touch a block's upper corner while climbing to
        // the crest. Use the circle's horizontal chord at the vertical face,
        // rather than its full box width, so the crest never acts like a wall.
        if (x > oldX) {
            val col = floor(x + HB - EPS).toInt()
            if (oldX > col + EPS) return
            var limit = x
            for (row in r0..r1) {
                val ch = tileAt(col, row)
                if (!isTerrainTile(ch)) continue
                val face = TerrainProfile.left(ch)
                if (face >= 1f) continue // no vertical face at this end
                val offset = abs(y - y.coerceIn(row + face, row + 1f))
                if (offset >= HB) continue
                limit = min(limit, col - circleReach(offset))
            }
            if (limit < x - EPS) {
                x = limit
                vx = 0f
            }
        } else if (x < oldX) {
            val col = floor(x - HB + EPS).toInt()
            if (oldX < col + 1f - EPS) return
            var limit = x
            for (row in r0..r1) {
                val ch = tileAt(col, row)
                if (!isTerrainTile(ch)) continue
                val face = TerrainProfile.right(ch)
                if (face >= 1f) continue
                val offset = abs(y - y.coerceIn(row + face, row + 1f))
                if (offset >= HB) continue
                limit = max(limit, col + 1f + circleReach(offset))
            }
            if (limit > x + EPS) {
                x = limit
                vx = 0f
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

    /** Collect from the position actually drawn; the authored tile stays the save ID. */
    private fun checkRings() {
        val reach = HB + RING_PICKUP_RADIUS
        val reach2 = reach * reach
        var pending = ((1 shl ringCells.size) - 1) and runRingMask.inv()
        while (pending != 0) {
            val slot = Integer.numberOfTrailingZeros(pending)
            val bit = 1 shl slot
            pending = pending xor bit
            val cell = ringCells[slot]
            val col = cell % lw
            val dx = x - col - 0.5f
            if (abs(dx) > reach) continue
            val dy = y - ringCentersY[slot]
            if (dx * dx + dy * dy > reach2) continue
            grid[cell / lw][col] = ' '
            runRingMask = runRingMask or bit
            rings++
            updateRingText()
            audio.sfx("ring")
        }
    }

    private fun checkTiles() {
        checkRings()
        val r0 = max(0, floor(y - HB).toInt())
        val r1 = min(lh - 1, floor(y + HB).toInt())
        val c0 = max(0, floor(x - HB).toInt())
        val c1 = min(lw - 1, floor(x + HB).toInt())
        for (r in r0..r1) {
            for (c in c0..c1) {
                when (grid[r][c]) {
                    '^', 'v' -> if (HazardGeometry.hitsSpikes(x - c, y - r, HB, grid[r][c] == 'v')) {
                        die(); return
                    }
                    '~', '!', 'x' -> if (y + HB > r + 0.35f) { die(); return }
                    'a' -> if (HazardGeometry.hitsSaw(x - c, y - r, HB)) { die(); return }
                    'p', 'h' -> if (HazardGeometry.hitsBarrier(x - c, y - r, HB, grid[r][c] == 'h')) {
                        die(); return
                    }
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

    private fun renderMenus(c: Canvas, w: Float, h: Float) {
        val frame = menuFrame(w, h)
        val visibleUnlocked = if (unlockAll) LEVELS.size else unlocked
        when (screen) {
            Screen.MENU -> menuArt.drawHome(c, frame, albumRings, allRingTotal, visibleUnlocked, LEVELS.size, time, lowGraphics, equippedSkin)
            Screen.LEVELS -> menuArt.drawSection(c, frame, "Select world", visibleUnlocked, LEVELS.size)
            Screen.CHAPTER -> {
                menuArt.drawSection(c, frame, CHAPTERS[selectedChapter].name)
                menuArt.drawChapterBanner(c, frame.stageBanner, selectedChapter)
            }
            Screen.SKINS -> menuArt.drawSkinSection(c, frame)
            Screen.SETTINGS -> menuArt.drawSection(c, frame, "Settings")
            Screen.DIFFICULTY -> menuArt.drawSection(c, frame, "Choose difficulty")
            Screen.RESET_CONFIRM -> menuArt.drawResetConfirmation(c, frame)
            else -> return
        }
        for (b in currentButtons()) {
            if (b.id in B_SKIN_BASE until B_SKIN_BASE + BallSkin.ALL.size) {
                val skin = BallSkin.ALL[b.id - B_SKIN_BASE]
                menuArt.drawSkinCard(c, b.rect, skin, skinAlbum, skin == equippedSkin, unlockAllSkins)
                continue
            }
            if (b.id in B_DIFFICULTY_BASE until B_DIFFICULTY_BASE + Difficulty.MODES.size) {
                val mode = Difficulty.MODES[b.id - B_DIFFICULTY_BASE]
                menuArt.drawDifficulty(c, b.rect, mode, mode == difficulty)
                continue
            }
            if (b.id in B_CHAPTER_BASE until B_CHAPTER_BASE + CHAPTERS.size) {
                menuArt.drawChapter(c, frame.chapterCards[b.id - B_CHAPTER_BASE], b.id - B_CHAPTER_BASE, visibleUnlocked)
                continue
            }
            if (b.id in B_LEVEL_BASE until B_LEVEL_BASE + LEVELS.size) {
                val i = b.id - B_LEVEL_BASE
                menuArt.drawStage(c, b.rect, i, b.label, b.enabled, i == unlocked - 1, stageRingLabels[i])
                continue
            }
            val kind = when {
                b.id == B_PLAY -> MenuButtonKind.PLAY
                b.id == B_NEW_GAME -> MenuButtonKind.RESTART
                b.id == B_LEVELS -> MenuButtonKind.LEVELS
                b.id == B_SKINS -> MenuButtonKind.SKINS
                b.id == B_SETTINGS -> MenuButtonKind.SETTINGS
                b.id == B_QUIT -> MenuButtonKind.QUIT
                b.id == B_RESET_PROGRESS || b.id == B_RESET_CONFIRM -> MenuButtonKind.DANGER
                b.id == B_BACK || b.id == B_CHAPTER_BACK || b.id == B_RESET_CANCEL -> MenuButtonKind.BACK
                else -> MenuButtonKind.OPTION
            }
            if (screen == Screen.MENU) {
                menuArt.drawHomeAction(c, b.rect, b.label, b.id == B_PLAY)
            } else menuArt.drawButton(c, b.rect, b.label, kind, b.enabled, Color.TRANSPARENT)
        }
    }

    private fun fitText(c: Canvas, text: String, cx: Float, cy: Float, maxW: Float, size: Float) {
        paint.textSize = size
        val tw = paint.measureText(text)
        if (tw > maxW) paint.textSize = size * maxW / tw
        paint.textAlign = Paint.Align.CENTER
        c.drawText(text, cx, cy - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun renderGame(c: Canvas, w: Float, h: Float) {
        val ts = h / 12f // constant ball and terrain scale in taller worlds
        val theme = themeForLevel(levelIndex)
        val camMax = max(0f, lw * ts - w)
        val camX = (x * ts - w / 2f).coerceIn(0f, camMax)
        camY = PlayCamera.offset(y, HB, ts,
            minOf(leftBtn.top, rightBtn.top, jumpBtn.top), insetT, h)

        if (!scenery.draw(c, w, h, camX, camMax, lowGraphics)) {
            drawLowSky(c, w, h, theme, camX)
        }

        val c0 = max(0, floor(camX / ts).toInt() - 1)
        val c1 = min(lw - 1, floor((camX + w) / ts).toInt() + 1)

        c.save()
        c.translate(0f, -camY)
        // Batch solid strips in both graphics modes. Their texture coordinates
        // are continuous in world space, so tiles no longer form a brick grid.
        mapArt.beginFrame(ts, camX, time, lowGraphics)
        mapArt.drawTunnels(c, tunnels, ground, w, camY, h + camY)
        mapArt.drawSplitPassages(c, SPLIT_PASSAGES[levelIndex], ground, w, camY, h + camY)
        decor.draw(c, ts, camX, w, camY, h + camY)
        mapArt.drawCurvedGround(c, ground, w, h + camY)
        // Extend the visible bedrock/pit below the authored map, purely as
        // scenery. Physics, hazards and death bounds retain the original rows.
        // Cull both axes so taller worlds do not draw offscreen rows.
        val firstRow = max(0, floor(camY / ts).toInt() - 1)
        val renderRows = kotlin.math.ceil((h + camY) / ts).toInt() + 1
        for (r in firstRow until renderRows) {
            val artRow = grid[min(r, lh - 1)]
            var col = c0
            while (col <= c1) {
                val ch = artRow[col]
                if (ch == '#') {
                    val top = r < lh && blockTopExposed(col, r)
                    val bottom = r < lh - 1 && blockBottomExposed(col, r)
                    val start = col
                    do {
                        col++
                    } while (col <= c1 && artRow[col] == '#' &&
                        (r < lh && blockTopExposed(col, r)) == top &&
                        (r < lh - 1 && blockBottomExposed(col, r)) == bottom)
                    mapArt.drawStrip(c, start * ts - camX, r * ts, col * ts - camX,
                        top, bottom, start == 0 || !isTerrainTile(artRow[start - 1]),
                        col >= lw || !isTerrainTile(artRow[col]))
                    continue
                }
                if (r >= lh) {
                    if (ch == '~' || ch == '!' || ch == 'x') mapArt.drawLowerFill(c, ch, col * ts - camX, r * ts)
                    col++
                    continue
                }
                if (ch == '=') {
                    val start = col
                    do { col++ } while (col <= c1 && grid[r][col] == '=')
                    mapArt.drawPlatformStrip(c, start * ts - camX, r * ts, col * ts - camX,
                        tileAt(start - 1, r) != '=', tileAt(col, r) != '=')
                    continue
                }
                if (ch != ' ' && ch != 'S') {
                    drawTile(c, ch, col, r, col * ts - camX, r * ts, ts)
                }
                col++
            }
        }

        decor.drawLandmark(c, ts, camX, w, camY, h + camY)
        if (!lowGraphics) drawGoalGlow(c, ts, camX)

        if (state != State.DEAD && state != State.GAME_OVER) {
            // A grounded shadow sits at the real contact point, not directly
            // below the center of a ball resting on a diagonal.
            val contactShadow = !lowGraphics && onGround && drawGroundContactShadow(c, ts, camX)
            val shadowY = if (lowGraphics || contactShadow) null else findShadowSurfaceY(x, y, ts)
            spiritArt.drawTrail(c, spiritTrail, x, y, ts, camX, HB * ts, lowGraphics, equippedSkin)
            drawBallAt(c, x * ts - camX, y * ts, HB * ts, angle, shadowY, shadowY != null)
        }

        c.restore()
        drawHud(c, w, h, ts, theme)
        if (!paused) drawControls(c)
        drawOverlay(c, w, h, ts)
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

    private fun drawTile(c: Canvas, ch: Char, col: Int, r: Int, l: Float, t: Float, ts: Float) {
        when (ch) {
            '/', '\\', 'u', 'U', 'D', 'd' -> mapArt.drawSlope(c, ch, col, l, t, !isTerrainTile(tileAt(col - 1, r)), !isTerrainTile(tileAt(col + 1, r)))
            '^' -> mapArt.drawSpikes(c, l, t, false)
            'v' -> mapArt.drawSpikes(c, l, t, true)
            '~' -> mapArt.drawLiquid(c, l, t, tileAt(col, r - 1) != '~', false, col, time)
            '!' -> mapArt.drawLiquid(c, l, t, tileAt(col, r - 1) != '!', true, col, time)
            'a' -> mapArt.drawSaw(c, sawPath, col, l, t, time)
            'p', 'h' -> mapArt.drawBarrier(c, l, t, ch == 'h')
            'x' -> mapArt.drawPit(c, l, t, tileAt(col, r - 1) != 'x')
            'o' -> {
                val slot = Integer.numberOfTrailingZeros(ringBits[r * lw + col])
                drawRing(c, col, l, ringCentersY[slot] * ts, ts)
            }
            'b' -> mapArt.drawSpring(c, l, t)
            'G' -> drawGoal(c, col, r, l, t, ts)
            'C', 'c' -> drawCheckpoint(c, ch, l, t, ts)
        }
    }

    private fun blockTopExposed(col: Int, row: Int): Boolean =
        row == 0 || !isTerrainTile(grid[row - 1][col])

    private fun blockBottomExposed(col: Int, row: Int): Boolean =
        row + 1 < lh && !isTerrainTile(grid[row + 1][col])

    private fun drawRing(c: Canvas, col: Int, l: Float, cy: Float, ts: Float) {
        val pulse = if (lowGraphics) 1f else 1f + 0.12f * sin(time * 5f + col)
        val cx = l + ts / 2f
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
    /** Draw a soft contact shadow along the supporting surface without allocating. */
    private fun drawGroundContactShadow(c: Canvas, ts: Float, camX: Float): Boolean {
        val feet = y + HB
        val c0 = max(0, floor(x - HB + EPS).toInt())
        val c1 = min(lw - 1, floor(x + HB - EPS).toInt())
        val r0 = max(0, floor(feet).toInt() - 1)
        val r1 = min(lh - 1, floor(feet).toInt() + 1)
        var found = false
        var sx = x
        var sy = feet
        var tilt = 0f
        if (abs(ground.feet(x, HB) - feet) <= EPS * 3f) {
            sx = ground.contactX
            sy = ground.contactY
            tilt = Math.toDegrees(kotlin.math.atan(ground.contactGrade).toDouble()).toFloat()
            found = true
        }
        search@ for (row in r0..r1) {
            for (col in c0..c1) {
                if (abs(floorSurface(row, col) - feet) > EPS * 3f) continue
                val ch = tileAt(col, row)
                val flat = ch == '#' || ch == '='
                if (found && !flat) continue
                sx = topContactX(col, ch)
                sy = if (flat) row.toFloat() else slopeSurface(row, col, ch, sx)
                tilt = TerrainProfile.tilt(ch)
                found = true
                if (flat) break@search
            }
        }
        if (!found) return false
        val xx = sx * ts - camX
        val yy = sy * ts
        val radius = HB * ts
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(72, 0, 0, 0)
        c.save()
        c.rotate(tilt, xx, yy)
        c.drawOval(xx - radius * 0.82f, yy - radius * 0.13f,
            xx + radius * 0.82f, yy + radius * 0.13f, paint)
        c.restore()
        return true
    }

    private fun findShadowSurfaceY(worldX: Float, ballY: Float, ts: Float): Float? {
        val col = floor(worldX).toInt()
        if (col !in 0 until lw) return null
        val groundY = ground.surface(worldX)
        var row = max(0, floor(ballY + HB).toInt() - 1)
        while (row < lh) {
            if (groundY.isFinite() && row >= groundY && groundY >= ballY + HB - .1f) return groundY * ts
            when (val tile = grid[row][col]) {
                '#' -> return row * ts
                '=' -> if (row >= ballY + HB - EPS) return row * ts
                '/', '\\', 'u', 'U', 'D', 'd' -> return slopeSurface(row, col, tile, worldX) * ts
                '~', '!' -> return row * ts + ts * 0.18f // water surface
                'x' -> return null // no cast shadow over an open pit
            }
            row++
        }
        val surface = ground.surface(worldX)
        return if (surface.isFinite() && surface >= ballY + HB - .1f) surface * ts else null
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

        spiritArt.draw(c, bx, by, br, Math.toDegrees(ang.toDouble()).toFloat(), equippedSkin)
    }

    private fun drawHud(c: Canvas, w: Float, h: Float, ts: Float, theme: Theme) {
        val m = max(ts * .18f, h * .02f)
        val top = insetT + m
        val leftEdge = insetL + m
        val pillH = pauseBtn.height()
        val available = (pauseBtn.left - leftEdge - m * 2f).coerceAtLeast(1f)
        val livesW = min(ts * 1.65f, available * .25f)
        val ringW = min(ts * 2.30f, available * .34f)
        val corner = pillH * .22f
        paint.shader = null

        fun chip(r: RectF) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(218, 10, 21, 32)
            AngularUi.cut(path, r.left, r.top, r.right, r.bottom, corner)
            c.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.MITER
            paint.strokeCap = Paint.Cap.BUTT
            paint.strokeWidth = max(1f, ts*.018f)
            paint.color = Color.argb(160, 123, 211, 232)
            val inset = paint.strokeWidth*.5f
            AngularUi.cut(path,r.left+inset,r.top+inset,r.right-inset,r.bottom-inset,corner)
            c.drawPath(path, paint)
            paint.style = Paint.Style.FILL
        }

        // A single skin icon with a spare-life count takes the same space at every difficulty.
        val livesRect = hudRectA.apply { set(leftEdge, top, leftEdge + livesW, top + pillH) }
        chip(livesRect)
        val lr = min(pillH * .25f, livesW * .17f)
        val lx = livesRect.left + lr * 1.65f
        val ly = livesRect.centerY()
        spiritArt.draw(c, lx, ly, lr, skin = equippedSkin)
        paint.color = Color.WHITE
        fitText(c, livesLabels[lives.coerceIn(0, livesLabels.lastIndex)], livesRect.right - livesW * .33f, ly,
            livesW * .47f, ts * .36f)

        // Small FPS readout, controlled by the unchanged preference.
        if (showFps) {
            fpsRect.set(leftEdge, livesRect.bottom + m * .47f, leftEdge + livesW, livesRect.bottom + m * .47f + ts * .38f)
            chip(fpsRect)
            paint.color = Color.rgb(192, 220, 231)
            fitText(c, fps.label, fpsRect.centerX(), fpsRect.centerY(), fpsRect.width() - ts * .12f, ts * .23f)
        }

        val ringRect = hudRectB.apply { set(pauseBtn.left - m - ringW, top, pauseBtn.left - m, top + pillH) }
        chip(ringRect)
        val complete = rings == ringTotal
        val ringColor = if (complete) Color.rgb(151, 247, 194) else Color.rgb(255, 211, 115)
        val rr = min(pillH * .17f, ringW * .11f)
        val rx = ringRect.left + rr * 1.8f
        val ry = ringRect.top + pillH * .39f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1.5f, rr * .32f)
        paint.color = ringColor
        c.drawCircle(rx, ry, rr, paint)
        paint.style = Paint.Style.FILL
        fitText(c, ringCountText, ringRect.left + ringW * .65f, ry, ringW * .57f, ts * .32f)
        val barLeft = ringRect.left + ringW * .12f
        val barRight = ringRect.right - ringW * .12f
        val barTop = ringRect.bottom - pillH * .22f
        val barHeight = pillH * .075f
        paint.color = Color.rgb(56, 76, 85)
        AngularUi.sweep(path, barLeft, barTop, barRight, barTop+barHeight)
        c.drawPath(path, paint)
        val fraction = (rings.toFloat() / ringTotal.coerceAtLeast(1)).coerceIn(0f, 1f)
        if (fraction > 0f) {
            paint.color = ringColor
            AngularUi.sweep(path,barLeft,barTop,barLeft + (barRight-barLeft)*fraction,barTop+barHeight)
            c.drawPath(path,paint)
        }

        // Only use the space actually remaining between counters.
        val levelLeft = livesRect.right + m
        val levelRight = ringRect.left - m
        if (levelRight - levelLeft >= ts * 1.10f) {
            val levelText = levelLabels[levelIndex]
            paint.textSize = ts * .32f
            val levelW = min(paint.measureText(levelText) + ts * .65f, levelRight - levelLeft)
            val cx = (levelLeft + levelRight) / 2f
            val levelRect = hudRectC.apply { set(cx - levelW / 2f, top, cx + levelW / 2f, top + pillH) }
            chip(levelRect)
            paint.color = Color.WHITE
            fitText(c, levelText, cx, levelRect.centerY(), levelW - ts * .24f, ts * .32f)
        }

        chip(pauseBtn)
        paint.color = Color.rgb(226, 245, 251)
        val bw = pillH * .10f
        val bh = pillH * .37f
        val gap = pillH * .075f
        val cy = pauseBtn.centerY()
        val cx = pauseBtn.centerX()
        AngularUi.cut(path,cx-gap-bw,cy-bh/2f,cx-gap,cy+bh/2f,bw*.28f)
        c.drawPath(path,paint)
        AngularUi.cut(path,cx+gap,cy-bh/2f,cx+gap+bw,cy+bh/2f,bw*.28f)
        c.drawPath(path,paint)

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
            AngularUi.cut(path,rect.left,rect.top,rect.right,rect.bottom,bh2*.22f)
            c.drawPath(path,paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1.5f, ts * 0.025f)
            paint.color = Color.argb((100 * a).toInt(), 255, 255, 255)
            AngularUi.cut(path,rect.left,rect.top,rect.right,rect.bottom,bh2*.22f)
            c.drawPath(path,paint)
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
        val cx = b.centerX()
        val cy = b.centerY()
        val bevel = b.height() * (if (kind == 2) .25f else .20f)

        // Reuse the existing size, handedness and pressed-state hit targets.
        paint.style = Paint.Style.FILL
        paint.shader = null
        val shade = ctlShades[kind + if (pressed) 3 else 0]
        if (!lowGraphics && shade != null) paint.shader = shade
        else paint.color = if (pressed) Color.argb(215, 57, 167, 205) else Color.argb(158, 10, 21, 32)
        AngularUi.octagon(path,b.left,b.top,b.right,b.bottom,bevel)
        c.drawPath(path,paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(1.5f,b.height()*.025f)
        paint.strokeJoin = Paint.Join.MITER
        paint.strokeCap = Paint.Cap.BUTT
        paint.color = if (pressed) Color.argb(235, 133, 238, 255) else Color.argb(165, 160, 229, 244)
        val inset = paint.strokeWidth*.5f
        AngularUi.octagon(path,b.left+inset,b.top+inset,b.right-inset,b.bottom-inset,bevel)
        c.drawPath(path,paint)
        paint.style = Paint.Style.FILL
        paint.color = if (pressed) Color.rgb(130,241,255) else Color.argb(200,96,210,237)
        val y = b.top + b.height()*.055f
        c.drawLine(cx-b.width()*.16f,y,cx+b.width()*.16f,y,paint)

        // High-contrast chevrons mirror the angular navigation rails.
        val s = b.height() * .19f
        path.rewind()
        when (kind) {
            0 -> { path.moveTo(cx+s*.40f,cy-s); path.lineTo(cx-s*.58f,cy); path.lineTo(cx+s*.40f,cy+s) }
            1 -> { path.moveTo(cx-s*.40f,cy-s); path.lineTo(cx+s*.58f,cy); path.lineTo(cx-s*.40f,cy+s) }
            else -> {
                path.moveTo(cx-s,cy+s*.35f); path.lineTo(cx,cy-s*.70f); path.lineTo(cx+s,cy+s*.35f)
                path.moveTo(cx-s,cy-s*.19f); path.lineTo(cx,cy-s*1.24f); path.lineTo(cx+s,cy-s*.19f)
            }
        }
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.MITER
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeWidth = max(2f,b.height()*.050f)
        paint.color = Color.argb(235,245,250,255)
        c.drawPath(path,paint)
        paint.style = Paint.Style.FILL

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
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(160, 7, 17, 32)
            c.drawRect(0f, 0f, w, h, paint)
            menuArt.drawPause(c, pauseFrame(w, h), pauseLevelLabels[levelIndex])
            for (b in currentButtons()) {
                val kind = when (b.id) {
                    B_RESUME -> MenuButtonKind.PLAY
                    B_SETTINGS -> MenuButtonKind.SETTINGS
                    B_RESTART -> MenuButtonKind.RESTART
                    B_MENU -> MenuButtonKind.BACK
                    B_QUIT -> MenuButtonKind.QUIT
                    else -> MenuButtonKind.OPTION
                }
                menuArt.drawButton(c, b.rect, b.label, kind, b.enabled, Color.TRANSPARENT)
            }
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
                sub = "Spare lives: $lives  -  tap to ${if (hasCp) "continue from checkpoint" else "retry"}"
                titleColor = Color.rgb(255, 120, 100)
            }
            State.LEVEL_DONE -> {
                title = "Level Complete!"
                sub = "Rings $ringCountText  -  tap to continue"
                titleColor = Color.rgb(120, 255, 150)
            }
            State.GAME_OVER -> {
                title = "Game Over"
                sub = "Rings $ringCountText  -  tap for menu"
                titleColor = Color.rgb(255, 110, 110)
            }
            else -> {
                title = "You Win!"
                sub = "Rings $albumRings/$allRingTotal  -  tap for menu"
                titleColor = Color.rgb(255, 230, 100)
            }
        }

        // panel
        val pw = min(w * 0.75f, h * 1.8f)
        val ph = h * 0.32f
        rect.set((w - pw) / 2f, h * 0.33f, (w + pw) / 2f, h * 0.33f + ph)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(170, 20, 30, 55)
        AngularUi.cut(path,rect.left,rect.top,rect.right,rect.bottom,ts*.45f)
        c.drawPath(path,paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(2f, ts * 0.04f)
        paint.color = Color.argb(120, 255, 255, 255)
        AngularUi.cut(path,rect.left,rect.top,rect.right,rect.bottom,ts*.45f)
        c.drawPath(path,paint)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.color = titleColor
        paint.textSize = ts * 1.0f
        c.drawText(title, w / 2f, h * 0.46f, paint)
        paint.color = Color.WHITE
        paint.textSize = ts * 0.42f
        c.drawText(sub, w / 2f, h * 0.46f + ts * 0.8f, paint)
        val reward = newlyUnlockedSkin
        if (state == State.LEVEL_DONE && reward != null) {
            paint.color = reward.accent
            fitText(c, "Skin unlocked: ${reward.title}  •  Equip in Skins", w / 2f,
                h * .615f, pw * .88f, ts * .35f)
        }
        paint.textAlign = Paint.Align.LEFT
    }
}







