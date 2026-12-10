package com.farmdecor.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsFixQualityTest {
    @Test fun acceptsFreshAccurateFix() {
        assertTrue(GpsFixQuality.isUsable(4.5f, 100_000L, 105_000L))
    }

    @Test fun rejectsFixWithoutARealAccuracyValue() {
        assertFalse(GpsFixQuality.isUsable(0f, 100_000L, 105_000L))
        assertFalse(GpsFixQuality.isUsable(Float.NaN, 100_000L, 105_000L))
        assertFalse(GpsFixQuality.isUsable(Float.POSITIVE_INFINITY, 100_000L, 105_000L))
    }

    @Test fun rejectsPoorAccuracyWithoutRelaxingBoundaryThreshold() {
        assertFalse(GpsFixQuality.isUsable(15.1f, 100_000L, 105_000L))
        assertTrue(GpsFixQuality.isUsable(15f, 100_000L, 105_000L))
    }

    @Test fun rejectsOldAndFutureDatedFixes() {
        assertFalse(GpsFixQuality.isUsable(3f, 80_000L, 100_000L))
        assertFalse(GpsFixQuality.isUsable(3f, 101_000L, 100_000L))
    }

    @Test fun monotonicFreshnessUsesElapsedRealtimeClock() {
        assertTrue(GpsFixQuality.isFreshElapsedRealtime(5_000_000_000L, 20_000_000_000L))
        assertFalse(GpsFixQuality.isFreshElapsedRealtime(4_000_000_000L, 20_000_000_000L))
        assertFalse(GpsFixQuality.isFreshElapsedRealtime(21_000_000_000L, 20_000_000_000L))
    }

    @Test fun acceptsFixAtMaximumAgeBoundary() {
        assertTrue(GpsFixQuality.isUsable(3f, 85_000L, 100_000L))
        assertFalse(GpsFixQuality.isUsable(3f, 84_999L, 100_000L))
    }
}
