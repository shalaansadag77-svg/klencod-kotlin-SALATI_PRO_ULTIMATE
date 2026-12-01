package com.salatipro

import com.salatipro.core.calculation.HijriCalendarEngine
import com.salatipro.core.util.DateTimeUtils
import com.salatipro.domain.model.VibrationPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AuditAndCalendarTest {

    @Test
    fun formatMediaTimeHandlesZeroNegativeAndMinutes() {
        assertEquals("00:00", DateTimeUtils.formatMediaTime(0L))
        assertEquals("00:00", DateTimeUtils.formatMediaTime(-5000L))
        assertEquals("03:25", DateTimeUtils.formatMediaTime(205_000L))
    }

    @Test
    fun hijriMonthGridContainsWhiteDays13To15() {
        val grid = HijriCalendarEngine.getCurrentHijriMonthGrid(LocalDate.of(2026, 5, 10))
        assertTrue(grid.size in 29..30)
        val whites = grid.filter { it.isWhiteDay }.map { it.hijriDay }
        assertEquals(listOf(13, 14, 15), whites)
    }

    @Test
    fun vibrationPatternsAreValid() {
        assertTrue(VibrationPattern.OFF.timings.isEmpty())
        assertTrue(VibrationPattern.STANDARD.timings.size >= 4)
    }
}
