package com.mire.bounce

import kotlin.math.min

internal data class PauseLayout(val panel: MenuBox, val title: MenuBox, val buttons: List<MenuBox>)

/** Shared pause hitboxes and art; the controls page leaves actual touch
 * controls completely visible beneath its panel even at XL size. */
internal object PauseGeometry {
    fun calculate(safe: MenuBox, controlsTop: Float, editing: Boolean): PauseLayout {
        val sh = safe.height
        val width = min(safe.width * 0.96f, sh * (if (editing) 1.8f else 1.85f))
        val bottom = if (editing) min(safe.top + sh * 0.56f, controlsTop - sh * 0.025f)
            .coerceAtLeast(safe.top + sh * 0.30f) else safe.top + sh * 0.92f
        val top = if (editing) safe.top else safe.top + sh * 0.08f
        val panel = MenuBox(safe.cx - width / 2f, top, safe.cx + width / 2f, bottom)
        val pad = min(panel.height * 0.09f, panel.width * 0.04f)
        val left = panel.left + pad
        val right = panel.right - pad
        val gap = pad * 0.65f
        val title = MenuBox(left, top + pad * 0.60f, right, top + panel.height * (if (editing) 0.28f else 0.20f))
        val start = top + panel.height * (if (editing) 0.34f else 0.25f)
        val end = bottom - pad
        val rows = if (editing) 2 else 4
        val bh = (end - start - gap * (rows - 1)) / rows
        val bw = (right - left - gap) / 2f
        val buttons = List(rows * 2) { i ->
            val row = i / 2
            val col = i % 2
            val l = left + col * (bw + gap)
            val t = start + row * (bh + gap)
            MenuBox(l, t, l + bw, t + bh)
        }
        return PauseLayout(panel, title, buttons)
    }
}
