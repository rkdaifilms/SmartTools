package com.smarttools.calendar

/** Normalize a heading to the range [0, 360). */
internal fun normalizeHeading(degrees: Float): Float {
    return ((degrees % 360f) + 360f) % 360f
}

/** Signed shortest turn from the phone heading to the target bearing, in [-180, 180). */
internal fun relativeBearingDegrees(targetBearing: Float, phoneHeading: Float): Float {
    return normalizeHeading(targetBearing - phoneHeading + 180f) - 180f
}

/** Eight-point compass label for a heading in degrees clockwise from north. */
internal fun compassPoint(heading: Float): String {
    return when (((normalizeHeading(heading) + 22.5f) / 45f).toInt() % 8) {
        0 -> "N"
        1 -> "NE"
        2 -> "E"
        3 -> "SE"
        4 -> "S"
        5 -> "SW"
        6 -> "W"
        else -> "NW"
    }
}


/** A GPS fix is usable for live compass correction only while its timestamp is recent. */
internal fun isLocationFixFresh(fixTimeMillis: Long, nowMillis: Long, maxAgeMillis: Long = 30_000L): Boolean {
    val age = nowMillis - fixTimeMillis
    return age in 0L..maxAgeMillis
}
