package com.mire.bounce

import kotlin.math.min
import kotlin.math.max

/** Pure geometry shared by the renderer and the touch hitboxes. */
internal data class MenuBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val cx: Float get() = (left + right) / 2f
    val cy: Float get() = (top + bottom) / 2f
}

internal data class MenuLayout(
    val safe: MenuBox,
    val title: MenuBox,
    val hero: MenuBox,
    val progress: MenuBox,
    val play: MenuBox,
    val newGame: MenuBox,
    val levels: MenuBox,
    val settings: MenuBox,
    val quit: MenuBox,
    val credit: MenuBox,
    val options: List<MenuBox>,
    val chapterCards: List<MenuBox>,
    val stageBanner: MenuBox,
    val levelCards: List<MenuBox>,
    val levelBack: MenuBox
)

internal object MenuGeometry {
    fun calculate(w: Float, h: Float, il: Float, it: Float, ir: Float, ib: Float, count: Int): MenuLayout {
        // Clamp unusual insets during an orientation transition.
        val left = il.coerceIn(0f, w * 0.2f)
        val top = it.coerceIn(0f, h * 0.2f)
        val right = w - ir.coerceIn(0f, w * 0.2f)
        val bottom = h - ib.coerceIn(0f, h * 0.2f)
        val margin = min(right - left, bottom - top) * 0.044f
        val safe = MenuBox(left + margin, top + margin, right - margin, bottom - margin)
        val sw = safe.width
        val sh = safe.height
        val landscape = sw >= sh * 1.25f
        fun box(x: Float, y: Float, x2: Float, y2: Float) =
            MenuBox(safe.left + x * sw, safe.top + y * sh, safe.left + x2 * sw, safe.top + y2 * sh)

        val title: MenuBox
        val hero: MenuBox
        val progress: MenuBox
        val play: MenuBox
        val newGame: MenuBox
        val levels: MenuBox
        val settings: MenuBox
        val quit: MenuBox
        val credit: MenuBox
        if (landscape) {
            val rail = min(sw * 0.435f, sh * 0.95f) / sw
            val gap = sh * 0.052f / sw
            val scene = rail + gap
            title = box(0f, 0.005f, rail, 0.30f)
            play = box(0f, 0.325f, rail, 0.475f)
            newGame = box(0f, 0.495f, rail, 0.62f)
            levels = box(0f, 0.64f, (rail - gap * 0.45f) / 2f, 0.77f)
            settings = box((rail + gap * 0.45f) / 2f, 0.64f, rail, 0.77f)
            quit = box(0f, 0.79f, rail, 0.905f)
            credit = box(0f, 0.93f, rail, 0.99f)
            hero = box(scene, 0f, 1f, 0.744f)
            progress = box(scene, 0.775f, 1f, 0.99f)
        } else {
            // Compact fallback during unexpected configuration changes.
            title = box(0f, 0f, 1f, 0.14f)
            hero = box(0f, 0.15f, 1f, 0.40f)
            progress = box(0f, 0.42f, 1f, 0.51f)
            play = box(0f, 0.53f, 1f, 0.64f)
            newGame = box(0f, 0.66f, 1f, 0.76f)
            levels = box(0f, 0.78f, 0.485f, 0.86f)
            settings = box(0.515f, 0.78f, 1f, 0.86f)
            quit = box(0f, 0.88f, 1f, 0.95f)
            credit = box(0f, 0.965f, 1f, 0.997f)
        }

        val options = ArrayList<MenuBox>(8)
        if (landscape) {
            for (i in 0 until 8) {
                val row = i / 2
                val col = i % 2
                val x = if (col == 0) 0.035f else 0.52f
                val y = 0.20f + row * 0.195f
                options.add(box(x, y, x + 0.445f, y + 0.15f))
            }
        } else {
            for (i in 0 until 8) {
                val y = 0.18f + i * 0.101f
                options.add(box(0.015f, y, 0.985f, y + 0.087f))
            }
        }

        // Six illustrated worlds, each containing exactly five levels.
        val chapterCols = if (landscape) 3 else 2
        val chapterRows = 6 / chapterCols
        val gapX = 0.024f
        val gapY = 0.028f
        val cw = (1f - gapX * (chapterCols - 1)) / chapterCols
        val ch = (0.66f - gapY * (chapterRows - 1)) / chapterRows
        val chapters = List(6) { i ->
            val x = (i % chapterCols) * (cw + gapX)
            val y = 0.17f + (i / chapterCols) * (ch + gapY)
            box(x, y, x + cw, y + ch)
        }

        val banner = if (landscape) box(0f, 0.17f, 1f, 0.53f) else box(0f, 0.17f, 1f, 0.35f)
        val stageCols = if (landscape) 5 else 2
        val stageRows = (5 + stageCols - 1) / stageCols
        val stageY = if (landscape) 0.57f else 0.38f
        val stageW = (1f - gapX * (stageCols - 1)) / stageCols
        val stageH = (0.83f - stageY - gapY * (stageRows - 1)) / stageRows
        val cards = List(5) { i ->
            val x = (i % stageCols) * (stageW + gapX)
            val y = stageY + (i / stageCols) * (stageH + gapY)
            box(x, y, x + stageW, y + stageH)
        }
        val backWidth = min(sw * 0.40f, sh * 0.72f)
        val levelBack = MenuBox(safe.cx - backWidth / 2f, safe.top + sh * 0.865f,
            safe.cx + backWidth / 2f, safe.top + sh * 0.99f)
        return MenuLayout(safe, title, hero, progress, play, newGame, levels, settings, quit, credit,
            options, chapters, banner, cards, levelBack)
    }
}
