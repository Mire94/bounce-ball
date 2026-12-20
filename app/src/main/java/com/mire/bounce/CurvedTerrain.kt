package com.mire.bounce

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Offline-generated, fine sampled heightfields. Collision and drawing use
 * identical segments. No spline solving, allocations or random generation
 * during a frame. 1/8 tile horizontally, 1/512 tile vertically. */
internal object CurveSamples {
    const val RATE = 8
    const val STEP = 1f / RATE
    private const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz+/"
    fun decode(encoded: String): FloatArray = FloatArray(encoded.length / 3) { i ->
        val at = i * 3
        if (encoded[at] == '_') Float.NaN else
            (DIGITS.indexOf(encoded[at]) * 4096 + DIGITS.indexOf(encoded[at + 1]) * 64 +
                DIGITS.indexOf(encoded[at + 2])) / 512f
    }
}

internal class CurvedTerrain(encoded: String) {
    val height = CurveSamples.decode(encoded)
    private val grade = FloatArray(max(0, height.size - 1)) { i ->
        (height[i + 1] - height[i]) * CurveSamples.RATE
    }
    private val tangent = FloatArray(grade.size) { i ->
        val g = grade[i]
        g / sqrt(1f + g * g)
    }
    data class Span(val first: Int, val last: Int)
    val spans: List<Span> = buildList {
        var i = 0
        while (i < grade.size) {
            if (!grade[i].isFinite()) { i++; continue }
            val start = i
            while (i < grade.size && grade[i].isFinite()) i++
            add(Span(start, i))
        }
    }

    var contactX = 0f
        private set
    var contactY = 0f
        private set
    var contactGrade = 0f
        private set

    /** Exact circle tangent to the finite visible segments, including the
     * rounded crest and valley, where center-x is not the contact point. */
    fun feet(x: Float, radius: Float): Float {
        val first = max(0, floor((x - radius) * CurveSamples.RATE).toInt())
        val last = min(grade.lastIndex, floor((x + radius) * CurveSamples.RATE).toInt())
        var best = Float.POSITIVE_INFINITY
        contactGrade = 0f
        for (i in first..last) {
            val g = grade[i]
            if (!g.isFinite()) continue
            val left = i * CurveSamples.STEP
            val px = (x - radius * tangent[i]).coerceIn(left, left + CurveSamples.STEP)
            val dx = abs(x - px)
            if (dx >= radius) continue
            val py = height[i] + g * (px - left)
            val feet = py + radius - sqrt(max(0f, radius * radius - dx * dx))
            if (feet < best) {
                best = feet
                contactX = px
                contactY = py
                contactGrade = g
            }
        }
        return best
    }

    fun surface(x: Float): Float {
        val i = floor(x * CurveSamples.RATE).toInt()
        if (i !in grade.indices || !grade[i].isFinite()) return Float.POSITIVE_INFINITY
        return height[i] + grade[i] * (x - i * CurveSamples.STEP)
    }

    // A swept lateral circle cannot enter a hill or the edge of an island
    // while airborne. Grounded movement is snapped to its tangent first.
    fun blocks(x: Float, y: Float, radius: Float, epsilon: Float): Boolean =
        y + radius > feet(x, radius) + epsilon
}
