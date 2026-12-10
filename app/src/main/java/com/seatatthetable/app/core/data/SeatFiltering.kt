package com.seatatthetable.app.core.data

import java.time.LocalDate

enum class DayFilter(val label: String) { ALL("All days"), TODAY("Today"), TOMORROW("Tomorrow") }

data class SeatFilters(
    val day: DayFilter = DayFilter.ALL,
    val familyFriendly: Boolean = false,
    val sistersOnly: Boolean = false,
    val mineOnly: Boolean = false,
    /** Any of these languages (empty means any). */
    val languages: Set<Language> = emptySet(),
    /** All of these foods. */
    val foods: Set<FoodTag> = emptySet(),
    val stepFree: Boolean = false,
    val noPets: Boolean = false,
) {
    /** How many of the "More filters" are on, for the chip label. */
    val moreCount: Int get() = languages.size + foods.size + (if (stepFree) 1 else 0) + (if (noPets) 1 else 0)
}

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
        .filter { filters.languages.isEmpty() || it.languages.any { l -> l in filters.languages } }
        .filter { it.foods.containsAll(filters.foods) }
        .filter { !filters.stepFree || HomeTag.STEP_FREE in it.home }
        .filter { !filters.noPets || HomeTag.PETS !in it.home }
        .sortedWith(compareBy<Seat> { it.date }.thenBy { it.iftarTime })
        .toList()
