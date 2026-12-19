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
    val levels: MenuBox,
    val settings: MenuBox,
    val quit: MenuBox,
    val credit: MenuBox,
    val options: List<MenuBox>,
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
        val levels: MenuBox
        val settings: MenuBox
        val quit: MenuBox
        val credit: MenuBox
        if (landscape) {
            val rail = min(sw * 0.435f, sh * 0.95f) / sw
            val gap = sh * 0.052f / sw
            val scene = rail + gap
            title = box(0f, 0.025f, rail, 0.355f)
            play = box(0f, 0.40f, rail, 0.56f)
            levels = box(0f, 0.585f, (rail - gap * 0.45f) / 2f, 0.725f)
            settings = box((rail + gap * 0.45f) / 2f, 0.585f, rail, 0.725f)
            quit = box(0f, 0.75f, rail, 0.865f)
            credit = box(0f, 0.916f, rail, 0.99f)
            hero = box(scene, 0f, 1f, 0.744f)
            progress = box(scene, 0.775f, 1f, 0.99f)
        } else {
            // Compact fallback for unusual aspect ratios and configuration changes.
            title = box(0f, 0f, 1f, 0.17f)
            hero = box(0f, 0.19f, 1f, 0.46f)
            progress = box(0f, 0.48f, 1f, 0.603f)
            play = box(0f, 0.625f, 1f, 0.735f)
            levels = box(0f, 0.75f, 0.485f, 0.844f)
            settings = box(0.515f, 0.75f, 1f, 0.844f)
            quit = box(0f, 0.86f, 1f, 0.939f)
            credit = box(0f, 0.95f, 1f, 0.997f)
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

        val cols = when {
            sw / sh >= 1.65f -> 10
            sw / sh >= 1.25f -> 8
            else -> 5
        }
        val rows = max(1, (count + cols - 1) / cols)
        val cell = min(sw / cols, sh * 0.65f / rows)
        val gap = cell * 0.105f
        val firstX = safe.cx - cols * cell / 2f
        val firstY = safe.top + sh * 0.175f + (sh * 0.65f - rows * cell) / 2f
        val cards = ArrayList<MenuBox>(count)
        for (i in 0 until count) {
            val x = firstX + i % cols * cell
            val y = firstY + i / cols * cell
            cards.add(MenuBox(x + gap / 2f, y + gap / 2f, x + cell - gap / 2f, y + cell - gap / 2f))
        }
        val backWidth = min(sw * 0.40f, sh * 0.72f)
        val levelBack = MenuBox(safe.cx - backWidth / 2f, safe.top + sh * 0.865f,
            safe.cx + backWidth / 2f, safe.top + sh * 0.99f)
        return MenuLayout(safe, title, hero, progress, play, levels, settings, quit, credit, options, cards, levelBack)
    }
}
