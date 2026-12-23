package com.mire.bounce

internal const val LEVELS_PER_CHAPTER = 5

internal data class Chapter(val name: String, val backdrop: Backdrop, val accent: Int)
internal val CHAPTERS = listOf(
    Chapter("Enchanted Forest", Backdrop.FOREST, 0xff8ee8ae.toInt()),
    Chapter("Island Coast", Backdrop.ISLAND, 0xff49e7e9.toInt()),
    Chapter("Lantern Village", Backdrop.VILLAGE, 0xffffc57e.toInt()),
    Chapter("Mountain Peaks", Backdrop.MOUNTAIN, 0xffb7d7ff.toInt()),
    Chapter("Steel City", Backdrop.CITY, 0xffffd08a.toInt()),
    Chapter("Skyline Rooftops", Backdrop.ROOFTOP, 0xff90b8ff.toInt())
)

internal fun chapterOf(levelIndex: Int): Int =
    (levelIndex / LEVELS_PER_CHAPTER).coerceIn(0, CHAPTERS.lastIndex)
