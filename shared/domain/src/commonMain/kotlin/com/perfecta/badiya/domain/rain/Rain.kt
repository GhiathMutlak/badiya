package com.perfecta.badiya.domain.rain

import com.perfecta.badiya.domain.geo.Geo
import com.perfecta.badiya.domain.geo.GeoPoint

enum class RainPeriod(val days: Int) { DAY(1), WEEK(7), SEASON(84) }

/**
 * Accumulated rain on a regular lat/lon grid, millimetres per cell, row 0 at the north.
 * [daysAgoOfLastRain] holds, per cell, how many days ago the last rain fell (-1: none in the period).
 */
class RainGrid(
    val west: Double, val south: Double, val cellDeg: Double,
    val cols: Int, val rows: Int,
    val mm: FloatArray,
    val daysAgoOfLastRain: IntArray,
    val period: RainPeriod,
    val updatedAtIso: String,
) {
    init { require(mm.size == cols * rows && daysAgoOfLastRain.size == cols * rows) }
    fun cellCenter(c: Int, r: Int) = GeoPoint(south + (rows - r - 0.5) * cellDeg, west + (c + 0.5) * cellDeg)
}

data class RainArea(val center: GeoPoint, val totalMm: Double, val peakMm: Double, val daysAgo: Int, val distanceM: Double, val bearingDeg: Double)

/** Groups wet cells into areas and ranks them by distance from the user (WX-02). */
object NearestRain {
    fun find(grid: RainGrid, user: GeoPoint, minMm: Double = 2.0, limit: Int = 5): List<RainArea> {
        val seen = BooleanArray(grid.mm.size)
        val areas = mutableListOf<RainArea>()
        for (start in grid.mm.indices) {
            if (seen[start] || grid.mm[start] < minMm) continue
            val stack = ArrayDeque<Int>().apply { add(start) }
            seen[start] = true
            var sumMm = 0.0; var peak = 0.0; var latSum = 0.0; var lonSum = 0.0; var weight = 0.0; var days = Int.MAX_VALUE
            while (stack.isNotEmpty()) {
                val i = stack.removeLast()
                val c = i % grid.cols; val r = i / grid.cols
                val v = grid.mm[i].toDouble()
                val p = grid.cellCenter(c, r)
                sumMm += v; peak = maxOf(peak, v); latSum += p.lat * v; lonSum += p.lon * v; weight += v
                grid.daysAgoOfLastRain[i].takeIf { it >= 0 }?.let { days = minOf(days, it) }
                for ((dc, dr) in NEIGHBOURS) {
                    val nc = c + dc; val nr = r + dr
                    if (nc !in 0 until grid.cols || nr !in 0 until grid.rows) continue
                    val j = nr * grid.cols + nc
                    if (!seen[j] && grid.mm[j] >= minMm) { seen[j] = true; stack.add(j) }
                }
            }
            val center = GeoPoint(latSum / weight, lonSum / weight)
            areas += RainArea(center, sumMm, peak, if (days == Int.MAX_VALUE) -1 else days,
                Geo.distanceMeters(user, center), Geo.bearing(user, center))
        }
        return areas.sortedBy { it.distanceM }.take(limit)
    }

    private val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
}
