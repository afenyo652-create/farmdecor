package com.farmdecor.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsBoundaryRecorderTest {
    @Test fun acceptsFirstAccuratePoint() {
        val recorder = GpsBoundaryRecorder()
        assertEquals(GpsBoundaryRecorder.Decision.Accepted,
            recorder.consider(GeoPoint(5.6037, -0.1870, 4.0, 1_000L), 1_000L))
    }

    @Test fun rejectsPoorAccuracy() {
        val recorder = GpsBoundaryRecorder()
        assertEquals(GpsBoundaryRecorder.Decision.PoorAccuracy,
            recorder.consider(GeoPoint(5.6037, -0.1870, 24.0, 1_000L), 1_000L))
    }

    @Test fun rejectsDuplicateOrVeryCloseUpdates() {
        val recorder = GpsBoundaryRecorder()
        recorder.consider(GeoPoint(5.6037, -0.1870, 4.0, 1_000L), 1_000L)
        assertEquals(GpsBoundaryRecorder.Decision.TooSoonOrTooClose,
            recorder.consider(GeoPoint(5.6037001, -0.1870001, 4.0, 6_000L), 6_000L))
    }

    @Test fun rejectsImplausibleLocationJump() {
        val recorder = GpsBoundaryRecorder()
        recorder.consider(GeoPoint(5.6037, -0.1870, 2.0, 1_000L), 1_000L)
        assertEquals(GpsBoundaryRecorder.Decision.SuspiciousJump,
            recorder.consider(GeoPoint(5.6047, -0.1870, 2.0, 2_000L), 2_000L))
    }

    @Test fun acceptsSeparatedWalkingPoints() {
        val recorder = GpsBoundaryRecorder()
        assertEquals(GpsBoundaryRecorder.Decision.Accepted,
            recorder.consider(GeoPoint(5.6037, -0.1870, 3.0, 1_000L), 1_000L))
        assertEquals(GpsBoundaryRecorder.Decision.Accepted,
            recorder.consider(GeoPoint(5.60375, -0.1870, 3.0, 6_000L), 6_000L))
    }

    @Test fun rejectsInvalidCoordinatesAndMissingAccuracy() {
        val recorder = GpsBoundaryRecorder()
        assertEquals(GpsBoundaryRecorder.Decision.Invalid,
            recorder.consider(GeoPoint(95.0, -0.1870, 3.0, 1_000L), 1_000L))
        assertEquals(GpsBoundaryRecorder.Decision.Invalid,
            recorder.consider(GeoPoint(5.6037, -0.1870, null, 1_000L), 1_000L))
    }
}
