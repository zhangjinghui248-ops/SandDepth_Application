package com.sand_depth.application.image

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

object QuadGeometry {
    fun defaultCorners(inset: Float = 0.08f): List<Offset> = listOf(
        Offset(inset, inset),
        Offset(1f - inset, inset),
        Offset(1f - inset, 1f - inset),
        Offset(inset, 1f - inset)
    )

    fun isValid(points: List<Offset>): Boolean {
        if (points.size != 4) return false
        if (points.any { it.x < 0f || it.x > 1f || it.y < 0f || it.y > 1f }) return false
        if (abs(polygonArea(points)) < 0.01f) return false

        var sign = 0
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % 4]
            val c = points[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (abs(cross) < 1e-6f) continue
            val localSign = if (cross > 0f) 1 else -1
            if (sign == 0) {
                sign = localSign
            } else if (sign != localSign) {
                return false
            }
        }
        return sign != 0
    }

    fun polygonArea(points: List<Offset>): Float {
        if (points.size < 3) return 0f
        var area = 0f
        for (i in points.indices) {
            val p = points[i]
            val q = points[(i + 1) % points.size]
            area += p.x * q.y - q.x * p.y
        }
        return area * 0.5f
    }
}

