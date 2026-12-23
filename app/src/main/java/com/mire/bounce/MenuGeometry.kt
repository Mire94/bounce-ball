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
            // Selected ribbon and five full-width, vertically stacked open rails.
            val rail = min(sw * .47f, sh * 1.10f) / sw
            val gap = sh * .03f / sw
            val subLeft = rail * .06f
            val subRight = rail * .83f
            title = box(0f, .025f, rail, .225f)
            progress = box(0f, .235f, rail, .318f)
            play = box(0f, .336f, rail, .447f)
            newGame = box(subLeft, .453f, subRight, .546f)
            levels = box(subLeft, .552f, subRight, .645f)
            skins = box(subLeft, .651f, subRight, .744f)
            settings = box(subLeft, .750f, subRight, .843f)
            quit = box(subLeft, .849f, subRight, .942f)
            credit = box(0f, .952f, rail, .995f)
            hero = box(rail + gap, .02f, 1f, .98f)
        } else {
            // Portrait/small-screen fallback: retain generous two-column touch targets.
            title = box(0f, .015f, 1f, .19f)
            hero = box(0f, .20f, 1f, .405f)
            progress = box(0f, .425f, 1f, .485f)
            play = box(0f, .51f, 1f, .635f)
            newGame = box(0f, .66f, .485f, .735f)
            levels = box(.515f, .66f, 1f, .735f)
            skins = box(0f, .75f, .485f, .825f)
            settings = box(.515f, .75f, 1f, .825f)
            quit = box(.25f, .84f, .75f, .915f)
            credit = box(0f, .945f, 1f, .99f)
        }

        // Nine settings, including separate switches for temporary access.
        val options = ArrayList<MenuBox>(9)
        if (landscape) {
            for (i in 0 until 9) {
                val row = i / 2
                val col = i % 2
                val x = if (col == 0) 0f else .515f
                val y = .165f + row * .135f
                options.add(box(x, y, x + .485f, y + .119f))
            }
        } else {
            for (i in 0 until 9) {
                val y = .153f + i * .077f
                options.add(box(0f, y, 1f, y + .068f))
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
