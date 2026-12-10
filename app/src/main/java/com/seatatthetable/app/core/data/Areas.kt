package com.seatatthetable.app.core.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Area-level map pins. A pin is the middle of a neighbourhood, never a host's address:
 * the exact address stays hidden until the host accepts a request.
 *
 * Demo city: Toronto. To use another city, change the coordinates here (nothing else needs to change).
 */
data class AreaPin(val name: String, val lat: Double, val lng: Double)

object Areas {
    val known: List<AreaPin> = listOf(
        AreaPin("Downtown", 43.6532, -79.3832),
        AreaPin("Eastgate", 43.6955, -79.2905),
        AreaPin("Northside", 43.7615, -79.4111),
    )

    /** How far the shaded circle around a pin reaches, in metres. Big enough to hide any one street. */
    const val CIRCLE_RADIUS_M = 1_500.0

    /** Time zone of the demo city. Iftar times are shown in it. */
    val zone: ZoneId = ZoneId.of("America/Toronto")

    /** The area's pin, or the middle of the city for areas the map does not know. */
    fun pinFor(area: String): AreaPin = find(area) ?: center

    /** Iftar time (sunset) in this area on this day. */
    fun iftarTime(date: LocalDate, area: String): LocalTime {
        val pin = pinFor(area)
        return SunTimes.iftar(date, pin.lat, pin.lng, zone) ?: LocalTime.of(18, 0)
    }

    fun find(area: String): AreaPin? = known.firstOrNull { it.name.equals(area.trim(), ignoreCase = true) }

    /** Middle of all known pins, used to frame the map at first. */
    val center: AreaPin
        get() = AreaPin("center", known.map { it.lat }.average(), known.map { it.lng }.average())
}

/** All the open iftars in one area. [pin] is null for areas the map does not know yet. */
data class AreaSummary(val area: String, val pin: AreaPin?, val seats: List<Seat>) {
    val seatsLeft: Int get() = seats.sumOf { it.seatsLeft }
}

/**
 * Groups seats by area for the map. Areas on the map come first, then the busiest ones.
 * Area names are matched without caring about case or extra spaces.
 */
fun areaSummaries(seats: List<Seat>): List<AreaSummary> =
    seats.groupBy { seat -> Areas.find(seat.area)?.name ?: seat.area.trim() }
        .map { (area, list) -> AreaSummary(area, Areas.find(area), list) }
        .sortedWith(compareBy<AreaSummary> { it.pin == null }.thenByDescending { it.seats.size }.thenBy { it.area })
