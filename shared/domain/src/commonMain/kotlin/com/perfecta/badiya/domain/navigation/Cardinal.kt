package com.perfecta.badiya.domain.navigation

import com.perfecta.badiya.domain.geo.Geo

/** The eight compass points, with the Arabic words used across the app. */
enum class Cardinal(val arabic: String, val english: String, val centerDeg: Double) {
    N("شمال", "North", 0.0),
    NE("شمال شرقي", "Northeast", 45.0),
    E("شرق", "East", 90.0),
    SE("جنوب شرقي", "Southeast", 135.0),
    S("جنوب", "South", 180.0),
    SW("جنوب غربي", "Southwest", 225.0),
    W("غرب", "West", 270.0),
    NW("شمال غربي", "Northwest", 315.0);

    companion object {
        fun of(bearingDeg: Double): Cardinal {
            val i = ((Geo.normalize(bearingDeg) + 22.5) / 45.0).toInt() % 8
            return entries[i]
        }
    }
}

/** Where a target is relative to the direction the user is facing. */
enum class RelativeDirection(val arabic: String, val english: String) {
    AHEAD("أمامك", "Ahead"),
    AHEAD_RIGHT("أمامك إلى اليمين", "Ahead on your right"),
    RIGHT("على يمينك", "On your right"),
    BEHIND_RIGHT("على يمينك، خلفك قليلاً", "On your right, slightly behind"),
    BEHIND("خلفك", "Behind you"),
    BEHIND_LEFT("على يسارك، خلفك قليلاً", "On your left, slightly behind"),
    LEFT("على يسارك", "On your left"),
    AHEAD_LEFT("أمامك إلى اليسار", "Ahead on your left");

    companion object {
        /** [relativeDeg] is target bearing minus heading. */
        fun of(relativeDeg: Double): RelativeDirection {
            val r = Geo.signed(relativeDeg)
            return when {
                r in -20.0..20.0 -> AHEAD
                r > 20.0 && r <= 65.0 -> AHEAD_RIGHT
                r > 65.0 && r <= 110.0 -> RIGHT
                r > 110.0 && r <= 160.0 -> BEHIND_RIGHT
                r < -20.0 && r >= -65.0 -> AHEAD_LEFT
                r < -65.0 && r >= -110.0 -> LEFT
                r < -110.0 && r >= -160.0 -> BEHIND_LEFT
                else -> BEHIND
            }
        }
    }
}
