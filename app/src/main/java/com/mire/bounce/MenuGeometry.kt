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
    val skins: MenuBox,
    val quit: MenuBox,
    val credit: MenuBox,
    val options: List<MenuBox>,
    val difficultyCards: List<MenuBox>,
    val resetActions: List<MenuBox>,
    val chapterCards: List<MenuBox>,
    val skinCards: List<MenuBox>,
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
        val skins: MenuBox
        val quit: MenuBox
        val credit: MenuBox
        if (landscape) {
            val rail = min(sw * .46f, sh * 1.05f) / sw
            val gap = sh * .06f / sw
            title = box(0f, .025f, rail, .20f)
            progress = box(0f, .205f, rail, .31f)
            play = box(0f, .37f, rail, .51f)
            newGame = box(0f, .535f, rail, .655f)
            levels = box(0f, .68f, (rail - gap * .42f)/2f, .79f)
            settings = box((rail + gap * .42f)/2f, .68f, rail, .79f)
            skins = box(0f, .81f, (rail - gap * .42f)/2f, .91f)
            quit = box((rail + gap * .42f)/2f, .81f, rail, .91f)
            credit = box(0f, .94f, rail, .995f)
            hero = box(rail+gap, .02f, 1f, .98f)
        } else {
            title = box(0f, .005f, 1f, .12f)
            hero = box(0f, .13f, 1f, .395f)
            progress = box(0f, .41f, 1f, .49f)
            play = box(0f, .52f, 1f, .64f)
            newGame = box(0f, .66f, 1f, .76f)
            levels = box(0f, .78f, .485f, .86f)
            settings = box(.515f, .78f, 1f, .86f)
            skins = box(0f, .88f, .485f, .95f)
            quit = box(.515f, .88f, 1f, .95f)
            credit = box(0f, .965f, 1f, .997f)
        }

        val options = ArrayList<MenuBox>(8)
        if (landscape) {
            for (i in 0 until 8) {
                val row = i / 2
                val col = i % 2
                val x = if (col == 0) 0.035f else 0.52f
                val y = 0.18f + row * 0.166f
                options.add(box(x, y, x + 0.445f, y + 0.145f))
            }
        } else {
            for (i in 0 until 8) {
                val y = 0.17f + i * 0.084f
                options.add(box(0.015f, y, 0.985f, y + 0.073f))
            }
        }

        // Four large, simple choices; no tiny text or separate confirm tap.
        val difficultyCards = List(4) { i ->
            if (landscape) {
                val x = if (i % 2 == 0) .035f else .52f
                val y = .22f + (i / 2) * .30f
                box(x, y, x + .445f, y + .255f)
            } else {
                val y = .18f + i * .163f
                box(.035f, y, .965f, y + .14f)
            }
        }

        val resetActions = if (landscape) listOf(
            box(.12f, .66f, .475f, .83f),
            box(.525f, .66f, .88f, .83f)
        ) else listOf(
            box(.075f, .64f, .925f, .76f),
            box(.075f, .79f, .925f, .91f)
        )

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

        val skinH = (0.62f - gapY * (chapterRows - 1)) / chapterRows
        val skinCards = List(6) { i ->
            val x = (i % chapterCols) * (cw + gapX)
            val y = 0.21f + (i / chapterCols) * (skinH + gapY)
            box(x, y, x + cw, y + skinH)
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
        return MenuLayout(safe, title, hero, progress, play, newGame, levels, settings, skins, quit, credit,
            options, difficultyCards, resetActions, chapters, skinCards, banner, cards, levelBack)
    }
}
