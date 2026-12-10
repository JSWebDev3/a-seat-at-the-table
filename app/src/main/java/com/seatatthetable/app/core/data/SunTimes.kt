package com.seatatthetable.app.core.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sunset on the phone, with no internet and no API key (NOAA solar equations, about a minute off at most).
 * Iftar is at Maghrib, which starts at sunset. Mosques may add a few minutes, so the app says "check with your mosque".
 */
object SunTimes {

    /** Sunset (sun 0.833 degrees below the horizon) in [zone]. Null where the sun doesn't set that day. */
    fun sunset(date: LocalDate, lat: Double, lng: Double, zone: ZoneId): LocalTime? {
        val gamma = 2 * PI / 365.0 * (date.dayOfYear - 1 + 0.5)
        val eqTime = 229.18 * (
            0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma)
            )
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) - 0.006758 * cos(2 * gamma) +
            0.000907 * sin(2 * gamma) - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        val latR = Math.toRadians(lat)
        val cosHa = cos(Math.toRadians(90.833)) / (cos(latR) * cos(decl)) - tan(latR) * tan(decl)
        if (cosHa < -1.0 || cosHa > 1.0) return null
        val ha = Math.toDegrees(acos(cosHa))
        val utcMinutes = 720 - 4 * (lng - ha) - eqTime
        val seconds = (utcMinutes * 60).toLong()
        return date.atStartOfDay(ZoneOffset.UTC).plusSeconds(seconds).withZoneSameInstant(zone).toLocalTime()
    }

    /** Iftar time: sunset, rounded up to the next whole minute (never early). */
    fun iftar(date: LocalDate, lat: Double, lng: Double, zone: ZoneId): LocalTime? =
        sunset(date, lat, lng, zone)?.let { t ->
            val minutes = ceil(t.toSecondOfDay() / 60.0).toInt().coerceAtMost(24 * 60 - 1)
            LocalTime.of(minutes / 60, minutes % 60)
        }
}
