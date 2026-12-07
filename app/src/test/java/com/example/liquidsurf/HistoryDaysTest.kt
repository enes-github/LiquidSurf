package com.example.liquidsurf

import com.example.liquidsurf.ui.historyDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale

class HistoryDaysTest {
    private fun at(y: Int, m: Int, d: Int, h: Int = 12) = LocalDateTime.of(y, m, d, h, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun day(t: Long) = historyDay(t, Locale.ENGLISH, now = at(2026, 12, 7, 1), zone = ZoneOffset.UTC)

    @Test fun headings() {
        assertEquals("Today", day(at(2026, 12, 7, 0)))
        assertEquals("Yesterday", day(at(2026, 12, 6, 23)))
        assertEquals("Saturday, 5 December", day(at(2026, 12, 5)))
        assertEquals("7 December 2025", day(at(2025, 12, 7)))
    }
}
