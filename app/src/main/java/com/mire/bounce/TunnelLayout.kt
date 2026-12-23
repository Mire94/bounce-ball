package com.mire.bounce

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * One continuous heightfield for the solid roof above each passage. The
 * renderer and circle collision use the exact same line segments, including
 * the sloping shoulders. A zero-depth segment is open sky.
 */
internal class TunnelLayout(profile: String) {
    val step = if (profile.startsWith("@")) CurveSamples.STEP else 0.5f
    val depth = if (profile.startsWith("@")) CurveSamples.decode(profile.substring(1)) else FloatArray(profile.length) { (if (profile[it] in 'a'..'z') 36 + (profile[it] - 'a') else Character.digit(profile[it], 36)) * 0.25f }
    private val grades = FloatArray(max(0, depth.size - 1)) { (depth[it + 1] - depth[it]) / step }
    private val tangent = FloatArray(grades.size) { grades[it] / sqrt(1f + grades[it] * grades[it]) }

    data class Run(val first: Int, val last: Int, val grade: Float)
    data class Span(val first: Int, val last: Int, val maxDepth: Float, val runs: List<Run>, val step: Float) {
        val left: Float get() = first * step
        val right: Float get() = last * step
    }

    // Merge neighboring collinear segments once per level, not once per frame.
    val spans: List<Span> = buildList {
        var i = 0
        while (i < grades.size) {
            if (depth[i] == 0f && depth[i + 1] == 0f) {
                i++
                continue
            }
            val first = i
            var peak = depth[i]
            val runs = ArrayList<Run>()
            while (i < grades.size && (depth[i] > 0f || depth[i + 1] > 0f)) {
                val runStart = i
                val grade = grades[i]
                do {
                    i++
                    peak = max(peak, depth[i])
                } while (i < grades.size && grades[i] == grade &&
                    (depth[i] > 0f || depth[i + 1] > 0f))
                runs.add(Run(runStart, i, grade))
            }
            add(Span(first, i, peak, runs, step))
        }
    }

    /** Interpolated underside shared by the portal artwork and roof collision. */
    fun surface(x: Float): Float {
        val i = floor(x / step).toInt()
        if (i !in grades.indices) return 0f
        return depth[i] + grades[i] * (x - i * step)
    }

    /** Minimum legal ball-center Y, including tangency to the finite segments. */
    fun ceilingLimit(x: Float, radius: Float): Float {
        if (grades.isEmpty()) return radius
        val i0 = max(0, floor((x - radius) / step).toInt())
        val i1 = min(grades.lastIndex, floor((x + radius) / step).toInt())
        var best = radius
        for (i in i0..i1) {
            if (depth[i] == 0f && depth[i + 1] == 0f) continue
            val left = i * step
            // For an underside, the tangent point moves TOWARD the deeper end.
            val contact = (x + radius * tangent[i]).coerceIn(left, left + step)
            val offset = abs(x - contact)
            if (offset >= radius) continue
            val bottom = depth[i] + grades[i] * (contact - left)
            val reach = sqrt(max(0f, radius * radius - offset * offset))
            best = max(best, bottom + reach)
        }
        return best
    }
}
