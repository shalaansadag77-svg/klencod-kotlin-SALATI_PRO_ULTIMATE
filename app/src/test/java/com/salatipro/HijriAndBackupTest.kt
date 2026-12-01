package com.salatipro

import com.salatipro.core.calculation.HijriCalendarEngine
import com.salatipro.core.util.BackupManager
import com.salatipro.domain.model.AppSettings
import com.salatipro.domain.model.CalculationMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HijriAndBackupTest {

    @Test
    fun hijriConversionAndOffsetWorkCorrectly() {
        val today = LocalDate.of(2026, 3, 1)
        val h0 = HijriCalendarEngine.gregorianToHijri(today, 0)
        val hPlus1 = HijriCalendarEngine.gregorianToHijri(today, 1)
        assertTrue(h0.year >= 1447)
        assertTrue(hPlus1.day != h0.day || hPlus1.month != h0.month)
    }

    @Test
    fun upcomingOccasionsAreSortedAscending() {
        val list = HijriCalendarEngine.getUpcomingOccasions(LocalDate.of(2026, 1, 15))
        assertTrue(list.isNotEmpty())
        assertTrue(list.zipWithNext().all { (a, b) -> a.daysRemaining <= b.daysRemaining })
    }

    @Test
    fun settingsBackupRoundTripPreservesConfiguration() {
        val original = AppSettings(
            calculationMethod = CalculationMethod.EGYPTIAN,
            adhanVolumePercent = 72,
            hijriDayOffset = -1
        )
        val json = BackupManager.exportSettingsJson(original)
        val restored = BackupManager.importSettingsJson(json).getOrThrow()
        assertEquals(CalculationMethod.EGYPTIAN, restored.calculationMethod)
        assertEquals(72, restored.adhanVolumePercent)
        assertEquals(-1, restored.hijriDayOffset)
    }
}
