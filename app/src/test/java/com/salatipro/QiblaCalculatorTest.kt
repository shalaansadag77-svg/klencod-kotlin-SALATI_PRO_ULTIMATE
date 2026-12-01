package com.salatipro

import com.salatipro.core.calculation.QiblaCalculator
import org.junit.Assert.assertTrue
import org.junit.Test

class QiblaCalculatorTest {

    @Test
    fun sanaaQiblaPointsNorthWestTowardsMakkah() {
        val bearing = QiblaCalculator.calculateQiblaDirection(15.3694, 44.1910)
        assertTrue("Expected Sana'a Qibla ~326 deg, got $bearing", bearing in 320.0..332.0)
    }

    @Test
    fun cairoQiblaPointsSouthEastTowardsMakkah() {
        val bearing = QiblaCalculator.calculateQiblaDirection(30.0444, 31.2357)
        assertTrue("Expected Cairo Qibla ~136 deg, got $bearing", bearing in 130.0..142.0)
    }

    @Test
    fun londonQiblaPointsSouthEastTowardsMakkah() {
        val bearing = QiblaCalculator.calculateQiblaDirection(51.5072, -0.1276)
        assertTrue("Expected London Qibla ~119 deg, got $bearing", bearing in 115.0..123.0)
    }

    @Test
    fun distanceFromRiyadhToMakkahIsAround790Km() {
        val km = QiblaCalculator.distanceToKaabaKm(24.7136, 46.6753)
        assertTrue("Expected ~780-810 km, got $km", km in 770.0..820.0)
    }
}
