package com.seatatthetable.app.core.data

import java.time.LocalDate

enum class DayFilter(val label: String) { ALL("All days"), TODAY("Today"), TOMORROW("Tomorrow") }

data class SeatFilters(
    val day: DayFilter = DayFilter.ALL,
    val familyFriendly: Boolean = false,
    val sistersOnly: Boolean = false,
    val mineOnly: Boolean = false,
)

/** Which seats a user sees on the list, in display order. Pure, so it is easy to test. */
fun visibleSeats(seats: List<Seat>, user: User, filters: SeatFilters, today: LocalDate): List<Seat> =
    seats.asSequence()
        .filter { !it.removed && !it.date.isBefore(today) }
        .filter { it.hostId !in user.blockedIds }
        .filter {
            when (filters.day) {
                DayFilter.ALL -> true
                DayFilter.TODAY -> it.date == today
                DayFilter.TOMORROW -> it.date == today.plusDays(1)
            }
        }
        .filter { !filters.familyFriendly || it.familyFriendly }
        .filter { !filters.sistersOnly || it.sistersOnly }
        .filter { !(user.role == Role.GUEST && user.mosqueIftarOnly) || it.isMosqueIftar }
        .filter { !filters.mineOnly || it.hostId == user.id }
        .sortedWith(compareBy<Seat> { it.date }.thenBy { it.iftarTime })
        .toList()
