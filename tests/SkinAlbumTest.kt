package com.mire.bounce

/** Standalone test: compile with BallSkin.kt, no Android dependencies. */
fun main() {
    val totals = IntArray(30) { 3 * (5 + it / 5) }
    val masks = IntArray(30)
    val album = SkinAlbum(totals, 5)
    fun fillWorld(chapter: Int) {
        for (i in chapter * 5 until chapter * 5 + 5) masks[i] = (1 shl totals[i]) - 1
        album.update(masks)
    }
    album.update(masks)
    check(BallSkin.ALL.size == 6)
    check(album.isUnlocked(BallSkin.BLUE_SPIRIT))
    check(BallSkin.ALL.drop(1).none { album.isUnlocked(it) })
    check(BallSkin.ALL.map(album::required) == listOf(75,90,105,120,135,150))
    fillWorld(0)
    check(BallSkin.ALL.drop(1).none { album.isUnlocked(it) })
    for (skin in BallSkin.ALL.drop(1)) {
        fillWorld(skin.chapter)
        val i = skin.chapter * 5 + 4
        masks[i] = masks[i] and 1.inv()
        album.update(masks)
        check(album.collected(skin) == album.required(skin)-1)
        check(!album.isUnlocked(skin))
        check(album.restore(skin.key) == BallSkin.BLUE_SPIRIT)
        masks[i] = masks[i] or 1
        album.update(masks)
        check(album.isUnlocked(skin))
        check(album.restore(skin.key) == skin)
        check(album.collected(skin) == album.required(skin))
        album.update(masks)
        check(album.collected(skin) == album.required(skin))
        check(BallSkin.ALL.drop(skin.ordinal + 1).none { album.isUnlocked(it) })
    }
    // Reload from old ring-mask data, not an extra unlock flag.
    val restored = SkinAlbum(totals, 5)
    restored.update(masks)
    check(BallSkin.ALL.all { restored.isUnlocked(it) })
    check(restored.restore("unknown") == BallSkin.BLUE_SPIRIT)
    masks.fill(0); masks[5] = Int.MIN_VALUE
    restored.update(masks)
    check(restored.collected(BallSkin.TIDE_PEARL) == 0)
    check(restored.restore(BallSkin.TIDE_PEARL.key) == BallSkin.BLUE_SPIRIT)
    println("PASS: all five per-world requirements, replay, persistence, reset, invalid bits and invalid selection")
}
