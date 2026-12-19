package com.mire.bounce

import android.content.Context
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
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class GameView(context: Context, private val onQuit: () -> Unit) :
    SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private companion object {
        const val STEP = 1f / 120f
        const val HB = 0.4f            // ball radius / half box, in tiles
        const val EPS = 0.001f
        const val GRAVITY = 28f
        const val MAX_FALL = 22f
        const val MAX_VX = 5.2f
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
        const val B_LEVEL_BASE = 100

        val LIFE_OPTIONS = intArrayOf(3, 5, 2)
    }

    private enum class Screen { MENU, LEVELS, SETTINGS, GAME }
    private enum class State { PLAYING, DEAD, LEVEL_DONE, GAME_OVER, WON }

    private class Btn(val id: Int, val label: String, val rect: RectF, val enabled: Boolean = true)

    private var thread: Thread? = null
    @Volatile private var running = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val skyPaint = Paint()
    private val path = Path()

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
        running = true
        thread = Thread(this).also { it.start() }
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

    fun onActivityPause() = audio.pause()
    fun onActivityResume() = audio.resume()
    fun onActivityDestroy() = audio.release()

    /** Returns true if the back press was used by the game. */
    fun handleBack(): Boolean {
        if (screen == Screen.MENU) return false
        backPending = true
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(110, 198, 255), Color.rgb(214, 240, 255), Shader.TileMode.CLAMP
        )
        val ts = h / 12f
        pauseBtn.set(w - ts * 1.15f, ts * 0.1f, w - ts * 0.15f, ts * 1.1f)
        layoutControls()
    }

    private fun layoutControls() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val f = when (ctlSize) {
            0 -> 0.19f
            2 -> 0.29f
            else -> 0.24f
        }
        val s = h * f
        val m = h * 0.05f
        val j = s * 1.3f
        if (!lefty) {
            leftBtn.set(m, h - m - s, m + s, h - m)
            rightBtn.set(m * 2 + s, h - m - s, m * 2 + s * 2, h - m)
            jumpBtn.set(w - m - j, h - m - j, w - m, h - m)
        } else {
            jumpBtn.set(m, h - m - j, m + j, h - m)
            rightBtn.set(w - m - s, h - m - s, w - m, h - m)
            leftBtn.set(w - m * 2 - s * 2, h - m - s, w - m * 2 - s, h - m)
        }
    }

    override fun run() {
        var last = System.nanoTime()
        var acc = 0f
        while (running) {
            val now = System.nanoTime()
            var dt = (now - last) / 1e9f
            last = now
            if (dt > 0.1f) dt = 0.1f
            acc += dt
            while (acc >= STEP) {
                update(STEP)
                acc -= STEP
            }
            val canvas = holder.lockCanvas()
            if (canvas != null) {
                try {
                    renderFrame(canvas)
                } finally {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
            val spent = (System.nanoTime() - now) / 1_000_000L
            if (spent < 16) {
                try {
                    Thread.sleep(16 - spent)
                } catch (e: InterruptedException) {
                    // ignore
                }
            }
        }
    }

    // ---------------------------------------------------------------- prefs

    private fun loadPrefs() {
        musicOn = prefs.getBoolean("music", true)
        sfxOn = prefs.getBoolean("sfx", true)
        lifeSetting = prefs.getInt("lives", 3)
        ctlSize = prefs.getInt("ctl", 1).coerceIn(0, 2)
        lefty = prefs.getBoolean("lefty", false)
        unlockAll = prefs.getBoolean("all", false)
        unlocked = prefs.getInt("unlocked", 1).coerceIn(1, LEVELS.size)
        best = prefs.getInt("best", 0)
    }

    private fun savePrefs() {
        prefs.edit()
            .putBoolean("music", musicOn)
            .putBoolean("sfx", sfxOn)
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

    private fun onOff(b: Boolean): String = if (b) "ON" else "OFF"

    private fun currentButtons(): List<Btn> {
        val w = width.toFloat()
        val h = height.toFloat()
        val out = ArrayList<Btn>()
        if (screen == Screen.GAME) {
            if (paused) {
                val bw = min(w * 0.5f, h * 1.2f)
                out.add(colBtn(B_RESUME, "Resume", 0, h * 0.32f, h * 0.14f, h * 0.17f, bw, w))
                out.add(colBtn(B_RESTART, "Restart level", 1, h * 0.32f, h * 0.14f, h * 0.17f, bw, w))
                out.add(colBtn(B_MENU, "Main menu", 2, h * 0.32f, h * 0.14f, h * 0.17f, bw, w))
            }
            return out
        }
        when (screen) {
            Screen.MENU -> {
                val bw = min(w * 0.5f, h * 1.1f)
                out.add(colBtn(B_PLAY, "Play", 0, h * 0.34f, h * 0.13f, h * 0.155f, bw, w))
                out.add(colBtn(B_LEVELS, "Levels", 1, h * 0.34f, h * 0.13f, h * 0.155f, bw, w))
                out.add(colBtn(B_SETTINGS, "Settings", 2, h * 0.34f, h * 0.13f, h * 0.155f, bw, w))
                out.add(colBtn(B_QUIT, "Quit", 3, h * 0.34f, h * 0.13f, h * 0.155f, bw, w))
            }
            Screen.SETTINGS -> {
                val bw = min(w * 0.6f, h * 1.4f)
                val top = h * 0.17f
                val bh = h * 0.095f
                val st = h * 0.115f
                val lifeName = when (lifeSetting) {
                    5 -> "Easy"
                    3 -> "Normal"
                    else -> "Hard"
                }
                out.add(colBtn(B_MUSIC, "Music: ${onOff(musicOn)}", 0, top, bh, st, bw, w))
                out.add(colBtn(B_SFX, "Sound effects: ${onOff(sfxOn)}", 1, top, bh, st, bw, w))
                out.add(colBtn(B_LIVES, "Lives: $lifeSetting ($lifeName)", 2, top, bh, st, bw, w))
                val sizeName = when (ctlSize) {
                    0 -> "Small"
                    2 -> "Large"
                    else -> "Medium"
                }
                out.add(colBtn(B_CTL, "Control size: $sizeName", 3, top, bh, st, bw, w))
                out.add(colBtn(B_HAND, "Layout: ${if (lefty) "Left-handed" else "Right-handed"}", 4, top, bh, st, bw, w))
                out.add(colBtn(B_ALL, "All levels: ${if (unlockAll) "Unlocked" else "Locked"}", 5, top, bh, st, bw, w))
                out.add(colBtn(B_BACK, "Back", 6, top, bh, st, bw, w))
            }
            Screen.LEVELS -> {
                val n = LEVELS.size
                val cols = 8
                val cell = min(w * 0.9f / cols, h * 0.2f)
                val gap = cell * 0.12f
                val left0 = (w - cols * cell) / 2f
                val top0 = h * 0.22f
                for (i in 0 until n) {
                    val rr = i / cols
                    val cc = i % cols
                    val l = left0 + cc * cell + gap / 2f
                    val t = top0 + rr * cell + gap / 2f
                    out.add(Btn(B_LEVEL_BASE + i, "${i + 1}", RectF(l, t, l + cell - gap, t + cell - gap), isUnlocked(i)))
                }
                val bw = min(w * 0.4f, h * 0.9f)
                out.add(colBtn(B_BACK, "Back", 0, h * 0.84f, h * 0.11f, 0f, bw, w))
            }
            else -> {}
        }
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
                ctlSize = (ctlSize + 1) % 3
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
    }

    private fun goMenu() {
        best = max(best, score)
        savePrefs()
        screen = Screen.MENU
        paused = false
        audio.setTrack("menu")
    }

    private fun loadLevel() = loadLevelData(levelIndex)

    private fun loadLevelData(index: Int) {
        val def = LEVELS[index]
        lh = def.rows.size
        lw = def.rows.maxOf { it.length }
        grid = Array(lh) { r ->
            CharArray(lw) { c -> if (c < def.rows[r].length) def.rows[r][c] else ' ' }
        }
        for (r in 0 until lh) {
            for (c in 0 until lw) {
                if (grid[r][c] == 'S') {
                    x = c + 0.5f
                    y = r + 0.5f
                    grid[r][c] = ' '
                }
            }
        }
        vx = 0f
        vy = 0f
        angle = 0f
        onGround = false
        coyote = 0f
        jumpBuf = 0f
        hasCp = false
        state = State.PLAYING
        stateTime = 0f
        introTime = 2.4f
    }

    private fun respawnAtCheckpoint() {
        x = cpX
        y = cpY
        vx = 0f
        vy = 0f
        onGround = false
        coyote = 0f
        jumpBuf = 0f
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

    private fun solid(c: Int, r: Int): Boolean {
        if (c < 0 || c >= lw) return true
        if (r < 0 || r >= lh) return false
        return grid[r][c] == '#'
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
        val accel = if (dir == 0) 45f else 70f
        vx = approach(vx, dir * MAX_VX, accel * dt)

        if (jumpPressed) {
            jumpPressed = false
            jumpBuf = 0.12f
        }
        jumpBuf -= dt
        coyote -= dt
        if (onGround) coyote = 0.1f
        if (jumpBuf > 0f && coyote > 0f) {
            vy = -JUMP_V
            jumpBuf = 0f
            coyote = 0f
            onGround = false
            audio.sfx("jump")
        }
        vy += GRAVITY * dt
        if (!jump && vy < 0f) vy += 40f * dt   // release early = short hop
        if (vy > MAX_FALL) vy = MAX_FALL

        x += vx * dt
        collideX()
        y += vy * dt
        onGround = false
        collideY()
        angle += vx * dt / HB

        checkTiles()
        if (state == State.PLAYING && y > lh + 2f) die()
    }

    private fun collideX() {
        val r0 = floor(y - HB + EPS).toInt()
        val r1 = floor(y + HB - EPS).toInt()
        if (vx > 0f) {
            val c = floor(x + HB).toInt()
            for (r in r0..r1) {
                if (solid(c, r)) {
                    x = c - HB
                    vx = 0f
                    break
                }
            }
        } else if (vx < 0f) {
            val c = floor(x - HB).toInt()
            for (r in r0..r1) {
                if (solid(c, r)) {
                    x = c + 1 + HB
                    vx = 0f
                    break
                }
            }
        }
    }

    private fun collideY() {
        val c0 = floor(x - HB + EPS).toInt()
        val c1 = floor(x + HB - EPS).toInt()
        if (vy > 0f) {
            val r = floor(y + HB).toInt()
            for (c in c0..c1) {
                if (solid(c, r)) {
                    y = r - HB
                    vy = 0f
                    onGround = true
                    break
                }
            }
        } else if (vy < 0f) {
            val r = floor(y - HB).toInt()
            for (c in c0..c1) {
                if (solid(c, r)) {
                    y = r + 1 + HB
                    vy = 0f
                    break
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
                    '~' -> if (y + HB > r + 0.35f) { die(); return }
                    'o' -> { grid[r][c] = ' '; score += 10; audio.sfx("ring") }
                    'C' -> {
                        grid[r][c] = 'c'
                        hasCp = true
                        cpX = c + 0.5f
                        cpY = r + 0.5f
                        audio.sfx("ring")
                    }
                    'b' -> if (vy >= 0f && y + HB > r + 0.5f) {
                        vy = -SPRING_V
                        onGround = false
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

    private fun renderMenus(c: Canvas, w: Float, h: Float) {
        c.drawRect(0f, 0f, w, h, skyPaint)
        // clouds
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(220, 255, 255, 255)
        for (i in 0 until 4) {
            val cx = ((i * 0.31f * w + time * 18f * (1f + i * 0.3f)) % (w + 400f)) - 200f
            val cy = h * (0.1f + 0.08f * i)
            val r = h * 0.05f
            c.drawCircle(cx, cy, r, paint)
            c.drawCircle(cx + r * 1.1f, cy + r * 0.2f, r * 1.2f, paint)
            c.drawCircle(cx + r * 2.3f, cy, r, paint)
        }
        // ground strip
        val gy = h * 0.9f
        paint.color = Color.rgb(180, 71, 43)
        c.drawRect(0f, gy, w, h, paint)
        paint.color = Color.rgb(76, 175, 80)
        c.drawRect(0f, gy, w, gy + h * 0.025f, paint)

        if (screen == Screen.MENU) {
            // bouncing balls
            val br = h * 0.07f
            drawBallAt(c, w * 0.17f, gy - br - abs(sin(time * 3.2f)) * h * 0.3f, br, time * 3f)
            drawBallAt(c, w * 0.83f, gy - br - abs(sin(time * 3.2f + 1.5f)) * h * 0.3f, br, -time * 3f)
            // title
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = h * 0.15f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = h * 0.014f
            paint.color = Color.rgb(90, 0, 0)
            c.drawText("BOUNCE BALL", w / 2f, h * 0.24f, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(226, 32, 32)
            c.drawText("BOUNCE BALL", w / 2f, h * 0.24f, paint)
            paint.textSize = h * 0.05f
            paint.color = Color.rgb(20, 30, 70)
            c.drawText("Best score: $best    Levels unlocked: ${if (unlockAll) LEVELS.size else unlocked}/${LEVELS.size}", w / 2f, h * 0.31f, paint)
        } else {
            paint.textAlign = Paint.Align.CENTER
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(20, 30, 70)
            paint.textSize = h * 0.09f
            val title = if (screen == Screen.LEVELS) "Select level" else "Settings"
            c.drawText(title, w / 2f, h * (if (screen == Screen.LEVELS) 0.15f else 0.12f), paint)
        }
        for (b in currentButtons()) drawUiBtn(c, b)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawUiBtn(c: Canvas, b: Btn) {
        val rad = b.rect.height() * 0.25f
        paint.style = Paint.Style.FILL
        paint.color = if (b.enabled) Color.argb(240, 255, 255, 255) else Color.argb(120, 190, 190, 190)
        c.drawRoundRect(b.rect, rad, rad, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = max(3f, b.rect.height() * 0.04f)
        paint.color = Color.rgb(20, 30, 70)
        c.drawRoundRect(b.rect, rad, rad, paint)
        paint.style = Paint.Style.FILL
        paint.color = if (b.enabled) Color.rgb(20, 30, 70) else Color.rgb(120, 120, 130)
        fitText(c, b.label, b.rect.centerX(), b.rect.centerY(), b.rect.width() * 0.9f, b.rect.height() * 0.45f)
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
        c.drawRect(0f, 0f, w, h, skyPaint)

        val camX = (x * ts - w / 2f).coerceIn(0f, max(0f, lw * ts - w))
        val c0 = max(0, floor(camX / ts).toInt())
        val c1 = min(lw - 1, floor((camX + w) / ts).toInt())

        for (r in 0 until lh) {
            for (col in c0..c1) {
                val ch = grid[r][col]
                if (ch == ' ') continue
                drawTile(c, ch, col, r, col * ts - camX, r * ts, ts)
            }
        }

        if (state != State.DEAD && state != State.GAME_OVER) {
            drawBallAt(c, x * ts - camX, y * ts, HB * ts, angle)
        }

        drawHud(c, w, h, ts)
        drawControls(c)
        drawOverlay(c, w, h, ts)
    }

    private fun drawTile(c: Canvas, ch: Char, col: Int, r: Int, l: Float, t: Float, ts: Float) {
        when (ch) {
            '#' -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(180, 71, 43)
                c.drawRect(l, t, l + ts + 1f, t + ts + 1f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = ts * 0.05f
                paint.color = Color.rgb(130, 48, 28)
                c.drawRect(l, t, l + ts, t + ts, paint)
                c.drawLine(l, t + ts * 0.5f, l + ts, t + ts * 0.5f, paint)
                if (r == 0 || grid[r - 1][col] != '#') {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.rgb(76, 175, 80)
                    c.drawRect(l, t, l + ts + 1f, t + ts * 0.2f, paint)
                }
            }
            '^' -> {
                path.reset()
                path.moveTo(l + ts * 0.1f, t + ts)
                path.lineTo(l + ts * 0.5f, t + ts * 0.45f)
                path.lineTo(l + ts * 0.9f, t + ts)
                path.close()
                fillStroke(c, Color.rgb(200, 205, 215))
            }
            'v' -> {
                path.reset()
                path.moveTo(l + ts * 0.1f, t)
                path.lineTo(l + ts * 0.5f, t + ts * 0.55f)
                path.lineTo(l + ts * 0.9f, t)
                path.close()
                fillStroke(c, Color.rgb(200, 205, 215))
            }
            '~' -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(215, 35, 115, 215)
                c.drawRect(l, t, l + ts + 1f, t + ts + 1f, paint)
                val wob = sin(time * 3f + col) * ts * 0.03f
                paint.color = Color.argb(150, 190, 225, 255)
                c.drawRect(l, t + wob + ts * 0.04f, l + ts + 1f, t + wob + ts * 0.14f, paint)
            }
            'o' -> {
                val pulse = 1f + 0.1f * sin(time * 5f + col)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = ts * 0.09f
                paint.color = Color.rgb(255, 196, 0)
                c.drawCircle(l + ts / 2f, t + ts / 2f, ts * 0.22f * pulse, paint)
            }
            'b' -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(70, 70, 80)
                c.drawRect(l + ts * 0.15f, t + ts * 0.85f, l + ts * 0.85f, t + ts + 1f, paint)
                paint.color = Color.rgb(255, 160, 0)
                c.drawRect(l + ts * 0.25f, t + ts * 0.6f, l + ts * 0.75f, t + ts * 0.85f, paint)
                paint.color = Color.rgb(230, 40, 40)
                c.drawRect(l + ts * 0.1f, t + ts * 0.48f, l + ts * 0.9f, t + ts * 0.62f, paint)
            }
            'G' -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(90, 90, 100)
                c.drawRect(l + ts * 0.45f, t, l + ts * 0.55f, t + ts + 1f, paint)
                if (r == 0 || grid[r - 1][col] != 'G') {
                    path.reset()
                    path.moveTo(l + ts * 0.55f, t + ts * 0.05f)
                    path.lineTo(l + ts * 0.98f, t + ts * 0.3f)
                    path.lineTo(l + ts * 0.55f, t + ts * 0.55f)
                    path.close()
                    paint.color = Color.rgb(50, 200, 90)
                    c.drawPath(path, paint)
                }
            }
            'C', 'c' -> {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(90, 90, 100)
                c.drawRect(l + ts * 0.45f, t + ts * 0.1f, l + ts * 0.53f, t + ts + 1f, paint)
                path.reset()
                path.moveTo(l + ts * 0.53f, t + ts * 0.1f)
                path.lineTo(l + ts * 0.9f, t + ts * 0.28f)
                path.lineTo(l + ts * 0.53f, t + ts * 0.46f)
                path.close()
                paint.color = if (ch == 'c') Color.rgb(50, 200, 90) else Color.rgb(255, 140, 0)
                c.drawPath(path, paint)
            }
        }
    }

    private fun fillStroke(c: Canvas, fill: Int) {
        paint.style = Paint.Style.FILL
        paint.color = fill
        c.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.rgb(70, 75, 90)
        c.drawPath(path, paint)
    }

    private fun drawBallAt(c: Canvas, bx: Float, by: Float, br: Float, ang: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(226, 32, 32)
        c.drawCircle(bx, by, br, paint)
        c.save()
        c.rotate(Math.toDegrees(ang.toDouble()).toFloat(), bx, by)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = br * 0.2f
        paint.color = Color.rgb(120, 0, 0)
        c.drawLine(bx - br * 0.65f, by, bx + br * 0.65f, by, paint)
        c.restore()
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(200, 255, 255, 255)
        c.drawCircle(bx - br * 0.35f, by - br * 0.4f, br * 0.2f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = br * 0.08f
        paint.color = Color.rgb(90, 0, 0)
        c.drawCircle(bx, by, br, paint)
    }

    private fun drawHud(c: Canvas, w: Float, h: Float, ts: Float) {
        paint.style = Paint.Style.FILL
        for (i in 0 until lives) {
            paint.color = Color.rgb(226, 32, 32)
            c.drawCircle(ts * 0.45f + i * ts * 0.5f, ts * 0.4f, ts * 0.17f, paint)
        }
        paint.textSize = ts * 0.42f
        paint.color = Color.rgb(20, 30, 70)
        paint.textAlign = Paint.Align.CENTER
        c.drawText("Level ${levelIndex + 1}/${LEVELS.size}", w / 2f, ts * 0.52f, paint)
        paint.textAlign = Paint.Align.RIGHT
        c.drawText("Score $score", pauseBtn.left - ts * 0.25f, ts * 0.52f, paint)
        paint.textAlign = Paint.Align.LEFT

        // pause button
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(110, 255, 255, 255)
        c.drawRoundRect(pauseBtn, ts * 0.2f, ts * 0.2f, paint)
        paint.color = Color.argb(220, 20, 30, 70)
        val bw = pauseBtn.width() * 0.16f
        val bh = pauseBtn.height() * 0.5f
        c.drawRect(pauseBtn.centerX() - bw * 1.6f, pauseBtn.centerY() - bh / 2f,
            pauseBtn.centerX() - bw * 0.6f, pauseBtn.centerY() + bh / 2f, paint)
        c.drawRect(pauseBtn.centerX() + bw * 0.6f, pauseBtn.centerY() - bh / 2f,
            pauseBtn.centerX() + bw * 1.6f, pauseBtn.centerY() + bh / 2f, paint)

        if (state == State.PLAYING && introTime > 0f && !paused) {
            val a = min(1f, introTime / 0.6f)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = ts * 0.8f
            paint.color = Color.argb((255 * a).toInt(), 20, 30, 70)
            c.drawText(LEVELS[levelIndex].name, w / 2f, h * 0.3f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawControls(c: Canvas) {
        drawCtl(c, leftBtn, left, 0)
        drawCtl(c, rightBtn, right, 1)
        drawCtl(c, jumpBtn, jump, 2)
    }

    private fun drawCtl(c: Canvas, b: RectF, pressed: Boolean, kind: Int) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(if (pressed) 150 else 85, 255, 255, 255)
        val rad = b.height() * 0.25f
        if (kind == 2) c.drawCircle(b.centerX(), b.centerY(), b.height() / 2f, paint)
        else c.drawRoundRect(b, rad, rad, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = Color.argb(160, 20, 30, 70)
        if (kind == 2) c.drawCircle(b.centerX(), b.centerY(), b.height() / 2f, paint)
        else c.drawRoundRect(b, rad, rad, paint)

        val cx = b.centerX()
        val cy = b.centerY()
        val s = b.height() * 0.22f
        path.reset()
        when (kind) {
            0 -> { path.moveTo(cx - s, cy); path.lineTo(cx + s, cy - s); path.lineTo(cx + s, cy + s) }
            1 -> { path.moveTo(cx + s, cy); path.lineTo(cx - s, cy - s); path.lineTo(cx - s, cy + s) }
            else -> { path.moveTo(cx, cy - s); path.lineTo(cx - s, cy + s); path.lineTo(cx + s, cy + s) }
        }
        path.close()
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(200, 20, 30, 70)
        c.drawPath(path, paint)
    }

    private fun drawOverlay(c: Canvas, w: Float, h: Float, ts: Float) {
        if (paused) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(150, 0, 0, 0)
            c.drawRect(0f, 0f, w, h, paint)
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = ts * 1.0f
            c.drawText("Paused", w / 2f, h * 0.24f, paint)
            for (b in currentButtons()) drawUiBtn(c, b)
            paint.textAlign = Paint.Align.LEFT
            return
        }
        if (state == State.PLAYING) return
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(150, 0, 0, 0)
        c.drawRect(0f, 0f, w, h, paint)
        val title: String
        val sub: String
        when (state) {
            State.DEAD -> {
                title = "Ouch!"
                sub = "Lives left: $lives  -  tap to ${if (hasCp) "continue from checkpoint" else "retry"}"
            }
            State.LEVEL_DONE -> {
                title = "Level complete!"
                sub = "Score $score  -  tap to continue"
            }
            State.GAME_OVER -> {
                title = "Game over"
                sub = "Final score $score  -  tap for menu"
            }
            else -> {
                title = "You win!"
                sub = "Final score $score  -  tap for menu"
            }
        }
        paint.textAlign = Paint.Align.CENTER
        paint.color = Color.WHITE
        paint.textSize = ts * 1.1f
        c.drawText(title, w / 2f, h * 0.45f, paint)
        paint.textSize = ts * 0.5f
        c.drawText(sub, w / 2f, h * 0.45f + ts * 0.9f, paint)
        paint.textAlign = Paint.Align.LEFT
    }
}
