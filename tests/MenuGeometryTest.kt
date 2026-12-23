package com.mire.bounce

/** Standalone layout test: compile with MenuGeometry.kt using kotlinc. */
fun main() {
    val sizes = listOf(
        floatArrayOf(1280f,720f,20f,20f,20f,20f),
        floatArrayOf(1920f,1080f,30f,30f,30f,30f),
        floatArrayOf(2400f,1080f,110f,20f,20f,20f),
        floatArrayOf(2340f,1080f,20f,20f,110f,20f),
        floatArrayOf(1024f,768f,10f,10f,10f,10f),
        floatArrayOf(800f,480f,10f,10f,10f,10f),
        floatArrayOf(720f,1280f,20f,20f,20f,20f),
        floatArrayOf(480f,320f,10f,10f,10f,10f)
    )
    fun within(a: MenuBox, b: MenuBox) =
        a.width > 0f && a.height > 0f &&
            a.left >= b.left - 0.01f && a.right <= b.right + 0.01f &&
            a.top >= b.top - 0.01f && a.bottom <= b.bottom + 0.01f
    fun overlaps(a: MenuBox, b: MenuBox) =
        a.left < b.right - 0.01f && a.right > b.left + 0.01f &&
            a.top < b.bottom - 0.01f && a.bottom > b.top + 0.01f
    fun verify(boxes: List<MenuBox>, safe: MenuBox) {
        check(boxes.all { within(it, safe) })
        for (i in boxes.indices) for (j in i+1 until boxes.size) {
            check(!overlaps(boxes[i], boxes[j])) { "Layout collision at $i and $j" }
        }
    }
    sizes.forEach { a ->
        val f = MenuGeometry.calculate(a[0], a[1], a[2], a[3], a[4], a[5], 30)
        verify(listOf(f.title, f.hero, f.progress, f.play, f.newGame, f.levels, f.settings, f.skins, f.quit, f.credit), f.safe)
        verify(f.options + f.levelBack, f.safe)
        verify(f.resetActions, f.safe)
        verify(f.difficultyCards + f.levelBack, f.safe)
        verify(f.chapterCards + f.levelBack, f.safe)
        verify(f.skinCards + f.levelBack, f.safe)
        verify(listOf(f.stageBanner) + f.levelCards + f.levelBack, f.safe)
        check(f.options.size == 9 && f.difficultyCards.size == 4 && f.chapterCards.size == 6 && f.skinCards.size == 6 && f.levelCards.size == 5)
    }
    println("PASS: menu bounds and touch targets on 8 screen configurations")
}
