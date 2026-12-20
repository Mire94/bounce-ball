package com.mire.bounce

import kotlin.math.min

internal data class PauseLayout(val panel: MenuBox, val title: MenuBox, val buttons: List<MenuBox>)

/** Compact pause panel: prominent resume, then two paired rows. */
internal object PauseGeometry {
    fun calculate(safe: MenuBox): PauseLayout {
        val sh = safe.height
        val width = min(safe.width * 0.94f, sh * 1.48f)
        val top = safe.top + sh * 0.15f
        val bottom = safe.top + sh * 0.85f
        val panel = MenuBox(safe.cx - width / 2f, top, safe.cx + width / 2f, bottom)
        val pad = min(panel.height * 0.08f, panel.width * 0.045f)
        val left = panel.left + pad
        val right = panel.right - pad
        val gap = pad * 0.65f
        val title = MenuBox(left, top + pad * 0.60f, right, top + panel.height * 0.23f)
        val start = top + panel.height * 0.29f
        val end = bottom - pad
        val bh = (end - start - gap * 2f) / 3f
        val bw = (right - left - gap) / 2f
        val buttons = List(5) { i ->
            if (i == 0) MenuBox(left, start, right, start + bh)
            else {
                val row = 1 + (i - 1) / 2
                val col = (i - 1) % 2
                val l = left + col * (bw + gap)
                val t = start + row * (bh + gap)
                MenuBox(l, t, l + bw, t + bh)
            }
        }
        return PauseLayout(panel, title, buttons)
    }
}
