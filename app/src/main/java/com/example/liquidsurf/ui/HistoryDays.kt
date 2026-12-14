package com.example.liquidsurf.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The heading a history entry sits under: "Today", "Yesterday", then the day and month, with the year added
 * once the visit is more than a year old.
 */
fun historyDay(time: Long, locale: Locale, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
    val day: LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return when {
        // A visit from another device whose clock is ahead is still the latest: today, not a weekday to come.
        !day.isBefore(today) -> "Today"
        day == today.minusDays(1) -> "Yesterday"
        else -> DateTimeFormatter.ofPattern(if (day.isAfter(today.minusYears(1))) "EEEE, d MMMM" else "d MMMM yyyy", locale).format(day)
    }
}
