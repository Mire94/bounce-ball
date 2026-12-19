package com.mire.bounce

/**
 * Tile top endpoints in tile coordinates (screen y goes downward).
 * / and backslash are 45° ramps. u/U ascend half a tile each;
 * D/d descend half a tile each. The same profile is used for art and physics.
 */
internal object TerrainProfile {
    fun isRamp(ch: Char): Boolean =
        ch == '/' || ch == '\\' || ch == 'u' || ch == 'U' || ch == 'D' || ch == 'd'

    fun isSolid(ch: Char): Boolean = ch == '#' || isRamp(ch)

    fun left(ch: Char): Float = when (ch) {
        '/', 'u' -> 1f
        'U', 'd' -> 0.5f
        else -> 0f
    }

    fun right(ch: Char): Float = when (ch) {
        '\\', 'd' -> 1f
        'u', 'D' -> 0.5f
        else -> 0f
    }

    fun grade(ch: Char): Float = right(ch) - left(ch)

    fun tilt(ch: Char): Float = when (ch) {
        '/' -> -45f
        '\\' -> 45f
        'u', 'U' -> -26.565052f
        'D', 'd' -> 26.565052f
        else -> 0f
    }
}
