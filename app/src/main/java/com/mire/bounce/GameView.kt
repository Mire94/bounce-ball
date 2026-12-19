package com.mire.bounce

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    private companion object {
        const val STEP = 1f / 120f
        const val HB = 0.4f            // ball radius / half box, in tiles
        const val EPS = 0.001f
        const val GRAVITY = 28f
        const val MAX_FALL = 22f
        const val MAX_VX = 5.2f
        const val JUMP_V = 12f
        const val SPRING_V = 19f
        const val START_LIVES = 3
    }

    private enum class State { PLAYING, DEAD, LEVEL_DONE, GAME_OVER, WON }

    private var thread: Thread? = null
    @Volatile private var running = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val skyPaint = Paint()
    private val rect = RectF()
    private val path = Path()

    // game state
    private var state = State.PLAYING
    private var levelIndex = 0
    private var lives = START_LIVES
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

    // input
    @Volatile private var left = false
    @Volatile private var right = false
    @Volatile private var jump = false
    @Volatile private var jumpPressed = false
    @Volatile private var tapPending = false
    private val leftBtn = RectF()
    private val rightBtn = RectF()
    private val jumpBtn = RectF()

    init {
        holder.addCallback(this)
        isFocusable = true
        restartGame()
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
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        skyPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.rgb(110, 198, 255), Color.rgb(214, 240, 255), Shader.TileMode.CLAMP
        )
        val s = h * 0.24f
        val m = h * 0.05f
        leftBtn.set(m, h - m - s, m + s, h - m)
        rightBtn.set(m * 2 + s, h - m - s, m * 2 + s * 2, h - m)
        jumpBtn.set(w - m - s * 1.3f, h - m - s * 1.3f, w - m, h - m)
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

    // ---------------------------------------------------------------- input

    override fun onTouchEvent(e: MotionEvent): Boolean {
        var l = false
        var r = false
        var j = false
        val action = e.actionMasked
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
        left = l
        right = r
        if (j && !jump) jumpPressed = true
        jump = j
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            tapPending = true
        }
        return true
    }

    private fun hitBtn(b: RectF, px: Float, py: Float): Boolean {
        val pad = b.height() * 0.15f
        return px >= b.left - pad && px <= b.right + pad && py >= b.top - pad && py <= b.bottom + pad
    }

    // ---------------------------------------------------------------- game flow

    private fun restartGame() {
        levelIndex = 0
        lives = START_LIVES
        score = 0
        scoreAtStart = 0
        loadLevel()
    }

    private fun loadLevel() {
        val def = LEVELS[levelIndex]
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
        state = State.PLAYING
        stateTime = 0f
        introTime = 2.4f
    }

    private fun onTap() {
        when (state) {
            State.DEAD -> loadLevel()
            State.LEVEL_DONE -> {
                levelIndex++
                if (levelIndex >= LEVELS.size) {
                    levelIndex = LEVELS.size - 1
                    state = State.WON
                    stateTime = 0f
                } else {
                    scoreAtStart = score
                    loadLevel()
                }
            }
            State.GAME_OVER, State.WON -> restartGame()
            State.PLAYING -> {}
        }
    }

    private fun die() {
        lives--
        if (lives > 0) {
            score = scoreAtStart
            state = State.DEAD
        } else {
            state = State.GAME_OVER
        }
        stateTime = 0f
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
        if (state != State.PLAYING) {
            stateTime += dt
            if (tap && stateTime > 0.5f) onTap()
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
                    'o' -> { grid[r][c] = ' '; score += 10 }
                    'b' -> if (vy >= 0f && y + HB > r + 0.5f) { vy = -SPRING_V; onGround = false }
                    'G' -> { state = State.LEVEL_DONE; stateTime = 0f; score += 100; return }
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

        if (state != State.DEAD && state != State.GAME_OVER) drawBall(c, ts, camX)

        drawHud(c, w, h, ts)
        drawButtons(c)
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

    private fun drawBall(c: Canvas, ts: Float, camX: Float) {
        val bx = x * ts - camX
        val by = y * ts
        val br = HB * ts
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(226, 32, 32)
        c.drawCircle(bx, by, br, paint)
        c.save()
        c.rotate(Math.toDegrees(angle.toDouble()).toFloat(), bx, by)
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
        c.drawText("Score $score", w - ts * 0.4f, ts * 0.52f, paint)
        paint.textAlign = Paint.Align.LEFT

        if (state == State.PLAYING && introTime > 0f) {
            val a = min(1f, introTime / 0.6f)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = ts * 0.8f
            paint.color = Color.argb((255 * a).toInt(), 20, 30, 70)
            c.drawText(LEVELS[levelIndex].name, w / 2f, h * 0.3f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawButtons(c: Canvas) {
        drawBtn(c, leftBtn, left, 0)
        drawBtn(c, rightBtn, right, 1)
        drawBtn(c, jumpBtn, jump, 2)
    }

    private fun drawBtn(c: Canvas, b: RectF, pressed: Boolean, kind: Int) {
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
        if (state == State.PLAYING) return
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(150, 0, 0, 0)
        c.drawRect(0f, 0f, w, h, paint)
        val title: String
        val sub: String
        when (state) {
            State.DEAD -> { title = "Ouch!"; sub = "Lives left: $lives  -  tap to retry" }
            State.LEVEL_DONE -> { title = "Level complete!"; sub = "Score $score  -  tap to continue" }
            State.GAME_OVER -> { title = "Game over"; sub = "Final score $score  -  tap to play again" }
            else -> { title = "You win!"; sub = "Final score $score  -  tap to play again" }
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
